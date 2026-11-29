package com.promptcraft.workspace.mapper;

import com.promptcraft.common.enums.ProjectRole;
import com.promptcraft.workspace.dto.project.ProjectResponse;
import com.promptcraft.workspace.dto.project.ProjectSummaryResponse;
import com.promptcraft.workspace.entity.Project;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ProjectMapper {

    ProjectResponse toProjectResponse(Project project);

    ProjectSummaryResponse toProjectSummaryResponse(Project project, ProjectRole role);

    List<ProjectSummaryResponse> toListOfProjectSummaryResponse(List<Project> projects);

}
