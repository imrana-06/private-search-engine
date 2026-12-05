package com.searchengine.private_search_engine.ocr;

import org.springframework.stereotype.Service;
import com.searchengine.private_search_engine.service.SearchService;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class OCRTextProcessor {

    public String cleanText(String extractedText) {

        if (extractedText == null || extractedText.isBlank()) {
            return "";
        }

        // Remove URLs
        String cleanedText = extractedText.replaceAll(
                "(?i)https?://\\S+|www\\.\\S+", ""
        );

        // Remove standalone website domains
        cleanedText = cleanedText.replaceAll(
                "(?i)\\b\\S+\\.(com|org|net|edu|gov|in)\\b", ""
        );

        // Replace line breaks with spaces
        cleanedText = cleanedText.replaceAll("\\s+", " ");

        // Remove unnecessary spaces
        cleanedText = cleanedText.trim();

        return cleanedText;
    }


    public String prepareSearchQuery(String extractedText) {

        String cleanedText = cleanText(extractedText);

        if (cleanedText.isBlank()) {
            return "";
        }

        String[] words = cleanedText.toLowerCase()
                .replaceAll("[^a-z0-9 ]", " ")
                .split("\\s+");

        Set<String> keywords = new LinkedHashSet<>();

        for (String word : words) {

            if (word.length() > 2
                    && !SearchService.STOP_WORDS.contains(word)) {
                keywords.add(word);
            }
        }

        return String.join(" ", keywords);
    }


    public List<String> splitIntoChunks(String text) {

        if (text == null || text.isBlank()) {
            return List.of();
        }

        int chunkSize = 500;

        List<String> chunks = new ArrayList<>();

        String[] sentences = text.split("(?<=[.!?])\\s+");

        StringBuilder currentChunk = new StringBuilder();

        for (String sentence : sentences) {

            if (currentChunk.length() + sentence.length() > chunkSize
                    && !currentChunk.isEmpty()) {

                chunks.add(currentChunk.toString().trim());
                currentChunk.setLength(0);
            }

            if (sentence.length() > chunkSize) {

                if (!currentChunk.isEmpty()) {
                    chunks.add(currentChunk.toString().trim());
                    currentChunk.setLength(0);
                }

                String[] words = sentence.split("\\s+");
                StringBuilder sentenceChunk = new StringBuilder();

                for (String word : words) {

                    if (sentenceChunk.length() + word.length() + 1 > chunkSize
                            && !sentenceChunk.isEmpty()) {

                        chunks.add(sentenceChunk.toString().trim());
                        sentenceChunk.setLength(0);
                    }

                    if (!sentenceChunk.isEmpty()) {
                        sentenceChunk.append(" ");
                    }

                    sentenceChunk.append(word);
                }

                if (!sentenceChunk.isEmpty()) {
                    chunks.add(sentenceChunk.toString().trim());
                }

            } else {

                if (!currentChunk.isEmpty()) {
                    currentChunk.append(" ");
                }

                currentChunk.append(sentence);
            }
        }

        if (!currentChunk.isEmpty()) {
            chunks.add(currentChunk.toString().trim());
        }

        return chunks;
    }
}