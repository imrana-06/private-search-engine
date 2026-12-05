package com.searchengine.private_search_engine.service;

import com.searchengine.private_search_engine.dto.SearchResultDTO;
import org.springframework.data.domain.Page;

public record OCRSearchPage(
        String searchId,
        Page<SearchResultDTO> results
) {
}