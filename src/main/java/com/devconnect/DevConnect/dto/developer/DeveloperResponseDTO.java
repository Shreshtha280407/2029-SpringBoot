package com.devconnect.DevConnect.dto.developer;

import java.time.LocalDateTime;
import java.util.List;

public record DeveloperResponseDTO(
        Long id,
        String name,
        String email,
        String bio,
        Double yearsOfExperience,
        String githubUrl,
        String linkedinUrl,
        List<String> skills,
        int activeProjectCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
