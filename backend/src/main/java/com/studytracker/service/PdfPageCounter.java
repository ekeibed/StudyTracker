package com.studytracker.service;

import com.studytracker.exception.ApiException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Counts the pages of a PDF with Apache PDFBox (FR-03). */
@Component
public class PdfPageCounter {

    public int countPages(byte[] pdfBytes) {
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            return document.getNumberOfPages();
        } catch (InvalidPasswordException e) {
            throw ApiException.badRequest("This PDF is password-protected. Please upload an unprotected copy.");
        } catch (IOException e) {
            throw ApiException.badRequest("The file could not be read as a PDF");
        }
    }
}
