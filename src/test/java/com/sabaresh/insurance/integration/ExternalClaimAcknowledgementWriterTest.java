package com.sabaresh.insurance.integration;

import com.sabaresh.insurance.claim.ClaimStatus;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExternalClaimAcknowledgementWriterTest {

    @Test
    void writesWellFormedXmlAndEscapesValues() throws Exception {
        String xml = new ExternalClaimAcknowledgementWriter().write(
                new ExternalClaimAcknowledgement(
                        "CLM<&1", "POL<&1", ClaimStatus.SUBMITTED, Instant.parse("2026-03-10T12:00:00Z")
                )
        );

        Document document = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml)));
        assertEquals("CLM<&1", document.getElementsByTagName("ClaimNumber").item(0).getTextContent());
        assertEquals("POL<&1", document.getElementsByTagName("PolicyNumber").item(0).getTextContent());
    }
}
