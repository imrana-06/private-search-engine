package com.searchengine.private_search_engine.ocr;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

@Service
public class OCRService {

    @Value("${ocr.tesseract.path}")
    private String tesseractPath;

    @Value("${ocr.tesseract.datapath}")
    private String tessdataPath;

    public String extractText(byte[] imageBytes) throws IOException, InterruptedException {

        Path tempImage = null;
        Path tempOutput = null;
        Path tempError = null;

        try {

            tempImage = Files.createTempFile("ocr-image-", ".jpg");
            tempOutput = Files.createTempFile("ocr-output-", ".txt");
            tempError = Files.createTempFile("ocr-error-", ".txt");

            Files.write(tempImage, imageBytes);

            ProcessBuilder processBuilder = new ProcessBuilder(
                    tesseractPath,
                    tempImage.toString(),
                    "stdout",
                    "-l",
                    "eng",
                    "--tessdata-dir",
                    tessdataPath
            );

            processBuilder.redirectOutput(tempOutput.toFile());
            processBuilder.redirectError(tempError.toFile());

            Process process = processBuilder.start();

            boolean finished = process.waitFor(60, TimeUnit.SECONDS);

            if (!finished) {
                process.destroyForcibly();
                process.waitFor();
                throw new IOException("OCR process timed out after 60 seconds.");
            }

            String errorOutput = Files.readString(
                    tempError, StandardCharsets.UTF_8
            );

            if (process.exitValue() != 0) {
                throw new IOException("OCR failed: " + errorOutput);
            }

            String extractedText = Files.readString(
                    tempOutput, StandardCharsets.UTF_8
            ).trim();

            if (extractedText.isBlank()) {
                throw new IOException("No text was detected in the image.");
            }

            return extractedText;

        } finally {
            if (tempImage != null) {
                Files.deleteIfExists(tempImage);
            }

            if (tempOutput != null) {
                Files.deleteIfExists(tempOutput);
            }

            if (tempError != null) {
                Files.deleteIfExists(tempError);
            }
        }
    }
}