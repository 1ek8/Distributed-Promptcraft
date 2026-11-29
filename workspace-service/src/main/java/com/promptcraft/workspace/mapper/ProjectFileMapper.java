package com.promptcraft.workspace.mapper;

import com.promptcraft.workspace.dto.file.FileNode;
import com.promptcraft.workspace.entity.ProjectFile;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ProjectFileMapper {

    List<FileNode> toListOfFileNode(List<ProjectFile> projectFileList);
}
