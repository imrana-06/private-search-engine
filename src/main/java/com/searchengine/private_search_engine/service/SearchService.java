
package com.searchengine.private_search_engine.service;

import com.searchengine.private_search_engine.entity.Document;
import com.searchengine.private_search_engine.exception.InvalidSearchQueryException;
import com.searchengine.private_search_engine.repository.DocumentRepository;
import com.searchengine.private_search_engine.dto.SearchResultDTO;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SearchService {

    private final DocumentRepository documentRepository;
    private final SearXNGService searxngService;
    private final Map<String, CachedOCRResults> ocrSearchCache = new ConcurrentHashMap<>();
    private static final long OCR_CACHE_EXPIRY = 10 * 60 * 1000L;

    public SearchService(
            DocumentRepository documentRepository,
            SearXNGService searxngService) {

        this.documentRepository = documentRepository;
        this.searxngService = searxngService;
    }

    public Page<SearchResultDTO> search(String query, int page, int size) {

        if (query == null || query.isBlank()) {
            throw new InvalidSearchQueryException(
                    "Search query cannot be empty"
            );
        }

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Invalid page number or page size"
            );
        }

        String[] keywords = query.toLowerCase()
                .trim()
                .split("\\s+");

        Map<Long, Document> matchingDocuments = new HashMap<>();

        // Step 1: Search local documents in MySQL
        for (String keyword : keywords) {

            List<Document> keywordResults =
                    documentRepository.searchByKeyword(keyword);

            for (Document document : keywordResults) {
                matchingDocuments.put(document.getId(), document);
            }
        }

        System.out.println(
                "Local results found: " + matchingDocuments.size()
        );

        // Step 2: Search externally if local results are insufficient
        if (matchingDocuments.size() < 3) {

            System.out.println(
                    "Not enough local results. Searching externally..."
            );

            try {
                List<Document> externalResults =
                        searxngService.search(query);

                // Step 3: Add external results to local results
                for (Document document : externalResults) {
                    matchingDocuments.putIfAbsent(document.getId(), document);
                }

            } catch (IOException e) {

                System.err.println(
                        "External search failed. Returning local results: "
                                + e.getMessage()
                );

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                System.err.println(
                        "External search interrupted. Returning local results."
                );
            }
        }

        // Step 4: Calculate relevance and sort results
        List<SearchResultDTO> results = matchingDocuments.values().stream()
                .map(doc -> SearchResultDTO.fromDocument(
                        doc,
                        calculateScore(doc, keywords)
                ))
                .filter(result -> result.getRelevanceScore() >= 50)
                .sorted(Comparator.comparingInt(
                        SearchResultDTO::getRelevanceScore
                ).reversed().thenComparing(
                        SearchResultDTO::getId
                ))
                .toList();

        Pageable pageable = PageRequest.of(page, size);

        int start = (int) pageable.getOffset();

        int end = Math.min(start + size, results.size());

        List<SearchResultDTO> pageContent =
                start >= results.size()
                        ? List.of()
                        : results.subList(start, end);

        return new PageImpl<>(pageContent, pageable, results.size());
    }


    public OCRSearchPage searchChunks(
            String searchQuery,
            List<String> chunks,
            String searchId,
            int page,
            int size) {

        if (chunks == null || chunks.isEmpty()) {
            throw new InvalidSearchQueryException(
                    "Search chunks cannot be empty"
            );
        }

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Invalid page number or page size"
            );
        }

        // Remove expired OCR search sessions
        long currentTime = System.currentTimeMillis();

        ocrSearchCache.entrySet().removeIf(entry ->
                currentTime - entry.getValue().createdAt > OCR_CACHE_EXPIRY
        );

        if (searchId != null && !searchId.isBlank()) {

            CachedOCRResults cached = ocrSearchCache.get(searchId);

            if (cached == null ||
                    System.currentTimeMillis() - cached.createdAt > OCR_CACHE_EXPIRY) {

                ocrSearchCache.remove(searchId);

                throw new InvalidSearchQueryException(
                        "OCR search session expired. Please search again."
                );
            }

            return new OCRSearchPage(
                    searchId,
                    paginateResults(cached.results, page, size)
            );
        }

        Map<Long, Document> documents = new HashMap<>();

        // Step 1: Search all OCR chunks in MySQL
        for (String chunk : chunks) {

            if (chunk == null || chunk.isBlank()) {
                continue;
            }

            String[] keywords = Arrays.stream(
                            chunk.toLowerCase()
                                    .trim()
                                    .split("\\s+")
                    )
                    .filter(word -> !STOP_WORDS.contains(word))
                    .filter(word -> word.length() > 1)
                    .toArray(String[]::new);

            if (keywords.length == 0) {
                continue;
            }

            Map<Long, Document> chunkDocuments = new HashMap<>();

            for (String keyword : keywords) {
                for (Document document :
                        documentRepository.searchByKeyword(keyword)) {

                    chunkDocuments.put(document.getId(), document);
                }
            }

            for (Document document : chunkDocuments.values()) {
                documents.put(document.getId(), document);
            }
        }

        // Step 2: Search externally once using complete OCR text
        try {

            List<Document> externalResults =
                    searxngService.search(
                            (searchQuery == null || searchQuery.isBlank())
                                    ? String.join(" ", chunks)
                                    : searchQuery
                    );

            for (Document document : externalResults) {
                documents.putIfAbsent(
                        document.getId(),
                        document
                );
            }

        } catch (IOException e) {

            System.err.println(
                    "External OCR search failed. Returning local results: "
                            + e.getMessage()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            System.err.println(
                    "External OCR search interrupted. Returning local results."
            );
        }

        String fullSearchText = (searchQuery == null || searchQuery.isBlank())
            ? String.join(" ", chunks)
            : searchQuery;

    String[] searchKeywords = Arrays.stream(
                    fullSearchText.toLowerCase().trim().split("\\s+")
            )
            .filter(word -> word.length() > 2)
            .filter(word -> !STOP_WORDS.contains(word))
            .distinct()
            .toArray(String[]::new);

        // Step 3: Combine and rank local and external results
        List<SearchResultDTO> combinedResults =
                documents.values().stream()
                        .map(document -> SearchResultDTO.fromDocument(
                                document,
                                calculateOCRScore(document, searchKeywords)
                        ))
                        .filter(result -> result.getRelevanceScore() >= 20)
                        .sorted(Comparator.comparingInt(
                                SearchResultDTO::getRelevanceScore
                        ).reversed().thenComparing(
                                SearchResultDTO::getId
                        ))
                        .toList();
        String newSearchId = UUID.randomUUID().toString();

        ocrSearchCache.put(
                newSearchId,
                new CachedOCRResults(combinedResults)
        );

        // Step 4: Pagination
        return new OCRSearchPage(
                newSearchId,
                paginateResults(combinedResults, page, size)
        );

    }

    private Page<SearchResultDTO> paginateResults(
            List<SearchResultDTO> results,
            int page,
            int size) {

        Pageable pageable = PageRequest.of(page, size);

        int start = (int) pageable.getOffset();

        if (start >= results.size()) {
            return new PageImpl<>(
                    Collections.emptyList(),
                    pageable,
                    results.size()
            );
        }

        int end = Math.min(start + size, results.size());

        List<SearchResultDTO> pageContent =
                results.subList(start, end);

        return new PageImpl<>(
                pageContent,
                pageable,
                results.size()
        );
    }


    private int calculateScore(Document document, String[] keywords) {

        String title = Objects.toString(document.getTitle(), "").toLowerCase();
        String content = Objects.toString(document.getContent(), "").toLowerCase();

        int score = 0;
        int matchedKeywords = 0;

        for (String keyword : keywords) {

            if (title.contains(keyword) || content.contains(keyword)) {
                matchedKeywords++;
            }

            if (title.equals(keyword)) {
                score += 100;
            } else if (title.contains(keyword)) {
                score += 70;
            }

            if (content.contains(keyword)) {
                score += 40;
            }

            score += countOccurrences(title, keyword) * 10;
            score += countOccurrences(content, keyword) * 2;
        }

        return score + (matchedKeywords * 50);
    }


    private int calculateOCRScore(Document document, String[] keywords) {

        if (keywords == null || keywords.length == 0) {
            return 0;
        }

        String title = Objects.toString(document.getTitle(), "").toLowerCase();

        Set<String> titleWords = new HashSet<>(
                Arrays.asList(title.split("\\W+"))
        );

        String content = Objects.toString(document.getContent(), "").toLowerCase();

        Set<String> contentWords = new HashSet<>(
                Arrays.asList(content.split("\\W+"))
        );

        Set<String> uniqueKeywords = new HashSet<>(Arrays.asList(keywords));

        int totalWeight = uniqueKeywords.size() * 2;
        int matchedWeight = 0;

        for (String keyword : uniqueKeywords) {

            if (titleWords.contains(keyword)) {
                matchedWeight += 2;
            } else if (contentWords.contains(keyword)) {
                matchedWeight += 1;
            }
        }

        return totalWeight == 0
                ? 0
                : matchedWeight * 100 / totalWeight;
    }

    private int countOccurrences(String text, String keyword) {

        int count = 0;
        int index = 0;

        while ((index = text.indexOf(keyword, index)) != -1) {
            count++;
            index += keyword.length();
        }

        return count;
    }

    public static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "the", "is", "are", "was", "were",
            "of", "in", "on", "at", "to", "for", "and",
            "or", "but", "with", "by", "from", "as",
            "it", "this", "that", "these", "those",
            "be", "been", "being", "has", "have", "had",
            "do", "does", "did", "how", "what", "when",
            "where", "why", "which", "who"
    );

    private static class CachedOCRResults {
        private final List<SearchResultDTO> results;
        private final long createdAt;

        private CachedOCRResults(List<SearchResultDTO> results) {
            this.results = results;
            this.createdAt = System.currentTimeMillis();
        }
    }
}
