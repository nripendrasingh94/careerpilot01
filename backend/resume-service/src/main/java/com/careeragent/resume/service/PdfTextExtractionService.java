package com.careeragent.resume.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Slf4j
@Service
public class PdfTextExtractionService {

    public String extractText(MultipartFile file) {
        if (!isPdfFile(file)) {
            throw new IllegalArgumentException("File must be a PDF");
        }

        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            
            log.info("Extracted {} characters from PDF: {}", text.length(), file.getOriginalFilename());
            return text;
        } catch (IOException e) {
            log.error("Failed to extract text from PDF: {}", file.getOriginalFilename(), e);
            throw new RuntimeException("Failed to process PDF file", e);
        }
    }

    public String extractText(byte[] pdfBytes) {
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        } catch (IOException e) {
            log.error("Failed to extract text from PDF bytes", e);
            throw new RuntimeException("Failed to process PDF file", e);
        }
    }

    public int getPageCount(MultipartFile file) {
        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            return document.getNumberOfPages();
        } catch (IOException e) {
            log.error("Failed to get page count", e);
            return 0;
        }
    }

    private boolean isPdfFile(MultipartFile file) {
        String contentType = file.getContentType();
        String filename = file.getOriginalFilename();
        return contentType != null && contentType.equals("application/pdf") ||
               (filename != null && filename.toLowerCase().endsWith(".pdf"));
    }
}
