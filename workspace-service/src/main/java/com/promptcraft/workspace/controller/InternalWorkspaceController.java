package com.promptcraft.workspace.controller;

import com.promptcraft.workspace.dto.file.FileContentResponse;
import com.promptcraft.workspace.dto.file.FileTreeResponse;
import com.promptcraft.workspace.dto.file.SaveFileRequest;
import com.promptcraft.workspace.dto.project.ProjectSummaryResponse;
import com.promptcraft.workspace.service.ProjectFileService;
import com.promptcraft.workspace.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Endpoints for other services (currently intelligence-service). They are called with the
 * user's JWT forwarded, so the usual project permission checks still apply.
 */
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalWorkspaceController {

    private final ProjectService projectService;
    private final ProjectFileService projectFileService;

    @GetMapping("/projects/{id}")
    @PreAuthorize("@security.canViewProject(#id)")
    public ProjectSummaryResponse getProject(@PathVariable Long id) {
        return projectService.getProjectById(id);
    }

    @GetMapping("/projects/{id}/tree")
    @PreAuthorize("@security.canViewProject(#id)")
    public FileTreeResponse getProjectTree(@PathVariable Long id) {
        return projectFileService.getFileTree(id);
    }

    @GetMapping("/projects/{id}/files/content")
    @PreAuthorize("@security.canViewProject(#id)")
    public FileContentResponse getFileContent(@PathVariable Long id, @RequestParam String path) {
        return projectFileService.getFileContent(id, path);
    }

    @PutMapping("/projects/{id}/files")
    @PreAuthorize("@security.canEditProject(#id)")
    public ResponseEntity<Void> saveFile(@PathVariable Long id,
                                         @RequestBody @Valid SaveFileRequest request) {
        projectFileService.saveFile(id, request.path(), request.content());
        return ResponseEntity.noContent().build();
    }
}
