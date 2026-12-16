package com.sabaresh.insurance.customer;

import org.springframework.data.domain.Page;

import java.util.List;

public record CustomerPageResponse(
        List<CustomerResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    static CustomerPageResponse from(Page<Customer> customers) {
        return new CustomerPageResponse(
                customers.getContent().stream().map(CustomerResponse::from).toList(),
                customers.getNumber(),
                customers.getSize(),
                customers.getTotalElements(),
                customers.getTotalPages()
        );
    }
}
