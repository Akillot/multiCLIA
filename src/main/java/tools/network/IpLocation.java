package tools.network;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;

record IpLocation(String city, String region, String country) {

    private static final String URL = "http://ip-api.com/json";
    private static final OkHttpClient CLIENT = new OkHttpClient();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    static IpLocation lookup() throws IOException {
        Request request = new Request.Builder().url(URL).build();
        try (Response response = CLIENT.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("Location service answered with HTTP " + response.code());
            }
            return parse(response.body().string());
        }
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
