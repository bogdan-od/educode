package com.educode.educodeApi.services.resources;

import com.educode.educodeApi.services.DockerClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ресурс Docker контейнера
 */
public class SharedDockerContainer extends SharedResource {
    private final String containerName;
    private final DockerClient dockerClient;
    private static final Logger log = LoggerFactory.getLogger(SharedDockerContainer.class);

    SharedDockerContainer(String containerName, DockerClient dockerClient) {
        this.containerName = containerName;
        this.dockerClient = dockerClient;
        log.debug("Created shared docker container resource: {}", containerName);
    }

    public String getContainerName() {
        return containerName;
    }

    @Override
    protected void doDispose() {
        try {
            log.debug("Disposing docker container: {}", containerName);
            dockerClient.deleteContainer(containerName);
            log.debug("Docker container disposed successfully: {}", containerName);
        } catch (Exception e) {
            log.error("Failed to dispose docker container: {}", containerName, e);
        }
    }

    @Override
    protected void onDisposed() {
        ResourceRegistry.removeContainer(containerName);
    }
}
