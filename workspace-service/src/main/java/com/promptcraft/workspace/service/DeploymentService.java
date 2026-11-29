package com.promptcraft.workspace.service;

import com.promptcraft.workspace.dto.deploy.DeployResponse;

public interface DeploymentService {
    DeployResponse deploy(Long projectId);
}
