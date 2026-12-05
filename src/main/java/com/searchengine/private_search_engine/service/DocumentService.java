
package com.searchengine.private_search_engine.service;

import com.searchengine.private_search_engine.dto.ExternalSearchResult;
import com.searchengine.private_search_engine.entity.Document;
import com.searchengine.private_search_engine.exception.DocumentNotFoundException;
import com.searchengine.private_search_engine.repository.DocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.dao.DataIntegrityViolationException;


import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class DocumentService {

    private final DocumentRepository documentRepository;

    public DocumentService(DocumentRepository documentRepository) {
        this.documentRepository = documentRepository;
    }

    public Document addDocument(Document document) {
        try {
            return documentRepository.saveAndFlush(document);

        } catch (DataIntegrityViolationException e) {
            return null;
        }
    }

    public Document saveExternalResult(ExternalSearchResult result) {

        if (result == null
                || result.getTitle() == null
                || result.getTitle().isBlank()
                || result.getContent() == null
                || result.getContent().isBlank()
                || result.getUrl() == null
                || result.getUrl().isBlank()) {

            return null;
        }

        String url = normalizeUrl(result.getUrl());

        if (!isValidExternalUrl(url)) {
            return null;
        }

        Optional<Document> existingDocument =
                documentRepository.findByUrl(url);

        if (existingDocument.isPresent()) {
            return existingDocument.get();
        }

        Document document = new Document(
                result.getTitle().trim(),
                result.getContent().trim(),
                url
        );

        try {
            return documentRepository.saveAndFlush(document);
        } catch (DataIntegrityViolationException e) {

            return documentRepository.findByUrl(url)
                    .orElseThrow(() -> e);
        }
    }

    private String normalizeUrl(String url) {

        url = url.trim();

        // Remove URL fragment
        int fragmentIndex = url.indexOf("#");

        if (fragmentIndex != -1) {
            url = url.substring(0, fragmentIndex);
        }

        // Separate base URL and query parameters
        int queryIndex = url.indexOf("?");

        if (queryIndex == -1) {
            return url.replaceAll("/+$", "");
        }

        String baseUrl = url.substring(0, queryIndex)
                .replaceAll("/+$", "");

        String query = url.substring(queryIndex + 1);

        List<String> keptParams = new ArrayList<>();

        for (String param : query.split("&")) {

            String key = param.split("=", 2)[0]
                    .toLowerCase();

            if (!key.startsWith("utm_")
                    && !key.equals("fbclid")
                    && !key.equals("gclid")) {

                keptParams.add(param);
            }
        }

        if (keptParams.isEmpty()) {
            return baseUrl;
        }

        return baseUrl + "?" + String.join("&", keptParams);
    }


    private boolean isValidExternalUrl(String url) {
        try {
            URI uri = URI.create(url);

            return ("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null
                    && !uri.getHost().isBlank();

        } catch (IllegalArgumentException e) {
            return false;
        }
    }



    public List<Document> getAllDocuments() {
        return documentRepository.findAll();
    }


    public Document getDocumentById(Long id) {
        return documentRepository.findById(id)
                .orElseThrow(() ->
                        new DocumentNotFoundException(
                                "Document not found with id: " + id
                        ));
    }

    public List<Document> searchDocuments(String query) {
        return documentRepository
                .findByTitleContainingIgnoreCaseOrContentContainingIgnoreCase(
                        query,
                        query
                );
    }

    public void deleteDocument(Long id) {
        if (!documentRepository.existsById(id)) {
            throw new DocumentNotFoundException(
                    "Document not found with id: " + id
            );
        }

        documentRepository.deleteById(id);
    }

}
