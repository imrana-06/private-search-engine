package com.searchengine.private_search_engine.dto;

import com.searchengine.private_search_engine.entity.Document;

public class SearchResultDTO {

    private Long id;
    private String title;
    private String content;
    private String url;
    private int relevanceScore;

    public SearchResultDTO(
            Long id,
            String title,
            String content,
            String url,
            int relevanceScore) {

        this.id = id;
        this.title = title;
        this.content = content;
        this.url = url;
        this.relevanceScore = relevanceScore;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public String getUrl() {
        return url;
    }

    public int getRelevanceScore() {
        return relevanceScore;
    }

    public static SearchResultDTO fromDocument(
            Document document,
            int relevanceScore) {

        return new SearchResultDTO(
                document.getId(),
                document.getTitle(),
                document.getContent(),
                document.getUrl(),
                relevanceScore
        );
    }

}