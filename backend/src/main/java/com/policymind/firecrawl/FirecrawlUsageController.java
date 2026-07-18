package com.policymind.firecrawl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/firecrawl")
public class FirecrawlUsageController {
    private final String apiKey;
    private final ObjectMapper objectMapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    FirecrawlUsageController(@Value("${FIRECRAWL_API_KEY:}") String apiKey, ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/usage")
    Map<String, Object> usage() throws Exception {
        if (apiKey.isBlank()) return Map.of("available", false);
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.firecrawl.dev/v2/team/credit-usage"))
                .header("Authorization", "Bearer " + apiKey).timeout(Duration.ofSeconds(20)).GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 300) return Map.of("available", false);
        JsonNode data = objectMapper.readTree(response.body()).path("data");
        return Map.of("available", true, "remainingCredits", data.path("remainingCredits").asInt(),
                "planCredits", data.path("planCredits").asInt(), "billingPeriodEnd", data.path("billingPeriodEnd").asText());
    }
}
