package com.searchengine.private_search_engine.ocr;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OCRTextProcessorTest {

    private final OCRTextProcessor processor = new OCRTextProcessor();

    @Test
    void shouldCleanExtractedText() {

        String input = """
        THERE IS ANOTHER SKY
        BY EMILY DICKINSON

        Never mind faded forests, Austin,

        https://example.com
        weareteacherc.com
        """;

        String result = processor.cleanText(input);

        assertNotNull(result);
        assertFalse(result.isBlank());
        assertFalse(result.contains("https://"));
        assertTrue(result.contains("EMILY DICKINSON"));
        assertFalse(result.contains("weareteacherc.com"));
    }

    @Test
    void shouldPrepareSearchQuery() {

        String input = """
            java memory management work

            https://example.com
            """;

        String result = processor.prepareSearchQuery(input);

        assertEquals(
                "java memory management work",
                result
        );
    }

    @Test
    void shouldSplitTextAtSentenceBoundaries() {

        String input = "First sentence. ".repeat(40);

        List<String> chunks = processor.splitIntoChunks(input);

        assertTrue(chunks.size() > 1);

        for (String chunk : chunks) {
            assertFalse(chunk.isBlank());
        }
    }
    @Test
    void shouldSplitLongSentenceAtWordBoundaries() {

        String input = "searchengine ".repeat(100);

        List<String> chunks = processor.splitIntoChunks(input);

        assertTrue(chunks.size() > 1);

        for (String chunk : chunks) {
            assertTrue(chunk.length() <= 500);

            for (String word : chunk.split("\\s+")) {
                assertEquals("searchengine", word);
            }
        }

        String result = String.join(" ", chunks);

        assertEquals(
                input.trim().replaceAll("\\s+", " "),
                result.replaceAll("\\s+", " ")
        );
    }

    @Test
    void shouldPreserveAllTextWhenSplitting() {

        String input = "Java is powerful. ".repeat(50);

        List<String> chunks = processor.splitIntoChunks(input);

        String result = String.join(" ", chunks);

        assertEquals(
                input.trim().replaceAll("\\s+", " "),
                result.replaceAll("\\s+", " ")
        );
    }

    @Test
    void shouldGenerateSearchChunksFromPoemText() {

        String input = """
            THERE IS ANOTHER SKY
            BY EMILY DICKINSON

            There is another sky,
            Ever serene and fair,
            And there is another sunshine,
            Though it be darkness there;
            Never mind faded forests, Austin,
            Never mind silent fields -
            Here is a little forest,
            Whose leaf is ever green;
            Here is a brighter garden,
            Where not a frost has been;
            In its unfading flowers
            I hear the bright bee hum:
            Prithee, my brother,
            Into my garden come!
            """;

        String cleanedText = processor.prepareSearchQuery(input);

        List<String> chunks = processor.splitIntoChunks(cleanedText);

        assertFalse(chunks.isEmpty());
    }
}