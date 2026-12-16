package com.sabaresh.insurance.customer;

import com.sabaresh.insurance.auth.UserAccount;
import com.sabaresh.insurance.auth.UserAccountRepository;
import com.sabaresh.insurance.auth.UserRole;
import com.sabaresh.insurance.shared.DuplicateResourceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CustomerServiceTest {

    private CustomerRepository customerRepository;
    private UserAccountRepository userAccountRepository;
    private BCryptPasswordEncoder passwordEncoder;
    private CustomerService customerService;

    @BeforeEach
    void setUp() {
        customerRepository = mock(CustomerRepository.class);
        userAccountRepository = mock(UserAccountRepository.class);
        passwordEncoder = new BCryptPasswordEncoder(4);
        customerService = new CustomerService(
                customerRepository,
                mock(CustomerAddressRepository.class),
                userAccountRepository,
                passwordEncoder
        );
    }

    @Test
    void registrationNormalizesEmailAndStoresOnlyBcryptPasswordHash() {
        when(customerRepository.existsByEmailIgnoreCase("member@example.com")).thenReturn(false);
        when(userAccountRepository.existsByEmailIgnoreCase("member@example.com")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CustomerResponse result = customerService.register(new CustomerRegistrationRequest(
                "  Alex ",
                "  Smith ",
                " Member@Example.com ",
                " 555-0100 ",
                "secure-passphrase-123"
        ));

        assertEquals("Alex", result.firstName());
        assertEquals("Smith", result.lastName());
        assertEquals("member@example.com", result.email());

        var accountCaptor = org.mockito.ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).save(accountCaptor.capture());
        UserAccount account = accountCaptor.getValue();
        assertEquals(UserRole.CUSTOMER, account.getRole());
        assertEquals("member@example.com", account.getEmail());
        assertTrue(passwordEncoder.matches("secure-passphrase-123", account.getPasswordHash()));
        assertTrue(account.getPasswordHash().startsWith("$2"));
    }

    @Test
    void registrationRejectsAnExistingEmailBeforeCreatingRecords() {
        when(customerRepository.existsByEmailIgnoreCase("member@example.com")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> customerService.register(
                new CustomerRegistrationRequest("Alex", "Smith", "member@example.com", null, "secure-passphrase-123")
        ));

        verify(customerRepository, never()).save(any(Customer.class));
        verify(userAccountRepository, never()).save(any(UserAccount.class));
    }
}
