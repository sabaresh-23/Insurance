package com.sabaresh.insurance.document;

import com.sabaresh.insurance.claim.ClaimRepository;
import com.sabaresh.insurance.policy.Policy;
import com.sabaresh.insurance.policy.PolicyRepository;
import com.sabaresh.insurance.shared.InvalidRequestException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InsuranceDocumentServiceTest {

    private final PolicyRepository policyRepository = mock(PolicyRepository.class);
    private final ClaimRepository claimRepository = mock(ClaimRepository.class);
    private final InsuranceDocumentRepository documentRepository = mock(InsuranceDocumentRepository.class);
    private final DocumentStorage documentStorage = mock(DocumentStorage.class);
    private final InsuranceDocumentService service = new InsuranceDocumentService(
            policyRepository, claimRepository, documentRepository, documentStorage
    );

    @AfterEach
    void clearTransactionSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void storesSupportedPdfContentAndOnlyReturnsSafeMetadata() {
        Policy policy = mock(Policy.class);
        when(policy.getPolicyNumber()).thenReturn("POL-1");
        when(policyRepository.findByPolicyNumberIgnoreCase("POL-1")).thenReturn(Optional.of(policy));
        when(documentRepository.save(any(InsuranceDocument.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        TransactionSynchronizationManager.initSynchronization();

        InsuranceDocumentResponse response = service.uploadToPolicy(
                "POL-1",
                new MockMultipartFile(
                        "file", "..\\customer.pdf", "application/pdf", "%PDF-1.7 example".getBytes()
                ),
                "customer@example.com"
        );

        assertEquals("customer.pdf", response.fileName());
        assertEquals(DocumentType.POLICY, response.type());
        assertEquals("POL-1", response.policyNumber());
        assertEquals(64, response.sha256().length());
        verify(documentStorage).store(any(String.class), any(byte[].class));
    }

    @Test
    void rejectsContentThatDoesNotMatchTheDeclaredMediaType() {
        Policy policy = mock(Policy.class);
        when(policyRepository.findByPolicyNumberIgnoreCase("POL-1")).thenReturn(Optional.of(policy));

        assertThrows(InvalidRequestException.class, () -> service.uploadToPolicy(
                "POL-1",
                new MockMultipartFile("file", "malicious.pdf", "application/pdf", "not a pdf".getBytes()),
                "customer@example.com"
        ));
        verify(documentStorage, never()).store(any(String.class), any(byte[].class));
    }

    @Test
    void rejectsDocumentsAboveTheConfiguredSizeLimit() {
        Policy policy = mock(Policy.class);
        when(policyRepository.findByPolicyNumberIgnoreCase("POL-1")).thenReturn(Optional.of(policy));
        byte[] oversizedPdf = new byte[10 * 1024 * 1024 + 1];
        oversizedPdf[0] = '%';
        oversizedPdf[1] = 'P';
        oversizedPdf[2] = 'D';
        oversizedPdf[3] = 'F';
        oversizedPdf[4] = '-';

        assertThrows(InvalidRequestException.class, () -> service.uploadToPolicy(
                "POL-1",
                new MockMultipartFile("file", "customer.pdf", "application/pdf", oversizedPdf),
                "customer@example.com"
        ));
        verify(documentStorage, never()).store(any(String.class), any(byte[].class));
    }

    @Test
    void removesStoredBytesWhenMetadataPersistenceFails() {
        Policy policy = mock(Policy.class);
        when(policyRepository.findByPolicyNumberIgnoreCase("POL-1")).thenReturn(Optional.of(policy));
        when(documentRepository.save(any(InsuranceDocument.class)))
                .thenThrow(new IllegalStateException("database failure"));
        TransactionSynchronizationManager.initSynchronization();

        assertThrows(IllegalStateException.class, () -> service.uploadToPolicy(
                "POL-1",
                new MockMultipartFile("file", "customer.pdf", "application/pdf", "%PDF-1.7".getBytes()),
                "customer@example.com"
        ));
        verify(documentStorage).delete(any(String.class));
    }

    @Test
    void removesStoredBytesWhenTheDatabaseTransactionRollsBack() {
        Policy policy = mock(Policy.class);
        when(policy.getPolicyNumber()).thenReturn("POL-1");
        when(policyRepository.findByPolicyNumberIgnoreCase("POL-1")).thenReturn(Optional.of(policy));
        when(documentRepository.save(any(InsuranceDocument.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        TransactionSynchronizationManager.initSynchronization();

        service.uploadToPolicy(
                "POL-1",
                new MockMultipartFile("file", "customer.pdf", "application/pdf", "%PDF-1.7".getBytes()),
                "customer@example.com"
        );
        TransactionSynchronization synchronization =
                TransactionSynchronizationManager.getSynchronizations().get(0);
        synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);

        verify(documentStorage).delete(any(String.class));
    }
}
