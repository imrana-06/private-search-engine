
package com.searchengine.private_search_engine.ocr;

import com.searchengine.private_search_engine.dto.SearchResultDTO;
import com.searchengine.private_search_engine.entity.Document;
import com.searchengine.private_search_engine.repository.DocumentRepository;
import com.searchengine.private_search_engine.service.OCRSearchPage;
import com.searchengine.private_search_engine.service.SearchService;
import com.searchengine.private_search_engine.service.SearXNGService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OCRChunkSearchTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private SearXNGService searxngService;

    @InjectMocks
    private SearchService searchService;

    @Test
    void shouldNotReturnDuplicateDocumentsAcrossOCRChunks()
            throws Exception {

        Document firstInstance = new Document(
                "There Is Another Sky",
                "There is another sky by Emily Dickinson",
                "https://example.com/poem"
        );

        Document secondInstance = new Document(
                "There Is Another Sky",
                "There is another sky by Emily Dickinson",
                "https://example.com/poem"
        );

        ReflectionTestUtils.setField(firstInstance, "id", 10L);
        ReflectionTestUtils.setField(secondInstance, "id", 10L);

        when(documentRepository.searchByKeyword("another"))
                .thenReturn(List.of(firstInstance));

        when(documentRepository.searchByKeyword("sky"))
                .thenReturn(List.of(secondInstance));

        when(searxngService.search("another sky"))
                .thenReturn(List.of());

        OCRSearchPage response = searchService.searchChunks(
                "another sky",
                List.of("another", "sky"),
                null,
                0,
                10
        );

        Page<SearchResultDTO> results = response.results();

        assertEquals(1, results.getTotalElements());
        assertEquals(1, results.getContent().size());
        assertEquals(
                "There Is Another Sky",
                results.getContent().get(0).getTitle()
        );

        verify(documentRepository).searchByKeyword("another");
        verify(documentRepository).searchByKeyword("sky");
        verify(searxngService).search("another sky");
    }
}
