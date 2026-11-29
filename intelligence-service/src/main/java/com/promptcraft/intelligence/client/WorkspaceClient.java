package com.promptcraft.intelligence.client;

import com.promptcraft.common.dto.FileTreeDto;
import com.promptcraft.common.dto.ProjectDto;
import com.promptcraft.common.error.ApiResponse;
import com.promptcraft.common.error.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
@RequiredArgsConstructor
public class WorkspaceClient {

    private final RestClient workspaceRestClient;

    /**
     * Doubles as the authorization check for chat: workspace knows who may see a project.
     */
    public ProjectDto getProject(Long projectId) {
        try {
            ApiResponse<ProjectDto> response = workspaceRestClient.get()
                    .uri("/workspace/internal/v1/projects/{id}", projectId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<ApiResponse<ProjectDto>>() {});
            return response != null ? response.getData() : null;
        } catch (HttpClientErrorException.Forbidden e) {
            throw new AccessDeniedException("You do not have access to this project");
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("Project", projectId.toString());
        }
    }

    public FileTreeDto getFileTree(Long projectId) {
        try {
            ApiResponse<FileTreeDto> response = workspaceRestClient.get()
                    .uri("/workspace/internal/v1/projects/{id}/tree", projectId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<ApiResponse<FileTreeDto>>() {});
            return response != null ? response.getData() : new FileTreeDto(java.util.List.of());
        } catch (HttpClientErrorException.Forbidden e) {
            throw new AccessDeniedException("You do not have access to this project");
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("Project", projectId.toString());
        }
    }
}
