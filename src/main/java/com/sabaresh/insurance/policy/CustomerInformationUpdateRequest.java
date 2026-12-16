package com.sabaresh.insurance.policy;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CustomerInformationUpdateRequest(
        @Size(max = 100) @Pattern(regexp = ".*\\S.*") String firstName,
        @Size(max = 100) @Pattern(regexp = ".*\\S.*") String lastName,
        @Email @Size(max = 254) @Pattern(regexp = ".*\\S.*") String email,
        @Size(max = 32) String phoneNumber
) {

    public boolean hasChanges() {
        return firstName != null || lastName != null || email != null || phoneNumber != null;
    }
}
