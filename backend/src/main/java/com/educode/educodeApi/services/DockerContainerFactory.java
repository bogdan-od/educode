package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.code.ContainerInformation;
import com.educode.educodeApi.enums.TaskType;
import com.educode.educodeApi.utils.FileManagementUtil;
import org.springframework.stereotype.Component;

@Component
public class DockerContainerFactory {

    private final DockerClient dockerClient;
    private final FileManagementUtil fileManagementUtil;

    public DockerContainerFactory(DockerClient dockerClient, FileManagementUtil fileManagementUtil) {
        this.dockerClient = dockerClient;
        this.fileManagementUtil = fileManagementUtil;
    }

    public DockerContainer create(String lang, String langVersion, String code, int memoryLimit, TaskType taskType) throws Exception {
        return new DockerContainer(dockerClient, fileManagementUtil, lang, langVersion, code, memoryLimit, taskType);
    }

    public DockerContainer create(ContainerInformation containerInfo) {
        return new DockerContainer(dockerClient, fileManagementUtil, containerInfo);
    }
}
