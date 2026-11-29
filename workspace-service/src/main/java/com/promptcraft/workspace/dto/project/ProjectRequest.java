package com.promptcraft.workspace.dto.project;

import jakarta.validation.constraints.NotBlank;

public record ProjectRequest(
        @NotBlank(message = "Input cant be blank")
        String name
) {
}
