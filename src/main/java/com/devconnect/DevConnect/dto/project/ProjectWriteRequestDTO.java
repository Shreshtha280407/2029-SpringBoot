package com.devconnect.DevConnect.dto.project;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.URL;

import java.util.List;

public record ProjectWriteRequestDTO(
        @NotBlank @Size(max = 255) String projectTitle,
        @NotBlank @Size(max = 255) String description,
        @NotNull @Positive Long ownerId,
        List<@NotNull @Positive Long> techStackIds,
        @URL @Size(max = 255) String githubUrl,
        List<@NotNull @Valid ProjectMemberRequestDTO> members
) {}
