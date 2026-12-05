package com.searchengine.private_search_engine.service;

import com.searchengine.private_search_engine.dto.ExternalSearchResult;
import com.searchengine.private_search_engine.entity.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SearXNGService {

    @Value("${searxng.base-url}")
    private String searxngBaseUrl;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final DocumentService documentService;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public SearXNGService(DocumentService documentService) {
        this.documentService = documentService;
    }

    private HttpRequest buildSearchRequest(String query) {

        String encodedQuery = URLEncoder.encode(
                query,
                StandardCharsets.UTF_8
        );

        String url = searxngBaseUrl
                + "/search?q="
                + encodedQuery
                + "&format=json";

        return HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .GET()
                .build();
    }

    public List<Document> search(String query)
            throws IOException, InterruptedException {

        HttpRequest request = buildSearchRequest(query);

        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        JsonNode jsonResponse = parseResponse(response.body());

        if (response.statusCode() != 200) {
            throw new IOException(
                    "SearXNG returned HTTP status: " + response.statusCode()
            );
        }

        List<JsonNode> results = extractResults(jsonResponse);

        List<Document> externalResults = new ArrayList<>();
        Set<Long> returnedDocumentIds = new HashSet<>();

        for (JsonNode result : results) {

            String title = getText(result, "title").trim();
            String url = getText(result, "url").trim();
            String content = getText(result, "content").trim();

            // Skip results with missing information
            if (title.isBlank() || url.isBlank() || content.isBlank()) {
                continue;
            }

            ExternalSearchResult searchResult =
                    new ExternalSearchResult(title, url, content);

            Document savedDocument =
                    documentService.saveExternalResult(searchResult);

            if (savedDocument != null
                    && returnedDocumentIds.add(savedDocument.getId())) {

                externalResults.add(savedDocument);
            }
        }

        return externalResults;
    }


    private JsonNode parseResponse(String jsonResponse) {

        return objectMapper.readTree(jsonResponse);
    }

    private String getText(JsonNode node, String fieldName) {

        JsonNode field = node.get(fieldName);

        if (field == null || field.isNull()) {
            return "";
        }

        return field.asString();
    }

    private List<JsonNode> extractResults(JsonNode response) {

        List<JsonNode> results = new ArrayList<>();

        JsonNode resultsNode = response.get("results");

        if (resultsNode == null || !resultsNode.isArray()) {
            return results;
        }

        for (JsonNode result : resultsNode) {

            if (results.size() >= 10) {
                break;
            }

            results.add(result);
        }

        return results;
    }

}