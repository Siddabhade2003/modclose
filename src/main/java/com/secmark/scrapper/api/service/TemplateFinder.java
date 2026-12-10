package com.secmark.scrapper.api.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import com.itextpdf.kernel.pdf.canvas.parser.listener.SimpleTextExtractionStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import com.secmark.scrapper.api.vo.TemplateVO;

/** Selects a company template from the marker rules and metadata already in its XML resource. */
public class TemplateFinder {
    private static final Logger logger = LoggerFactory.getLogger(TemplateFinder.class);

    /*
     * Keep the resources explicit: these are the three supported company templates, and loading
     * each independently prevents one company's XML from masking another company's markers.
     */
    private static final List<String> TEMPLATE_RESOURCES = Arrays.asList(
            "/nuvama_template.xml",
            "/upstox_Template.xml",
            "/phonePe_Template.xml",
            "/bajaj_Template.xml",
            "/fyers_Template.xml"
    );

    public TemplateVO findTemplate(byte[] pdfBytes)
            throws ParserConfigurationException, SAXException, IOException {
        List<Document> templateDocuments = loadTemplateDocuments();

        try (PdfReader reader = new PdfReader(new ByteArrayInputStream(pdfBytes));
             PdfDocument pdfDocument = new PdfDocument(reader)) {
            List<String> pageTexts = extractPageTexts(pdfDocument);

            // Explicit marker rules take precedence because they identify a specific form.
            for (Document document : templateDocuments) {
                TemplateVO match = findByExplicitMarker(document, pageTexts);
                if (match != null) {
                    return match;
                }
            }

            // Nuvama's existing templates declare mainPageText but do not declare findTemplate
            // markers. Use that metadata as a fallback so its XML remains unchanged.
            TemplateVO fallback = findByTemplateMetadata(templateDocuments, pageTexts);
            if (fallback == null) {
                logger.info("No company template matched the PDF");
            }
            return fallback;
        }
    }

    private List<Document> loadTemplateDocuments()
            throws ParserConfigurationException, SAXException, IOException {
        List<Document> documents = new ArrayList<>();
        for (String resource : TEMPLATE_RESOURCES) {
            try (InputStream input = getClass().getResourceAsStream(resource)) {
                if (input == null) {
                    logger.warn("Template resource {} was not found on the classpath", resource);
                    continue;
                }
                DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                factory.setXIncludeAware(false);
                factory.setExpandEntityReferences(false);
                DocumentBuilder builder = factory.newDocumentBuilder();
                documents.add(builder.parse(input));
            }
        }
        return documents;
    }

    private List<String> extractPageTexts(PdfDocument pdfDocument) {
        List<String> pageTexts = new ArrayList<>();
        for (int pageNumber = 1; pageNumber <= pdfDocument.getNumberOfPages(); pageNumber++) {
            String text = PdfTextExtractor.getTextFromPage(
                    pdfDocument.getPage(pageNumber), new SimpleTextExtractionStrategy());
            pageTexts.add(normalize(text));
        }
        return pageTexts;
    }

    private TemplateVO findByExplicitMarker(Document document, List<String> pageTexts) {
        NodeList markers = document.getElementsByTagName("findTemplate");
        for (int markerIndex = 0; markerIndex < markers.getLength(); markerIndex++) {
            NamedNodeMap attributes = markers.item(markerIndex).getAttributes();
            Node pageAttribute = attributes.getNamedItem("page");
            Node textAttribute = attributes.getNamedItem("text");
            Node nameAttribute = attributes.getNamedItem("templateName");
            if (pageAttribute == null || textAttribute == null || nameAttribute == null) {
                logger.warn("Ignoring an incomplete findTemplate marker");
                continue;
            }

            int pageNumber;
            try {
                pageNumber = Integer.parseInt(pageAttribute.getNodeValue());
            } catch (NumberFormatException exception) {
                logger.warn("Ignoring findTemplate marker with invalid page {}",
                        pageAttribute.getNodeValue());
                continue;
            }
            if (pageNumber < 1 || pageNumber > pageTexts.size()) {
                continue;
            }

            String markerText = normalize(textAttribute.getNodeValue());
            Node excludeTextAttribute = attributes.getNamedItem("excludeText");
            String excludeText = excludeTextAttribute == null
                    ? "" : normalize(excludeTextAttribute.getNodeValue());
            String pageText = pageTexts.get(pageNumber - 1);
            if (!markerText.isEmpty() && pageText.contains(markerText)
                    && (excludeText.isEmpty() || !pageText.contains(excludeText))) {
                TemplateVO match = createTemplateVO(document, nameAttribute.getNodeValue());
                if (match != null) {
                    return match;
                }
            }
        }
        return null;
    }

    private TemplateVO findByTemplateMetadata(List<Document> documents, List<String> pageTexts) {
        TemplateVO bestMatch = null;
        int bestScore = 0;
        for (Document document : documents) {
            NodeList templates = document.getElementsByTagName("template");
            for (int index = 0; index < templates.getLength(); index++) {
                Node templateNode = templates.item(index);
                NamedNodeMap attributes = templateNode.getAttributes();
                Node name = attributes.getNamedItem("name");
                Node mainPageText = attributes.getNamedItem("mainPageText");
                if (name == null || mainPageText == null) {
                    continue;
                }

                String mainMarker = normalize(mainPageText.getNodeValue());
                if (mainMarker.isEmpty() || !containsOnAnyPage(pageTexts, mainMarker)) {
                    continue;
                }

                int score = 1 + scoreVerifyTextRules(templateNode, pageTexts);
                if (score > bestScore) {
                    bestScore = score;
                    bestMatch = createTemplateVO(document, name.getNodeValue());
                }
            }
        }
        return bestMatch;
    }

    private int scoreVerifyTextRules(Node templateNode, List<String> pageTexts) {
        int score = 0;
        Set<String> matchedMarkers = new HashSet<>();
        NodeList rules = ((org.w3c.dom.Element) templateNode).getElementsByTagName("rule");
        for (int ruleIndex = 0; ruleIndex < rules.getLength(); ruleIndex++) {
            Node rule = rules.item(ruleIndex);
            NamedNodeMap attributes = rule.getAttributes();
            Node verifyText = attributes.getNamedItem("verifyText");
            if (verifyText != null) {
                String marker = normalize(verifyText.getNodeValue());
                if (marker.isEmpty()) {
                    continue;
                }
                Node pageNumber = attributes.getNamedItem("pageNumber");
                boolean found;
                if (pageNumber != null) {
                    try {
                        int pageIndex = Integer.parseInt(pageNumber.getNodeValue()) - 1;
                        found = pageIndex >= 0 && pageIndex < pageTexts.size()
                                && pageTexts.get(pageIndex).contains(marker);
                    } catch (NumberFormatException exception) {
                        found = containsOnAnyPage(pageTexts, marker);
                    }
                } else {
                    found = containsOnAnyPage(pageTexts, marker);
                }
                if (found && matchedMarkers.add(marker)) {
                    score++;
                }
            }
        }
        return score;
    }

    private boolean containsOnAnyPage(List<String> pageTexts, String marker) {
        for (String pageText : pageTexts) {
            if (pageText.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    private String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim()
                .toLowerCase(Locale.ROOT);
    }

    private TemplateVO createTemplateVO(Document document, String templateName) {
        NodeList templates = document.getElementsByTagName("template");
        for (int index = 0; index < templates.getLength(); index++) {
            Node templateNode = templates.item(index);
            NamedNodeMap attributes = templateNode.getAttributes();
            Node name = attributes.getNamedItem("name");
            if (name == null || !templateName.equals(name.getNodeValue())) {
                continue;
            }

            TemplateVO templateVO = new TemplateVO();
            templateVO.setTemplate(templateNode);
            templateVO.setTemplateName(name.getNodeValue());
            Node proofInfoLastPageText = attributes.getNamedItem("proofInfoLastPageText");
            Node proofInfoStartIndex = attributes.getNamedItem("proofInfoPageStartIndex");
            Node mainPageText = attributes.getNamedItem("mainPageText");
            if (proofInfoLastPageText != null) {
                templateVO.setProofInfoLastPageText(proofInfoLastPageText.getNodeValue());
            }
            if (proofInfoStartIndex != null) {
                try {
                    templateVO.setProofInfoPageStartIndex(
                            Integer.parseInt(proofInfoStartIndex.getNodeValue()));
                } catch (NumberFormatException exception) {
                    logger.warn("Ignoring invalid proofInfoPageStartIndex for template {}", templateName);
                }
            }
            if (mainPageText != null) {
                templateVO.setMainPageText(mainPageText.getNodeValue());
            }
            return templateVO;
        }
        logger.warn("Template {} referenced by a marker was not found", templateName);
        return null;
    }
}
