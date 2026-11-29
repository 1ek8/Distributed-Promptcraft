package com.promptcraft.workspace.dto.file;

import jakarta.validation.constraints.NotBlank;

public record SaveFileRequest(
        @NotBlank String path,
        @NotBlank String content
) {
}
