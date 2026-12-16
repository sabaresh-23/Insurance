package com.sabaresh.insurance.customer;

import com.sabaresh.insurance.auth.AuthService;
import com.sabaresh.insurance.auth.UserAccount;
import com.sabaresh.insurance.auth.UserAccountRepository;
import com.sabaresh.insurance.auth.UserRole;
import com.sabaresh.insurance.shared.DuplicateResourceException;
import com.sabaresh.insurance.shared.InvalidRequestException;
import com.sabaresh.insurance.shared.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class CustomerService {

    private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;

    private final CustomerRepository customerRepository;
    private final CustomerAddressRepository addressRepository;
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    public CustomerService(
            CustomerRepository customerRepository,
            CustomerAddressRepository addressRepository,
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.customerRepository = customerRepository;
        this.addressRepository = addressRepository;
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public CustomerResponse register(CustomerRegistrationRequest request) {
        String email = AuthService.normalizeEmail(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES) {
            throw new InvalidRequestException("Password must not exceed 72 UTF-8 bytes");
        }
        if (customerRepository.existsByEmailIgnoreCase(email)
                || userAccountRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists");
        }

        Customer customer = customerRepository.save(new Customer(
                request.firstName().strip(),
                request.lastName().strip(),
                email,
                normalizeOptional(request.phoneNumber())
        ));
        userAccountRepository.save(new UserAccount(
                email,
                passwordEncoder.encode(request.password()),
                UserRole.CUSTOMER,
                customer
        ));
        return CustomerResponse.from(customer);
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(Long customerId) {
        return CustomerResponse.from(findCustomer(customerId));
    }

    @Transactional(readOnly = true)
    public CustomerPageResponse search(String term, int page, int size) {
        Page<Customer> customers = customerRepository.search(
                term.strip(),
                PageRequest.of(page, size, Sort.by("lastName").ascending().and(Sort.by("firstName").ascending()))
        );
        return CustomerPageResponse.from(customers);
    }

    @Transactional
    public CustomerResponse updateProfile(Long customerId, CustomerProfileRequest request) {
        Customer customer = findCustomer(customerId);
        String email = AuthService.normalizeEmail(request.email());
        if (customerRepository.existsByEmailIgnoreCaseAndIdNot(email, customerId)) {
            throw new DuplicateResourceException("An account with this email already exists");
        }

        UserAccount account = userAccountRepository.findByCustomerId(customerId).orElse(null);
        if (account != null && userAccountRepository.existsByEmailIgnoreCaseAndIdNot(email, account.getId())) {
            throw new DuplicateResourceException("An account with this email already exists");
        }

        customer.updateProfile(
                request.firstName().strip(),
                request.lastName().strip(),
                email,
                normalizeOptional(request.phoneNumber())
        );
        if (account != null) {
            account.setEmail(email);
        }
        return CustomerResponse.from(customer);
    }

    @Transactional(readOnly = true)
    public List<CustomerAddressResponse> getAddresses(Long customerId) {
        findCustomer(customerId);
        return addressRepository.findAllByCustomerIdOrderById(customerId).stream()
                .map(CustomerAddressResponse::from)
                .toList();
    }

    @Transactional
    public CustomerAddressResponse addAddress(Long customerId, AddressRequest request) {
        Customer customer = findCustomer(customerId);
        return CustomerAddressResponse.from(addressRepository.save(new CustomerAddress(customer, request)));
    }

    @Transactional
    public CustomerAddressResponse updateAddress(Long customerId, Long addressId, AddressRequest request) {
        CustomerAddress address = findAddress(customerId, addressId);
        address.updateFrom(request);
        return CustomerAddressResponse.from(address);
    }

    @Transactional
    public void deleteAddress(Long customerId, Long addressId) {
        addressRepository.delete(findAddress(customerId, addressId));
    }

    private Customer findCustomer(Long customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));
    }

    private CustomerAddress findAddress(Long customerId, Long addressId) {
        return addressRepository.findByIdAndCustomerId(addressId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer address", addressId));
    }

    private String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
