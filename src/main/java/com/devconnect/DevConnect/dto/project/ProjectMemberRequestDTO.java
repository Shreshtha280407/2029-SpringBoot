package com.devconnect.DevConnect.dto.project;

import com.devconnect.DevConnect.model.ProjectMemberRole;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ProjectMemberRequestDTO(
        @NotNull @Positive Long developerId,
        @NotNull ProjectMemberRole role
) {}
