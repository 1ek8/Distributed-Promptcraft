package com.promptcraft.workspace.service.impl;

import com.promptcraft.common.error.exceptions.ResourceNotFoundException;
import com.promptcraft.workspace.dto.file.FileContentResponse;
import com.promptcraft.workspace.dto.file.FileTreeResponse;
import com.promptcraft.workspace.entity.Project;
import com.promptcraft.workspace.entity.ProjectFile;
import com.promptcraft.workspace.mapper.ProjectFileMapper;
import com.promptcraft.workspace.repository.ProjectFileRepository;
import com.promptcraft.workspace.repository.ProjectRepository;
import com.promptcraft.workspace.service.ProjectFileService;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProjectFileServiceImpl implements ProjectFileService {

    private final ProjectRepository projectRepository;
    private final ProjectFileRepository projectFileRepository;
    private final MinioClient minioClient;
    private final ProjectFileMapper projectFileMapper;

    @Value("${minio.project-bucket}")
    private String projectBucket;

    @Override
    public FileTreeResponse getFileTree(Long projectId) {
        return new FileTreeResponse(
                projectFileMapper.toListOfFileNode(projectFileRepository.findByProjectId(projectId))
        );
    }

    @Override
    public FileContentResponse getFileContent(Long projectId, String path) {

        String objectName = projectId + "/" + path;

        try {
            InputStream is = minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(projectBucket)
                            .object(objectName)
                            .build()
            );

            String content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            return new FileContentResponse(path, content);
        } catch (Exception e) {
            log.warn("Failed to read file: {}/{} (returning empty content): {}", projectId, path, e.getMessage());
            return new FileContentResponse(path, "");
        }
    }

    @Override
    public void saveFile(Long projectId, String filePath, String fileContent) {

        Project project = projectRepository.findById(projectId).orElseThrow(
                () -> new ResourceNotFoundException("Project", projectId.toString())
        );

        String cleanPath = filePath.startsWith("/") ? filePath.substring(1) : filePath;
        String objectKey = projectId + "/" + cleanPath;

        try {
            byte[] contentBytes = fileContent.getBytes(StandardCharsets.UTF_8);
            InputStream inputStream = new ByteArrayInputStream(contentBytes);
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(projectBucket)
                            .object(objectKey)
                            .stream(inputStream, contentBytes.length, -1)
                            .contentType(determineContentType(filePath))
                            .build());

            ProjectFile file = projectFileRepository.findByProjectIdAndPath(projectId, cleanPath)
                    .orElseGet(() -> ProjectFile.builder()
                            .project(project)
                            .path(cleanPath)
                            .minioObjectKey(objectKey)
                            .createdAt(Instant.now())
                            .build());

            file.setUpdatedAt(Instant.now());
            projectFileRepository.save(file);

            log.info("Saved file with objectKey : {}", objectKey);

        } catch (Exception e) {
            log.error("Failed to save file : {}/{}", projectId, cleanPath, e);
            throw new RuntimeException("File save failed", e);
        }
    }

    private String determineContentType(String path) {
        if (path.endsWith(".jsx") || path.endsWith(".ts") || path.endsWith(".tsx")) return "text/javascript";
        if (path.endsWith(".json")) return "application/json";
        if (path.endsWith(".css")) return "text/css";
        if (path.endsWith(".html")) return "text/html";

        String type = URLConnection.guessContentTypeFromName(path);
        return type != null ? type : "text/plain";
    }
}
