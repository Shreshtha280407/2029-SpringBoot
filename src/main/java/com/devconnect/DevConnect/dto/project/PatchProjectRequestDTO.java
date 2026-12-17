package com.devconnect.DevConnect.dto.project;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.URL;

import java.util.List;

public class PatchProjectRequestDTO {
    @JsonSetter(nulls = Nulls.FAIL)
    @Pattern(regexp = "(?Us).*\\S.*")
    @Size(max = 255)
    private String projectTitle;

    @JsonSetter(nulls = Nulls.FAIL)
    @Pattern(regexp = "(?Us).*\\S.*")
    @Size(max = 255)
    private String description;

    @JsonSetter(nulls = Nulls.FAIL)
    @Positive
    private Long ownerId;

    @JsonSetter(nulls = Nulls.FAIL)
    private List<@NotNull @Positive Long> techStackIds;

    @JsonSetter(nulls = Nulls.FAIL)
    @URL
    @Size(max = 255)
    private String githubUrl;

    @JsonSetter(nulls = Nulls.FAIL)
    private List<@NotNull @Valid ProjectMemberRequestDTO> members;

    public String projectTitle() {
        return projectTitle;
    }

    public String description() {
        return description;
    }

    public Long ownerId() {
        return ownerId;
    }

    public List<Long> techStackIds() {
        return techStackIds;
    }

    public String githubUrl() {
        return githubUrl;
    }

    public List<ProjectMemberRequestDTO> members() {
        return members;
    }
}
