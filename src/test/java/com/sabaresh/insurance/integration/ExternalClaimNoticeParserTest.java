package com.sabaresh.insurance.integration;

import com.sabaresh.insurance.shared.InvalidRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExternalClaimNoticeParserTest {

    private final ExternalClaimNoticeParser parser = new ExternalClaimNoticeParser();

    @Test
    void parsesAValidClaimNotice() {
        ExternalClaimNotice notice = parser.parse(validXml());

        assertEquals("POL-1", notice.policyNumber());
        assertEquals(LocalDate.parse("2026-03-10"), notice.incidentDate());
        assertEquals("Vehicle damage & repair costs were reported.", notice.description());
        assertEquals(new BigDecimal("1250.00"), notice.requestedAmount());
        assertEquals("USD", notice.currency());
    }

    @Test
    void rejectsDuplicateUnknownAndMissingFields() {
        assertThrows(InvalidRequestException.class, () -> parser.parse(validXml().replace(
                "<Currency>USD</Currency>",
                "<Currency>USD</Currency><Currency>USD</Currency>"
        )));
        assertThrows(InvalidRequestException.class, () -> parser.parse(validXml().replace(
                "<Currency>USD</Currency>",
                "<Currency>USD</Currency><Unexpected>value</Unexpected>"
        )));
        assertThrows(InvalidRequestException.class, () -> parser.parse(validXml().replace(
                "<InsuranceClaimNotice>",
                "<InsuranceClaimNotice source=\"untrusted\">"
        )));
        assertThrows(InvalidRequestException.class, () -> parser.parse(validXml().replace(
                "<InsuranceClaimNotice>",
                "<InsuranceClaimNotice>unexpected"
        )));
        assertThrows(InvalidRequestException.class, () -> parser.parse(
                validXml().replace("<Currency>USD</Currency>", "")
        ));
    }

    @Test
    void rejectsExternalEntityDeclarations() {
        String xml = """
                <!DOCTYPE InsuranceClaimNotice [
                    <!ENTITY xxe SYSTEM "file:///etc/passwd">
                ]>
                <InsuranceClaimNotice>
                    <PolicyNumber>POL-1</PolicyNumber>
                    <IncidentDate>2026-03-10</IncidentDate>
                    <Description>&xxe;</Description>
                    <RequestedAmount>1250.00</RequestedAmount>
                    <Currency>USD</Currency>
                </InsuranceClaimNotice>
                """;

        assertThrows(InvalidRequestException.class, () -> parser.parse(xml));
    }

    @Test
    void rejectsInvalidDatesAmountsAndOversizedXml() {
        assertThrows(InvalidRequestException.class, () -> parser.parse(
                validXml().replace("2026-03-10", "not-a-date")
        ));
        assertThrows(InvalidRequestException.class, () -> parser.parse(
                validXml().replace("1250.00", "-1")
        ));
        assertThrows(InvalidRequestException.class, () -> parser.parse("x".repeat(1_000_001)));
    }

    private String validXml() {
        return """
                <InsuranceClaimNotice>
                    <PolicyNumber>POL-1</PolicyNumber>
                    <IncidentDate>2026-03-10</IncidentDate>
                    <Description>Vehicle damage &amp; repair costs were reported.</Description>
                    <RequestedAmount>1250.00</RequestedAmount>
                    <Currency>USD</Currency>
                </InsuranceClaimNotice>
                """;
    }
}
