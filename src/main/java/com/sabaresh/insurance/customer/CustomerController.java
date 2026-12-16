package com.sabaresh.insurance.customer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    public ResponseEntity<CustomerResponse> register(@Valid @RequestBody CustomerRegistrationRequest request) {
        CustomerResponse customer = customerService.register(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(customer.id())
                .toUri();
        return ResponseEntity.created(location).body(customer);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'POLICY_AGENT', 'UNDERWRITER')")
    public CustomerPageResponse search(
            @RequestParam(defaultValue = "") @Size(max = 150) String query,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return customerService.search(query, page, size);
    }

    @GetMapping("/{customerId}")
    @PreAuthorize("@customerAuthorization.canRead(authentication, #customerId)")
    public CustomerResponse get(@PathVariable @Positive Long customerId) {
        return customerService.get(customerId);
    }

    @PutMapping("/{customerId}")
    @PreAuthorize("@customerAuthorization.canManage(authentication, #customerId)")
    public CustomerResponse update(
            @PathVariable @Positive Long customerId,
            @Valid @RequestBody CustomerProfileRequest request
    ) {
        return customerService.updateProfile(customerId, request);
    }

    @GetMapping("/{customerId}/addresses")
    @PreAuthorize("@customerAuthorization.canManage(authentication, #customerId)")
    public List<CustomerAddressResponse> getAddresses(@PathVariable @Positive Long customerId) {
        return customerService.getAddresses(customerId);
    }

    @PostMapping("/{customerId}/addresses")
    @PreAuthorize("@customerAuthorization.canManage(authentication, #customerId)")
    public ResponseEntity<CustomerAddressResponse> addAddress(
            @PathVariable @Positive Long customerId,
            @Valid @RequestBody AddressRequest request
    ) {
        CustomerAddressResponse address = customerService.addAddress(customerId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{addressId}")
                .buildAndExpand(address.id())
                .toUri();
        return ResponseEntity.created(location).body(address);
    }

    @PutMapping("/{customerId}/addresses/{addressId}")
    @PreAuthorize("@customerAuthorization.canManage(authentication, #customerId)")
    public CustomerAddressResponse updateAddress(
            @PathVariable @Positive Long customerId,
            @PathVariable @Positive Long addressId,
            @Valid @RequestBody AddressRequest request
    ) {
        return customerService.updateAddress(customerId, addressId, request);
    }

    @DeleteMapping("/{customerId}/addresses/{addressId}")
    @PreAuthorize("@customerAuthorization.canManage(authentication, #customerId)")
    public ResponseEntity<Void> deleteAddress(
            @PathVariable @Positive Long customerId,
            @PathVariable @Positive Long addressId
    ) {
        customerService.deleteAddress(customerId, addressId);
        return ResponseEntity.noContent().build();
    }
}
