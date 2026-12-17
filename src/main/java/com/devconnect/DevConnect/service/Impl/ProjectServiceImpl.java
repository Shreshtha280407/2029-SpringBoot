package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.dto.project.PatchProjectRequestDTO;
import com.devconnect.DevConnect.dto.project.ProjectMemberRequestDTO;
import com.devconnect.DevConnect.dto.project.ProjectResponseDTO;
import com.devconnect.DevConnect.dto.project.ProjectWriteRequestDTO;
import com.devconnect.DevConnect.exception.ResourceConflictException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.model.Developer;
import com.devconnect.DevConnect.model.Project;
import com.devconnect.DevConnect.model.ProjectMember;
import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.DeveloperRepository;
import com.devconnect.DevConnect.repository.ProjectRepository;
import com.devconnect.DevConnect.service.ProjectService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ProjectServiceImpl implements ProjectService {
    private final ProjectRepository projectRepository;
    private final DeveloperRepository developerRepository;
    private final SkillResolver skillResolver;

    ProjectServiceImpl(
            ProjectRepository projectRepository, DeveloperRepository developerRepository, SkillResolver skillResolver
    ) {
        this.projectRepository = projectRepository;
        this.developerRepository = developerRepository;
        this.skillResolver = skillResolver;
    }

    @Override
    public List<ProjectResponseDTO> getAllProjects() {
        return projectRepository.findAll(Sort.by("projectId")).stream().map(this::toResponse).toList();
    }

    @Override
    public ProjectResponseDTO getProjectById(Long id) {
        return projectRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Project", "id", id));
    }

    @Override
    public List<ProjectResponseDTO> getProjectsBySkill(String skill) {
        return projectRepository.findBySkillName(skill.strip()).stream().map(this::toResponse).toList();
    }

    @Override
    public List<ProjectResponseDTO> getProjectsByDeveloperId(Long id) {
        if (!developerRepository.existsById(id)) {
            throw new ResourceNotFoundException("Developer", "id", id);
        }
        return projectRepository.findByDeveloperId(id).stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public ProjectResponseDTO createProject(ProjectWriteRequestDTO request) {
        return writeProject(new Project(), request);
    }

    @Override
    @Transactional
    public ProjectResponseDTO replaceProject(Long id, ProjectWriteRequestDTO request) {
        return writeProject(findForUpdate(id), request);
    }

    @Override
    @Transactional
    public ProjectResponseDTO updateProject(Long id, PatchProjectRequestDTO request) {
        Project project = findForUpdate(id);
        if (request.projectTitle() != null) {
            project.setProjectTitle(request.projectTitle());
        }
        if (request.description() != null) {
            project.setDescription(request.description());
        }
        if (request.ownerId() != null) {
            project.setOwner(findDeveloper(request.ownerId()));
        }
        if (request.techStackIds() != null) {
            project.setTechStack(skillResolver.resolve(request.techStackIds()));
        }
        if (request.githubUrl() != null) {
            project.setGithubUrl(request.githubUrl());
        }
        if (request.members() != null) {
            replaceMembers(project, request.members());
        }
        return toResponse(projectRepository.saveAndFlush(project));
    }

    private Project findForUpdate(Long id) {
        return projectRepository.findLockedByProjectId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project", "id", id));
    }

    private Developer findDeveloper(Long id) {
        return developerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Developer", "id", id));
    }

    private ProjectResponseDTO writeProject(Project project, ProjectWriteRequestDTO request) {
        project.setProjectTitle(request.projectTitle());
        project.setDescription(request.description());
        project.setOwner(findDeveloper(request.ownerId()));
        project.setTechStack(skillResolver.resolve(request.techStackIds()));
        project.setGithubUrl(request.githubUrl());
        replaceMembers(project, request.members() == null ? List.of() : request.members());
        return toResponse(projectRepository.saveAndFlush(project));
    }

    private void replaceMembers(Project project, List<ProjectMemberRequestDTO> requested) {
        List<Long> developerIds = requested.stream().map(ProjectMemberRequestDTO::developerId).distinct().toList();
        if (developerIds.size() != requested.size()) {
            throw new ResourceConflictException("A developer can have only one membership in a project");
        }

        Map<Long, Developer> developers = developerRepository.findAllById(developerIds).stream()
                .collect(Collectors.toMap(Developer::getDeveloperId, Function.identity()));
        List<ProjectMember> members = project.getMembers();
        members.removeIf(member -> !developers.containsKey(member.getDeveloper().getDeveloperId()));
        Map<Long, ProjectMember> existingMembers = members.stream()
                .collect(Collectors.toMap(member -> member.getDeveloper().getDeveloperId(), Function.identity()));

        for (ProjectMemberRequestDTO request : requested) {
            Long id = request.developerId();
            Developer developer = developers.get(id);
            if (developer == null) {
                throw new ResourceNotFoundException("Developer", "id", id);
            }
            ProjectMember member = existingMembers.get(id);
            if (member == null) {
                members.add(new ProjectMember(developer, project, request.role()));
            } else {
                member.setRole(request.role());
            }
        }
    }

    private ProjectResponseDTO toResponse(Project project) {
        List<String> techStack = project.getTechStack().stream().map(Skill::getName).distinct().sorted().toList();
        List<ProjectResponseDTO.Member> members = project.getMembers().stream()
                .map(member -> new ProjectResponseDTO.Member(
                        member.getDeveloper().getDeveloperId(), member.getRole(), member.getJoinedAt()
                ))
                .sorted(Comparator.comparing(ProjectResponseDTO.Member::developerId))
                .toList();
        return new ProjectResponseDTO(
                project.getProjectId(), project.getProjectTitle(), project.getDescription(),
                project.getOwner().getDeveloperId(), techStack, project.getGithubUrl(), members, project.getCreatedAt()
        );
    }
}
