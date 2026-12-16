package tools.network;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

record IpLocation(String city, String region, String country) {

    private static final String URL = "http://ip-api.com/json";
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    record Found(String publicIp, IpLocation location) {}

    static IpLocation lookup() throws IOException {
        return parse(fetch());
    }

    static Found lookupWithIp() throws IOException {
        String json = fetch();
        return new Found(MAPPER.readTree(json).path("query").asText(), parse(json));
    }

    private static String fetch() throws IOException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(URL))
                .timeout(Duration.ofSeconds(15))
                .build();
        HttpResponse<String> response;
        try {
            response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Location lookup was interrupted", e);
        }
        if (response.statusCode() / 100 != 2) {
            throw new IOException("Location service answered with HTTP " + response.statusCode());
        }
        return response.body();
    }

    static String report(String localIp, Found found) {
        return "Local IP: " + localIp + "\n"
                + "Public IP: " + found.publicIp() + "\n"
                + "Location: " + found.location().describe()
                + " (where the internet provider is, not always where you are)";
    }

    static IpLocation parse(String json) throws IOException {
        JsonNode root = MAPPER.readTree(json);
        if (!"success".equals(root.path("status").asText())) {
            throw new IOException("Location is unknown: " + root.path("message").asText("no details"));
        }
        return new IpLocation(root.path("city").asText(), root.path("regionName").asText(),
                root.path("country").asText());
    }

    String describe() {
        StringBuilder text = new StringBuilder(city);
        if (!region.isEmpty() && !region.equalsIgnoreCase(city)) text.append(", ").append(region);
        if (!country.isEmpty()) text.append(", ").append(country);
        return text.toString();
    }
}
