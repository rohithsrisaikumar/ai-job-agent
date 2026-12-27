package com.example.jobautomation.application;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class ResumeTextExtractor {

    private final Path resumePath;

    public ResumeTextExtractor(@Value("${application-agent.resume-path}") String resumePath) {
        this.resumePath = Path.of(resumePath).toAbsolutePath().normalize();
    }

    public Path resumePath() {
        if (!Files.isRegularFile(resumePath) || !Files.isReadable(resumePath)) {
            throw new IllegalStateException("Configured resume file is missing or unreadable");
        }
        return resumePath;
    }

    public String extractText() {
        try (var document = Loader.loadPDF(resumePath().toFile())) {
            String text = new PDFTextStripper().getText(document).trim();
            if (text.isEmpty()) {
                throw new IllegalStateException("The configured resume PDF contains no extractable text");
            }
            return text;
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read the configured resume PDF", exception);
        }
    }
}
