package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.dto.developer.DeveloperResponseDTO;
import com.devconnect.DevConnect.dto.developer.DeveloperWriteRequestDTO;
import com.devconnect.DevConnect.dto.developer.PatchDeveloperRequestDTO;
import com.devconnect.DevConnect.exception.ResourceConflictException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.model.Developer;
import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.DeveloperRepository;
import com.devconnect.DevConnect.service.DeveloperService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class DeveloperServiceImpl implements DeveloperService {
    private final DeveloperRepository developerRepository;
    private final SkillResolver skillResolver;

    DeveloperServiceImpl(DeveloperRepository developerRepository, SkillResolver skillResolver) {
        this.developerRepository = developerRepository;
        this.skillResolver = skillResolver;
    }

    @Override
    public List<DeveloperResponseDTO> getAllDevelopers() {
        return developerRepository.findAll(Sort.by("developerId")).stream().map(this::toResponse).toList();
    }

    @Override
    public DeveloperResponseDTO getDeveloperById(Long id) {
        return developerRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Developer", "id", id));
    }

    @Override
    public List<DeveloperResponseDTO> getDevelopersBySkill(String skill) {
        return developerRepository.findBySkillName(skill.strip()).stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public DeveloperResponseDTO createDeveloper(DeveloperWriteRequestDTO request) {
        if (developerRepository.existsByEmailOrPhoneNumber(request.email(), request.phoneNumber())) {
            throw duplicateContact();
        }
        return writeDeveloper(new Developer(), request);
    }

    @Override
    @Transactional
    public DeveloperResponseDTO replaceDeveloper(Long id, DeveloperWriteRequestDTO request) {
        Developer developer = findForUpdate(id);
        checkContact(id, request.email(), request.phoneNumber());
        return writeDeveloper(developer, request);
    }

    @Override
    @Transactional
    public DeveloperResponseDTO updateDeveloper(Long id, PatchDeveloperRequestDTO request) {
        Developer developer = findForUpdate(id);
        if (request.email() != null || request.phoneNumber() != null) {
            String email = request.email() != null ? request.email() : developer.getEmail();
            String phoneNumber = request.phoneNumber() != null ? request.phoneNumber() : developer.getPhoneNumber();
            checkContact(id, email, phoneNumber);
            developer.setEmail(email);
            developer.setPhoneNumber(phoneNumber);
        }
        if (request.name() != null) {
            developer.setName(request.name());
        }
        if (request.bio() != null) {
            developer.setBio(request.bio());
        }
        if (request.githubUrl() != null) {
            developer.setGitHubURL(request.githubUrl());
        }
        if (request.linkedInUrl() != null) {
            developer.setLinkedInURL(request.linkedInUrl());
        }
        if (request.yearsOfExperience() != null) {
            developer.setYearsOfExperience(request.yearsOfExperience());
        }
        if (request.skillIds() != null) {
            developer.replaceSkills(skillResolver.resolve(request.skillIds()));
        }
        return save(developer);
    }

    private Developer findForUpdate(Long id) {
        return developerRepository.findLockedByDeveloperId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Developer", "id", id));
    }

    private void checkContact(Long id, String email, String phoneNumber) {
        if (developerRepository.existsWithOtherId(id, email, phoneNumber)) {
            throw duplicateContact();
        }
    }

    private DeveloperResponseDTO writeDeveloper(Developer developer, DeveloperWriteRequestDTO request) {
        developer.setName(request.name());
        developer.setEmail(request.email());
        developer.setPhoneNumber(request.phoneNumber());
        developer.setBio(request.bio());
        developer.setGitHubURL(request.githubUrl());
        developer.setLinkedInURL(request.linkedInUrl());
        developer.setYearsOfExperience(request.yearsOfExperience());
        developer.replaceSkills(skillResolver.resolve(request.skillIds()));
        return save(developer);
    }

    private DeveloperResponseDTO save(Developer developer) {
        try {
            return toResponse(developerRepository.saveAndFlush(developer));
        } catch (DataIntegrityViolationException exception) {
            // PostgreSQL unique constraints also guard against concurrent contact writes.
            if (exception.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw duplicateContact();
            }
            throw exception;
        }
    }

    private ResourceConflictException duplicateContact() {
        return new ResourceConflictException("A developer with that email or phone number already exists");
    }

    private DeveloperResponseDTO toResponse(Developer developer) {
        List<String> skills = developer.getSkills().stream().map(Skill::getName).distinct().sorted().toList();
        return new DeveloperResponseDTO(
                developer.getDeveloperId(), developer.getName(), developer.getEmail(), developer.getBio(),
                developer.getYearsOfExperience(), developer.getGitHubURL(), developer.getLinkedInURL(), skills,
                developer.getActiveProjectCount(), developer.getCreatedAt(), developer.getUpdatedAt()
        );
    }
}
