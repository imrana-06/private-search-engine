package com.searchengine.private_search_engine.ocr;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class OCRServiceTest {

    @Autowired
    private OCRService ocrService;

    @Test
    void shouldExtractTextFromImage() throws Exception {

        ClassPathResource resource =
                new ClassPathResource("Nature-Poems-5.jpg");

        byte[] imageBytes = resource.getInputStream().readAllBytes();

        String extractedText = ocrService.extractText(imageBytes);

        System.out.println("OCR RESULT:");
        System.out.println(extractedText);

        assertNotNull(extractedText);
        assertFalse(extractedText.isBlank());
    }
}