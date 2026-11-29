package com.promptcraft.workspace.service.impl;

import com.promptcraft.common.dto.PlanDto;
import com.promptcraft.common.enums.ProjectRole;
import com.promptcraft.common.error.exceptions.BadRequestException;
import com.promptcraft.common.error.exceptions.ResourceNotFoundException;
import com.promptcraft.common.security.AuthUtil;
import com.promptcraft.workspace.client.AccountClient;
import com.promptcraft.workspace.dto.project.ProjectRequest;
import com.promptcraft.workspace.dto.project.ProjectResponse;
import com.promptcraft.workspace.dto.project.ProjectSummaryResponse;
import com.promptcraft.workspace.entity.Project;
import com.promptcraft.workspace.entity.ProjectMember;
import com.promptcraft.workspace.entity.ProjectMemberId;
import com.promptcraft.workspace.mapper.ProjectMapper;
import com.promptcraft.workspace.repository.ProjectMemberRepository;
import com.promptcraft.workspace.repository.ProjectRepository;
import com.promptcraft.workspace.service.ProjectService;
import com.promptcraft.workspace.service.ProjectTemplateService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
@Transactional
public class ProjectServiceImpl implements ProjectService {

    ProjectRepository projectRepository;
    ProjectMapper projectMapper;
    ProjectMemberRepository projectMemberRepository;
    ProjectTemplateService projectTemplateService;
    AccountClient accountClient;

    private final AuthUtil authUtil;

    @Override
    public List<ProjectSummaryResponse> getUserProjects() {
        Long userId = authUtil.getCurrentUserId();
        return projectRepository.findAllAccessibleByUser(userId).stream()
                .map(p -> projectMapper.toProjectSummaryResponse(p.getProject(), p.getRole()))
                .toList();
    }

    @Override
    @PreAuthorize("@security.canViewProject(#projectId)")
    public ProjectSummaryResponse getProjectById(Long projectId) {
        Long userId = authUtil.getCurrentUserId();
        var projectWithRole = projectRepository.findAccessibleProjectByIdWithRole(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));
        return projectMapper.toProjectSummaryResponse(projectWithRole.getProject(), projectWithRole.getRole());
    }

    @Override
    public ProjectResponse createProject(ProjectRequest request) {

        Long ownerUserId = authUtil.getCurrentUserId();

        // The account service owns plans, so it decides how many projects a user may have.
        PlanDto plan = accountClient.getCurrentPlan();
        int ownedProjects = projectMemberRepository.countProjectOwnedByUser(ownerUserId);

        if (plan != null && plan.maxProjects() != null && ownedProjects >= plan.maxProjects()) {
            throw new BadRequestException("You have reached the " + plan.name()
                    + " plan limit of " + plan.maxProjects() + " projects. Upgrade to create more.");
        }

        Project project = Project.builder()
                .name(request.name())
                .build();
        project = projectRepository.save(project);

        ProjectMemberId memberId = new ProjectMemberId(project.getId(), ownerUserId);
        ProjectMember member = ProjectMember.builder()
                .id(memberId)
                .projectRole(ProjectRole.OWNER)
                .acceptedAt(Instant.now())
                .invitedAt(Instant.now())
                .project(project)
                .build();
        projectMemberRepository.save(member);

        // Give the new project a runnable starting point.
        projectTemplateService.initializeProjectFromTemplate(project.getId());

        return projectMapper.toProjectResponse(project);
    }

    @Override
    @PreAuthorize("@security.canEditProject(#id)")
    public ProjectResponse updateProject(Long id, ProjectRequest request) {
        Long userId = authUtil.getCurrentUserId();
        Project project = projectRepository.findAccessibleProjectById(id, userId).orElseThrow();

        project.setName(request.name());
        project = projectRepository.save(project);

        return projectMapper.toProjectResponse(project);
    }

    @Override
    @PreAuthorize("@security.canDeleteProject(#id)")
    public void softDelete(Long id) {
        Long userId = authUtil.getCurrentUserId();
        Project project = projectRepository.findAccessibleProjectById(id, userId).orElseThrow();

        project.setDeletedAt(Instant.now());
        projectRepository.save(project);
    }

    public Project getAccessibleProjectById(Long id) {
        Long userId = authUtil.getCurrentUserId();
        return projectRepository.findAccessibleProjectById(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", id.toString()));
    }
}
