package com.devconnect.DevConnect.service;

import com.devconnect.DevConnect.dto.project.PatchProjectRequestDTO;
import com.devconnect.DevConnect.dto.project.ProjectResponseDTO;
import com.devconnect.DevConnect.dto.project.ProjectWriteRequestDTO;

import java.util.List;

public interface ProjectService {
    List<ProjectResponseDTO> getAllProjects();

    ProjectResponseDTO getProjectById(Long id);

    List<ProjectResponseDTO> getProjectsBySkill(String skill);

    List<ProjectResponseDTO> getProjectsByDeveloperId(Long id);

    ProjectResponseDTO createProject(ProjectWriteRequestDTO request);

    ProjectResponseDTO replaceProject(Long id, ProjectWriteRequestDTO request);

    ProjectResponseDTO updateProject(Long id, PatchProjectRequestDTO request);
}
