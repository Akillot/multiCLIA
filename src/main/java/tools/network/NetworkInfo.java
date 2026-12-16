package tools.network;

import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.URI;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class NetworkInfo {

    static final int MAX_BODY = 8_000;
    static final int HTTP_TIMEOUT_MILLIS = 10_000;

    private NetworkInfo() {}

    static String interfaces() throws SocketException {
        List<String> lines = new ArrayList<>();
        for (NetworkInterface net : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!net.isUp()) continue;
            lines.add(net.getDisplayName() + (net.isLoopback() ? " (loopback)" : "") + (net.isVirtual() ? " (virtual)" : ""));
            byte[] mac = net.getHardwareAddress();
            if (mac != null && mac.length > 0) lines.add("  MAC: " + mac(mac));
            for (InetAddress address : Collections.list(net.getInetAddresses())) {
                lines.add("  " + (address instanceof Inet4Address ? "IPv4" : "IPv6") + ": " + address.getHostAddress());
            }
            lines.add("  MTU: " + net.getMTU());
        }
        return lines.isEmpty() ? "No network interfaces are up" : String.join("\n", lines);
    }

    static String mac(byte[] bytes) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < bytes.length; i++) {
            if (i > 0) text.append('-');
            text.append(String.format("%02X", bytes[i]));
        }
        return text.toString();
    }

    public static URI requireWebAddress(String url) {
        URI uri;
        try {
            uri = URI.create(url.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Not a web address: '" + url + "'");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (!scheme.equals("http") && !scheme.equals("https") || uri.getHost() == null) {
            throw new IllegalArgumentException("Give a full address starting with http:// or https://, got '" + url + "'");
        }
        return uri;
    }

    static String get(String url) throws IOException {
        URI uri = requireWebAddress(url);
        HttpURLConnection connection = (HttpURLConnection) uri.toURL().openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(HTTP_TIMEOUT_MILLIS);
        connection.setReadTimeout(HTTP_TIMEOUT_MILLIS);
        connection.setRequestProperty("User-Agent", "MultiCLIA");
        try {
            long start = System.nanoTime();
            int code = connection.getResponseCode();
            long millis = (System.nanoTime() - start) / 1_000_000;
            InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String body = stream == null ? "" : read(stream);
            String type = connection.getContentType();
            return describeResponse(code, connection.getResponseMessage(), millis, type, body);
        } finally {
            connection.disconnect();
        }
    }

    static String describeResponse(int code, String reason, long millis, String type, String body) {
        StringBuilder text = new StringBuilder("HTTP " + code);
        if (reason != null && !reason.isBlank()) text.append(' ').append(reason);
        text.append(" in ").append(millis).append(" ms");
        if (type != null) text.append(", ").append(type);
        if (!body.isBlank()) {
            String shown = body.length() > MAX_BODY ? body.substring(0, MAX_BODY) + "\n… (cut, " + body.length() + " characters in all)" : body;
            text.append("\n\n").append(shown.strip());
        }
        return text.toString();
    }

    private static String read(InputStream stream) throws IOException {
        try (stream) {
            byte[] bytes = stream.readNBytes(MAX_BODY * 4 + 1);
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }
}
