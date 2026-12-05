
package com.searchengine.private_search_engine.service;

import com.searchengine.private_search_engine.dto.ExternalSearchResult;
import com.searchengine.private_search_engine.entity.Document;
import com.searchengine.private_search_engine.repository.DocumentRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @InjectMocks
    private DocumentService documentService;

    @Test
    void shouldRejectMalformedBraveUrl() {

        ExternalSearchResult result = new ExternalSearchResult(
                "Test title",
                "http:///go/v1/abc123",
                "Test content"
        );

        Document saved = documentService.saveExternalResult(result);

        assertNull(saved);

        verifyNoInteractions(documentRepository);
    }

    @Test
    void shouldRejectUrlWithoutHostname() {

        ExternalSearchResult result = new ExternalSearchResult(
                "Test title",
                "https:///missing-host",
                "Test content"
        );

        Document saved = documentService.saveExternalResult(result);

        assertNull(saved);

        verifyNoInteractions(documentRepository);
    }

    @Test
    void shouldAcceptValidHttpsUrl() {

        ExternalSearchResult result = new ExternalSearchResult(
                "Test title",
                "https://example.com/page",
                "Test content"
        );

        when(documentRepository.findByUrl("https://example.com/page"))
                .thenReturn(Optional.empty());

        when(documentRepository.saveAndFlush(any(Document.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Document saved = documentService.saveExternalResult(result);

        assertNotNull(saved);

        assertEquals(
                "https://example.com/page",
                saved.getUrl()
        );

        verify(documentRepository).findByUrl("https://example.com/page");
        verify(documentRepository).saveAndFlush(any(Document.class));
    }
}
