package com.promptcraft.workspace.service;

import com.promptcraft.workspace.dto.file.FileContentResponse;
import com.promptcraft.workspace.dto.file.FileTreeResponse;

public interface ProjectFileService {

    FileTreeResponse getFileTree(Long projectId);

    FileContentResponse getFileContent(Long projectId, String path);

    void saveFile(Long projectId, String filePath, String fileContent);
}
