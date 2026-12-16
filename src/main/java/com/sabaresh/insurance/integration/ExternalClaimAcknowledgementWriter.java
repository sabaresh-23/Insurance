package com.sabaresh.insurance.integration;

import org.springframework.stereotype.Component;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import java.io.StringWriter;

@Component
public class ExternalClaimAcknowledgementWriter {

    public String write(ExternalClaimAcknowledgement acknowledgement) {
        StringWriter output = new StringWriter();
        try {
            var writer = XMLOutputFactory.newFactory().createXMLStreamWriter(output);
            writer.writeStartDocument("UTF-8", "1.0");
            writer.writeStartElement("InsuranceClaimAcknowledgement");
            writer.writeStartElement("ClaimNumber");
            writer.writeCharacters(acknowledgement.claimNumber());
            writer.writeEndElement();
            writer.writeStartElement("PolicyNumber");
            writer.writeCharacters(acknowledgement.policyNumber());
            writer.writeEndElement();
            writer.writeStartElement("Status");
            writer.writeCharacters(acknowledgement.status().name());
            writer.writeEndElement();
            writer.writeStartElement("ReceivedAt");
            writer.writeCharacters(acknowledgement.receivedAt().toString());
            writer.writeEndElement();
            writer.writeEndElement();
            writer.writeEndDocument();
            writer.close();
            return output.toString();
        } catch (XMLStreamException exception) {
            throw new IllegalStateException("Could not serialize claim acknowledgement XML", exception);
        }
    }
}
