package com.promptcraft.common.dto;

public record FileNode(String path) {
    @Override
    public String toString() {
        return path;
    }
}
