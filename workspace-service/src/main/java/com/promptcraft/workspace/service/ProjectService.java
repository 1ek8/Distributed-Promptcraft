package com.promptcraft.workspace.service;

import com.promptcraft.workspace.dto.project.ProjectRequest;
import com.promptcraft.workspace.dto.project.ProjectResponse;
import com.promptcraft.workspace.dto.project.ProjectSummaryResponse;

import java.util.List;

public interface ProjectService {
    List<ProjectSummaryResponse> getUserProjects();

    ProjectSummaryResponse getProjectById(Long projectId);

    ProjectResponse createProject(ProjectRequest request);

    ProjectResponse updateProject(Long id, ProjectRequest request);

    void softDelete(Long id);
}
