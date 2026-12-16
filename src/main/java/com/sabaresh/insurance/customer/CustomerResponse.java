package com.sabaresh.insurance.customer;

import java.time.Instant;
import java.util.List;

public record CustomerResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String phoneNumber,
        List<CustomerAddressResponse> addresses,
        Instant createdAt,
        Instant updatedAt
) {
    static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getEmail(),
                customer.getPhoneNumber(),
                customer.getAddresses().stream().map(CustomerAddressResponse::from).toList(),
                customer.getCreatedAt(),
                customer.getUpdatedAt()
        );
    }
}
