package com.axora.gestion.dto.organization;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrganizationRequest(

        @NotBlank(message = "Organization name is required")
        @Size(max = 150, message = "Name must not exceed 150 characters")
        String name,

        @NotBlank(message = "Organization type is required")
        String type,

        @NotBlank(message = "Address is required")
        String address,

        @NotBlank(message = "Contact email is required")
        @Email(message = "Invalid contact email")
        String contactEmail,

        @NotBlank(message = "Phone is required")
        String phone

) {
}