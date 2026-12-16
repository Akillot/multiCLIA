package tools.web;

import tools.network.NetworkInfo;

import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class WebReader {

    static final int MAX_TEXT = 8_000;
    static final int MAX_BYTES = 3_000_000;
    private static final Pattern CHARSET = Pattern.compile("charset=\"?([A-Za-z0-9._-]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern META_CHARSET = Pattern.compile("<meta[^>]+charset=\"?([A-Za-z0-9._-]+)", Pattern.CASE_INSENSITIVE);
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private WebReader() {}

    static String read(String url) throws IOException {
        URI uri = NetworkInfo.requireWebAddress(url);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(20))
                .header("User-Agent", "Mozilla/5.0 (compatible; MultiCLIA)")
                .header("Accept", "text/html,text/plain;q=0.9,*/*;q=0.5")
                .GET().build();
        HttpResponse<InputStream> response;
        try {
            response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (HttpTimeoutException e) {
            throw new IOException(uri.getHost() + " did not answer in time");
        } catch (ConnectException e) {
            for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                if (cause instanceof java.nio.channels.UnresolvedAddressException) {
                    throw new IOException("No such site: " + uri.getHost());
                }
            }
            throw new IOException("Cannot connect to " + uri.getHost());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted", e);
        } catch (IOException e) {
            if (e.getCause() instanceof UnknownHostException || e instanceof UnknownHostException) {
                throw new IOException("No such site: " + uri.getHost());
            }
            throw e;
        }
        byte[] bytes;
        try (InputStream body = response.body()) {
            bytes = body.readNBytes(MAX_BYTES);
        }
        String type = response.headers().firstValue("Content-Type").orElse("");
        return describe(response.statusCode(), response.uri(), type, bytes);
    }

    static String describe(int status, URI finalUri, String contentType, byte[] bytes) throws IOException {
        if (status >= 400) throw new IOException(finalUri + " answered with HTTP " + status);
        String type = contentType.toLowerCase(Locale.ROOT);
        boolean html = type.contains("html") || type.isEmpty() && startsLikeHtml(bytes);
        if (!html && !type.startsWith("text/") && !type.contains("json") && !type.contains("xml")) {
            throw new IOException(finalUri + " is not a web page (" + contentType + ")");
        }
        String body = new String(bytes, charsetOf(contentType, bytes));
        String text;
        String title = "";
        if (html) {
            title = PageText.title(body);
            text = PageText.text(body);
        } else {
            text = body.strip();
        }
        if (text.length() > MAX_TEXT) text = text.substring(0, MAX_TEXT) + "\n… (cut, " + text.length() + " characters in all)";
        StringBuilder result = new StringBuilder();
        if (!title.isEmpty()) result.append(title).append('\n');
        result.append(finalUri).append("\n\n");
        result.append(text.isEmpty() ? "(no text on the page)" : text);
        return result.toString();
    }

    private static boolean startsLikeHtml(byte[] bytes) {
        String start = new String(bytes, 0, Math.min(bytes.length, 512), StandardCharsets.ISO_8859_1).stripLeading().toLowerCase(Locale.ROOT);
        return start.startsWith("<!doctype html") || start.startsWith("<html");
    }

    private static Charset charsetOf(String contentType, byte[] bytes) {
        Matcher matcher = CHARSET.matcher(contentType);
        String name = matcher.find() ? matcher.group(1) : null;
        if (name == null) {
            Matcher meta = META_CHARSET.matcher(new String(bytes, 0, Math.min(bytes.length, 4096), StandardCharsets.ISO_8859_1));
            if (meta.find()) name = meta.group(1);
        }
        try {
            return name == null ? StandardCharsets.UTF_8 : Charset.forName(name);
        } catch (RuntimeException e) {
            return StandardCharsets.UTF_8;
        }
    }
}
