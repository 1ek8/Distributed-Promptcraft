package com.promptcraft.common.dto;

import com.promptcraft.common.enums.ProjectRole;

public record ProjectDto(
        Long id,
        String name,
        ProjectRole role
) {
}
