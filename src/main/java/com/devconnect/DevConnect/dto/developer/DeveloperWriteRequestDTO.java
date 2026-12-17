package com.devconnect.DevConnect.dto.developer;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.URL;

import java.util.List;

public record DeveloperWriteRequestDTO(
        @NotBlank @Size(min = 2, max = 100) String name,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Pattern(regexp = "^\\+[1-9]\\d{6,14}$") @Size(min = 8, max = 16) String phoneNumber,
        @NotBlank @Size(max = 2000) String bio,
        @URL @Size(max = 255) String githubUrl,
        @JsonAlias("linkedinUrl") @URL @Size(max = 255) String linkedInUrl,
        @NotNull @DecimalMin("0") @DecimalMax("60") Double yearsOfExperience,
        List<@NotNull @Positive Long> skillIds
) {}
