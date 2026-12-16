package com.sabaresh.insurance.customer;

public record CustomerAddressResponse(
        Long id,
        String addressLine1,
        String addressLine2,
        String city,
        String region,
        String postalCode,
        String countryCode
) {
    static CustomerAddressResponse from(CustomerAddress address) {
        return new CustomerAddressResponse(
                address.getId(),
                address.getAddressLine1(),
                address.getAddressLine2(),
                address.getCity(),
                address.getRegion(),
                address.getPostalCode(),
                address.getCountryCode()
        );
    }
}
