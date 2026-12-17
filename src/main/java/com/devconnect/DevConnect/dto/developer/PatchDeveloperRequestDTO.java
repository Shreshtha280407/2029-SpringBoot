package com.devconnect.DevConnect.dto.developer;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.URL;

import java.util.List;

public class PatchDeveloperRequestDTO {
    @JsonSetter(nulls = Nulls.FAIL)
    @Pattern(regexp = "(?Us).*\\S.*")
    @Size(min = 2, max = 100)
    private String name;

    @JsonSetter(nulls = Nulls.FAIL)
    @Email
    @Size(min = 1, max = 255)
    private String email;

    @JsonSetter(nulls = Nulls.FAIL)
    @Pattern(regexp = "^\\+[1-9]\\d{6,14}$")
    @Size(min = 8, max = 16)
    private String phoneNumber;

    @JsonSetter(nulls = Nulls.FAIL)
    @Pattern(regexp = "(?Us).*\\S.*")
    @Size(max = 2000)
    private String bio;

    @JsonSetter(nulls = Nulls.FAIL)
    @URL
    @Size(max = 255)
    private String githubUrl;

    @JsonSetter(nulls = Nulls.FAIL)
    @JsonAlias("linkedinUrl")
    @URL
    @Size(max = 255)
    private String linkedInUrl;

    @JsonSetter(nulls = Nulls.FAIL)
    @DecimalMin("0")
    @DecimalMax("60")
    private Double yearsOfExperience;

    @JsonSetter(nulls = Nulls.FAIL)
    private List<@NotNull @Positive Long> skillIds;

    public String name() {
        return name;
    }

    public String email() {
        return email;
    }

    public String phoneNumber() {
        return phoneNumber;
    }

    public String bio() {
        return bio;
    }

    public String githubUrl() {
        return githubUrl;
    }

    public String linkedInUrl() {
        return linkedInUrl;
    }

    public Double yearsOfExperience() {
        return yearsOfExperience;
    }

    public List<Long> skillIds() {
        return skillIds;
    }
}
