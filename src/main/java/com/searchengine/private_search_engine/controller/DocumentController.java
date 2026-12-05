
package com.searchengine.private_search_engine.controller;

import com.searchengine.private_search_engine.ocr.OCRTextProcessor;
import com.searchengine.private_search_engine.dto.OCRSearchResponse;
import com.searchengine.private_search_engine.service.OCRSearchPage;
import org.springframework.web.multipart.MultipartFile;
import com.searchengine.private_search_engine.dto.SearchResultDTO;
import com.searchengine.private_search_engine.entity.Document;
import com.searchengine.private_search_engine.service.DocumentService;
import com.searchengine.private_search_engine.service.SearXNGService;
import com.searchengine.private_search_engine.service.SearchService;
import com.searchengine.private_search_engine.ocr.OCRService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentService documentService;
    private final SearchService searchService;
    private final SearXNGService searxngService;
    private final OCRService ocrService;
    private final OCRTextProcessor ocrTextProcessor;

    public DocumentController(
            DocumentService documentService,
            SearchService searchService, SearXNGService searxngService,
            OCRService ocrService, OCRTextProcessor ocrTextProcessor) {

        this.documentService = documentService;
        this.searchService = searchService;
        this.searxngService = searxngService;
        this.ocrService = ocrService;
        this.ocrTextProcessor = ocrTextProcessor;
    }

    @PostMapping
    public Document addDocument(@Valid @RequestBody Document document) {
        return documentService.addDocument(document);
    }

    @GetMapping
    public List<Document> getAllDocuments() {
        return documentService.getAllDocuments();
    }

    @GetMapping("/{id}")
    public Document getDocumentById(@PathVariable Long id) {
        return documentService.getDocumentById(id);
    }

    @GetMapping("/search")
    public Page<SearchResultDTO> searchDocuments(
            @RequestParam String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (page < 0) {
            throw new IllegalArgumentException("Page number cannot be negative");
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100"
            );
        }

        return searchService.search(query, page, size);
    }

    @PostMapping("/ocr")
    public OCRSearchResponse ocrSearch(
            @RequestParam(value = "image", required = false) MultipartFile image,
            @RequestParam(value = "extractedText", required = false) String extractedText,
            @RequestParam(value = "searchId", required = false) String searchId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (page < 0) {
            throw new IllegalArgumentException("Page number cannot be negative");
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100"
            );
        }

        try {
            if (extractedText == null || extractedText.isBlank()) {

                if (image == null || image.isEmpty()) {
                    throw new IllegalArgumentException("Please upload an image");
                }

                String mimeType = image.getContentType();

                if (mimeType == null || !mimeType.startsWith("image/")) {
                    throw new IllegalArgumentException("Please upload a valid image");
                }

                extractedText = ocrService.extractText(image.getBytes());
            }

            String cleanedOCRText =
                    ocrTextProcessor.cleanText(extractedText);

            String searchQuery =
                    ocrTextProcessor.prepareSearchQuery(cleanedOCRText);

            List<String> chunks =
                    ocrTextProcessor.splitIntoChunks(cleanedOCRText)
                            .stream()
                            .map(ocrTextProcessor::prepareSearchQuery)
                            .filter(chunk -> !chunk.isBlank())
                            .toList();

            OCRSearchPage searchPage =
                    searchService.searchChunks(
                            searchQuery,
                            chunks,
                            searchId,
                            page,
                            size
                    );

            return new OCRSearchResponse(
                    extractedText,
                    searchPage.searchId(),
                    searchPage.results()
            );

        } catch (IOException e) {
            e.printStackTrace();
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to process the uploaded image"
            );

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "OCR processing was interrupted"
            );
        }
    }

    @DeleteMapping("/{id}")
    public void deleteDocument(@PathVariable Long id) {
        documentService.deleteDocument(id);
    }

    @GetMapping("/external-search")
    public List<Document> externalSearch(@RequestParam String query) {
        try {
            return searxngService.search(query);
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "External search service is currently unavailable. Please try again later."
            );
        }
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleIllegalArgument(IllegalArgumentException ex) {
        return ex.getMessage();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatus(
            ResponseStatusException ex) {

        return ResponseEntity
                .status(ex.getStatusCode())
                .body(Map.of("message", ex.getReason()));
    }

}
