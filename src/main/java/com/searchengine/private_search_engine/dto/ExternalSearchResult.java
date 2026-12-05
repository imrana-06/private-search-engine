package com.searchengine.private_search_engine.dto;

public class ExternalSearchResult {

    private String title;
    private String url;
    private String content;

    public ExternalSearchResult(String title, String url, String content) {
        this.title = title;
        this.url = url;
        this.content = content;
    }

    public String getUrl() {
        return url;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }
}
