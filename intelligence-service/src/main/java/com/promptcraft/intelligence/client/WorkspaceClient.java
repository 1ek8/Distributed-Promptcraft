package com.promptcraft.intelligence.client;

import com.promptcraft.common.dto.FileContentDto;
import com.promptcraft.common.dto.FileTreeDto;
import com.promptcraft.common.dto.ProjectDto;
import com.promptcraft.common.error.ApiResponse;
import com.promptcraft.common.error.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
@RequiredArgsConstructor
public class WorkspaceClient {

    private final RestClient workspaceRestClient;

    public record SaveFileRequest(String path, String content) {}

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
        return getFileTree(projectId, null);
    }

    public FileTreeDto getFileTree(Long projectId, String authorization) {
        try {
            RestClient.RequestHeadersSpec<?> spec = workspaceRestClient.get()
                    .uri("/workspace/internal/v1/projects/{id}/tree", projectId);
            if (authorization != null) {
                spec = spec.header(HttpHeaders.AUTHORIZATION, authorization);
            }
            ApiResponse<FileTreeDto> response = spec.retrieve()
                    .body(new ParameterizedTypeReference<ApiResponse<FileTreeDto>>() {});
            return response != null && response.getData() != null
                    ? response.getData() : new FileTreeDto(List.of());
        } catch (HttpClientErrorException.Forbidden e) {
            throw new AccessDeniedException("You do not have access to this project");
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("Project", projectId.toString());
        }
    }

    public String getFileContent(Long projectId, String path) {
        return getFileContent(projectId, path, null);
    }

    public String getFileContent(Long projectId, String path, String authorization) {
        try {
            RestClient.RequestHeadersSpec<?> spec = workspaceRestClient.get()
                    .uri(uri -> uri.path("/workspace/internal/v1/projects/{id}/files/content")
                            .queryParam("path", path)
                            .build(projectId));
            if (authorization != null) {
                spec = spec.header(HttpHeaders.AUTHORIZATION, authorization);
            }
            ApiResponse<FileContentDto> response = spec.retrieve()
                    .body(new ParameterizedTypeReference<ApiResponse<FileContentDto>>() {});
            return response != null && response.getData() != null ? response.getData().content() : "";
        } catch (HttpClientErrorException.Forbidden e) {
            throw new AccessDeniedException("You do not have access to this project");
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("Project", projectId.toString());
        }
    }

    public void saveFile(Long projectId, String path, String content) {
        saveFile(projectId, path, content, null);
    }

    public void saveFile(Long projectId, String path, String content, String authorization) {
        RestClient.RequestBodySpec spec = workspaceRestClient.put()
                .uri("/workspace/internal/v1/projects/{id}/files", projectId);
        if (authorization != null) {
            spec = spec.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        spec.body(new SaveFileRequest(path, content)).retrieve().toBodilessEntity();
    }
}
