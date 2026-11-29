package com.promptcraft.workspace.dto.file;

public record FileNode(String path) {
    @Override
    public String toString() {
        return path;
    }
}
