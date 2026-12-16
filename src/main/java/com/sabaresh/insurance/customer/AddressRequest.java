package com.sabaresh.insurance.customer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank @Size(max = 200) String addressLine1,
        @Size(max = 200) String addressLine2,
        @NotBlank @Size(max = 100) String city,
        @Size(max = 100) String region,
        @NotBlank @Size(max = 24) String postalCode,
        @NotBlank @Pattern(regexp = "(?i)[a-z]{2}", message = "must be a two-letter ISO country code")
        String countryCode
) {
}
