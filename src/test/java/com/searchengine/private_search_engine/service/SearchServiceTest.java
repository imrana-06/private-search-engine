package com.searchengine.private_search_engine.service;

import com.searchengine.private_search_engine.dto.SearchResultDTO;
import com.searchengine.private_search_engine.entity.Document;
import com.searchengine.private_search_engine.exception.InvalidSearchQueryException;
import com.searchengine.private_search_engine.repository.DocumentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private SearXNGService searxngService;

    @InjectMocks
    private SearchService searchService;

    @Test
    void searchShouldReturnMatchingDocuments() throws Exception {

        // Arrange: Create three sample documents
        List<Document> documents = List.of(
                new Document("Java Programming", "Learn Java basics", "https://example.com/1"),
                new Document("Java OOP", "Learn Java object oriented programming", "https://example.com/2"),
                new Document("Java Collections", "Learn Java collections", "https://example.com/3")
        );

        ReflectionTestUtils.setField(documents.get(0), "id", 1L);
        ReflectionTestUtils.setField(documents.get(1), "id", 2L);
        ReflectionTestUtils.setField(documents.get(2), "id", 3L);

        when(documentRepository.searchByKeyword("java"))
                .thenReturn(documents);

        // Act: Perform the search
        Page<SearchResultDTO> results =
                searchService.search("Java", 0, 10);

        // Assert: Check the results
        assertEquals(3, results.getTotalElements());

        verify(searxngService, never()).search("Java");
    }

    @Test
    void searchShouldRejectEmptyQuery() {

        assertThrows(
                InvalidSearchQueryException.class,
                () -> searchService.search("", 0, 10)
        );
        verifyNoInteractions(documentRepository, searxngService);
    }

    @Test
    void searchShouldReturnRequestedPageSize() {

        List<Document> documents = List.of(
                new Document("Java Programming", "Learn Java basics", "https://example.com/1"),
                new Document("Java OOP", "Learn Java object oriented programming", "https://example.com/2"),
                new Document("Java Collections", "Learn Java collections", "https://example.com/3")
        );

        ReflectionTestUtils.setField(documents.get(0), "id", 1L);
        ReflectionTestUtils.setField(documents.get(1), "id", 2L);
        ReflectionTestUtils.setField(documents.get(2), "id", 3L);

        when(documentRepository.searchByKeyword("java"))
                .thenReturn(documents);

        Page<SearchResultDTO> results =
                searchService.search("Java", 0, 2);

        assertEquals(2, results.getContent().size());
        assertEquals(3, results.getTotalElements());
        assertEquals(2, results.getTotalPages());
    }

    @Test
    void searchShouldCallExternalSearchWhenLocalResultsAreInsufficient()
            throws Exception {

        Document localDocument = new Document(
                "Java Programming",
                "Learn Java basics",
                "https://example.com/1"
        );

        ReflectionTestUtils.setField(localDocument, "id", 1L);

        List<Document> localDocuments = List.of(localDocument);

        Document externalDocument1 = new Document(
                "Java OOP",
                "Learn Java object oriented programming",
                "https://example.com/2"
        );

        Document externalDocument2 = new Document(
                "Java Collections",
                "Learn Java collections",
                "https://example.com/3"
        );

        ReflectionTestUtils.setField(externalDocument1, "id", 2L);
        ReflectionTestUtils.setField(externalDocument2, "id", 3L);

        when(documentRepository.searchByKeyword("java"))
                .thenReturn(localDocuments);

        when(searxngService.search("Java"))
                .thenReturn(List.of(externalDocument1, externalDocument2));

        Page<SearchResultDTO> results =
                searchService.search("Java", 0, 10);

        assertEquals(3, results.getTotalElements());

        verify(searxngService).search("Java");
    }

    @Test
    void searchShouldHandleExternalSearchFailure() throws Exception {

        Document localDocument = new Document(
                "Java Programming",
                "Learn Java basics",
                "https://example.com/1"
        );

        ReflectionTestUtils.setField(localDocument, "id", 1L);

        when(documentRepository.searchByKeyword("java"))
                .thenReturn(List.of(localDocument));

        when(searxngService.search("Java"))
                .thenThrow(new IOException("SearXNG unavailable"));

        Page<SearchResultDTO> results =
                searchService.search("Java", 0, 10);

        assertEquals(1, results.getTotalElements());
        assertEquals(
                "Java Programming",
                results.getContent().get(0).getTitle()
        );

        verify(searxngService).search("Java");
    }

    @Test
    void searchShouldRestoreInterruptFlagWhenExternalSearchIsInterrupted()
            throws Exception {

        Document localDocument = new Document(
                "Java Programming",
                "Learn Java basics",
                "https://example.com/1"
        );

        ReflectionTestUtils.setField(localDocument, "id", 1L);

        when(documentRepository.searchByKeyword("java"))
                .thenReturn(List.of(localDocument));

        when(searxngService.search("Java"))
                .thenThrow(new InterruptedException("Search interrupted"));

        try {
            Page<SearchResultDTO> results =
                    searchService.search("Java", 0, 10);

            assertEquals(1, results.getTotalElements());

            assertTrue(Thread.currentThread().isInterrupted());

        } finally {
            Thread.interrupted();
        }

        verify(searxngService).search("Java");
    }

    @Test
    void searchShouldCombineResultsForMultipleKeywords() {

        Document javaDocument = new Document(
                "Java Programming",
                "Learn Java basics",
                "https://example.com/java"
        );

        Document springDocument = new Document(
                "Spring Framework",
                "Learn Spring basics",
                "https://example.com/spring"
        );

        ReflectionTestUtils.setField(javaDocument, "id", 1L);
        ReflectionTestUtils.setField(springDocument, "id", 2L);

        when(documentRepository.searchByKeyword("java"))
                .thenReturn(List.of(javaDocument));

        when(documentRepository.searchByKeyword("spring"))
                .thenReturn(List.of(springDocument));

        Page<SearchResultDTO> results =
                searchService.search("Java Spring", 0, 10);

        assertEquals(2, results.getTotalElements());
        verify(documentRepository).searchByKeyword("java");
        verify(documentRepository).searchByKeyword("spring");
    }

    @Test
    void searchShouldNotReturnDuplicateDocumentsForMultipleKeywords()
            throws Exception {

        Document javaDocument = new Document(
                "Java Spring Programming",
                "Learn Java and Spring basics",
                "https://example.com/duplicate"
        );

        Document springDocument = new Document(
                "Java Spring Programming",
                "Learn Java and Spring basics",
                "https://example.com/duplicate"
        );

        // Both objects represent the same database record.
        ReflectionTestUtils.setField(javaDocument, "id", 10L);
        ReflectionTestUtils.setField(springDocument, "id", 10L);

        when(documentRepository.searchByKeyword("java"))
                .thenReturn(List.of(javaDocument));

        when(documentRepository.searchByKeyword("spring"))
                .thenReturn(List.of(springDocument));

        when(searxngService.search("Java Spring"))
                .thenReturn(List.of());

        Page<SearchResultDTO> results =
                searchService.search("Java Spring", 0, 10);

        assertEquals(1, results.getTotalElements());
        assertEquals(1, results.getContent().size());
        assertEquals(
                "Java Spring Programming",
                results.getContent().get(0).getTitle()
        );
    }

}