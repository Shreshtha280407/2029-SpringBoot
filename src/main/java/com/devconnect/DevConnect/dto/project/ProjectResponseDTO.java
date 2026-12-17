package com.devconnect.DevConnect.dto.project;

import com.devconnect.DevConnect.model.ProjectMemberRole;

import java.time.LocalDateTime;
import java.util.List;

public record ProjectResponseDTO(
        Long id,
        String projectTitle,
        String description,
        Long ownerId,
        List<String> techStack,
        String githubUrl,
        List<Member> members,
        LocalDateTime createdAt
) {
    public record Member(Long developerId, ProjectMemberRole role, LocalDateTime joinedAt) {}
}
