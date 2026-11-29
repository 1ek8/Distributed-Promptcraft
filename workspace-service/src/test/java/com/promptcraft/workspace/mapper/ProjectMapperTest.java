package com.promptcraft.workspace.mapper;

import com.promptcraft.common.enums.ProjectRole;
import com.promptcraft.workspace.dto.project.ProjectSummaryResponse;
import com.promptcraft.workspace.entity.Project;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProjectMapperTest {

    private final ProjectMapper mapper = Mappers.getMapper(ProjectMapper.class);

    @Test
    void mapsProjectAndRoleToSummary() {

        Project project = Project.builder()
                .Id(7L)
                .name("demo project")
                .build();

        ProjectSummaryResponse response = mapper.toProjectSummaryResponse(project, ProjectRole.EDITOR);

        assertEquals(7L, response.id());
        assertEquals("demo project", response.name());
        assertEquals(ProjectRole.EDITOR, response.role());
    }
}
