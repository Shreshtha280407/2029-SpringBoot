package com.devconnect.DevConnect.service;

import com.devconnect.DevConnect.dto.developer.DeveloperResponseDTO;
import com.devconnect.DevConnect.dto.developer.DeveloperWriteRequestDTO;
import com.devconnect.DevConnect.dto.developer.PatchDeveloperRequestDTO;

import java.util.List;

public interface DeveloperService {
    List<DeveloperResponseDTO> getAllDevelopers();

    DeveloperResponseDTO getDeveloperById(Long id);

    List<DeveloperResponseDTO> getDevelopersBySkill(String skill);

    DeveloperResponseDTO createDeveloper(DeveloperWriteRequestDTO request);

    DeveloperResponseDTO replaceDeveloper(Long id, DeveloperWriteRequestDTO request);

    DeveloperResponseDTO updateDeveloper(Long id, PatchDeveloperRequestDTO request);
}
