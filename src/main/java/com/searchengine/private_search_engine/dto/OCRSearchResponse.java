package com.searchengine.private_search_engine.dto;

import org.springframework.data.domain.Page;

public record OCRSearchResponse(
        String extractedText,
        String searchId,
        Page<SearchResultDTO> results
) {
}