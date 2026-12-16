package com.sabaresh.insurance.integration;

import com.sabaresh.insurance.shared.InvalidRequestException;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@Component
public class ExternalClaimNoticeParser {

    private static final int MAX_XML_LENGTH = 1_000_000;
    private static final Set<String> ALLOWED_FIELDS = Set.of(
            "PolicyNumber", "IncidentDate", "Description", "RequestedAmount", "Currency"
    );

    public ExternalClaimNotice parse(String xml) {
        if (xml == null || xml.isBlank() || xml.length() > MAX_XML_LENGTH) {
            throw new InvalidRequestException("XML claim notice must contain 1 to 1000000 characters");
        }

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

            Document document = factory.newDocumentBuilder()
                    .parse(new InputSource(new StringReader(xml)));
            return toNotice(document);
        } catch (InvalidRequestException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new InvalidRequestException("XML claim notice is malformed or contains disallowed XML features");
        }
    }

    private ExternalClaimNotice toNotice(Document document) {
        Element root = document.getDocumentElement();
        if (root == null
                || !"InsuranceClaimNotice".equals(root.getTagName())
                || root.hasAttributes()) {
            throw new InvalidRequestException("Expected InsuranceClaimNotice as the XML root element");
        }

        Map<String, String> fields = new HashMap<>();
        for (Node node = root.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                if ((node.getNodeType() == Node.TEXT_NODE
                        || node.getNodeType() == Node.CDATA_SECTION_NODE)
                        && !node.getTextContent().isBlank()) {
                    throw new InvalidRequestException("XML claim notice contains unexpected text");
                }
                continue;
            }
            Element element = (Element) node;
            String name = element.getTagName();
            if (!ALLOWED_FIELDS.contains(name) || fields.containsKey(name) || element.hasAttributes()) {
                throw new InvalidRequestException("XML claim notice contains an unknown or duplicate field");
            }
            if (element.getChildNodes().getLength() != 1
                    || (element.getFirstChild().getNodeType() != Node.TEXT_NODE
                    && element.getFirstChild().getNodeType() != Node.CDATA_SECTION_NODE)) {
                throw new InvalidRequestException("XML claim notice fields must contain plain text only");
            }
            fields.put(name, element.getTextContent().strip());
        }
        if (!fields.keySet().equals(ALLOWED_FIELDS)) {
            throw new InvalidRequestException("XML claim notice is missing one or more required fields");
        }

        String policyNumber = fields.get("PolicyNumber");
        String description = fields.get("Description");
        String currency = fields.get("Currency");
        if (policyNumber.isBlank() || policyNumber.length() > 40) {
            throw new InvalidRequestException("PolicyNumber must contain 1 to 40 characters");
        }
        if (description.length() < 20 || description.length() > 2000) {
            throw new InvalidRequestException("Description must contain 20 to 2000 characters");
        }
        if (!currency.matches("[A-Z]{3}")) {
            throw new InvalidRequestException("Currency must be a three-letter uppercase code");
        }

        try {
            LocalDate incidentDate = LocalDate.parse(fields.get("IncidentDate"));
            BigDecimal requestedAmount = new BigDecimal(fields.get("RequestedAmount"));
            if (requestedAmount.signum() <= 0
                    || requestedAmount.stripTrailingZeros().scale() > 2
                    || requestedAmount.stripTrailingZeros().precision()
                    - requestedAmount.stripTrailingZeros().scale() > 17) {
                throw new InvalidRequestException("RequestedAmount must be positive and within supported precision");
            }
            return new ExternalClaimNotice(
                    policyNumber,
                    incidentDate,
                    description,
                    requestedAmount.setScale(2),
                    currency
            );
        } catch (DateTimeParseException | NumberFormatException exception) {
            throw new InvalidRequestException("IncidentDate or RequestedAmount has an invalid format");
        }
    }
}
