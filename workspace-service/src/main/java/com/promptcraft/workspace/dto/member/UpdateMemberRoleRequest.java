package com.promptcraft.workspace.dto.member;

import com.promptcraft.common.enums.ProjectRole;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRoleRequest(
        @NotNull ProjectRole role
) {
}
