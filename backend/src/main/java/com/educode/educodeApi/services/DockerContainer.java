package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.checker.CheckerDTO;
import com.educode.educodeApi.DTO.code.ContainerInformation;
import com.educode.educodeApi.DTO.code.InteractiveResult;
import com.educode.educodeApi.enums.ContainerType;
import com.educode.educodeApi.enums.TaskType;
import com.educode.educodeApi.services.resources.ResourceRegistry;
import com.educode.educodeApi.services.resources.SharedDockerContainer;
import com.educode.educodeApi.services.resources.SharedTmpDirectory;
import com.educode.educodeApi.utils.FileManagementUtil;
import com.educode.educodeApi.utils.InteractiveResultParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;

public class DockerContainer implements AutoCloseable {
    private final DockerClient dockerClient;
    private final FileManagementUtil fileManagementUtil;
    private final ContainerInformation containerInfo;
    private final SharedDockerContainer containerResource;
    private final SharedTmpDirectory tmpDirResource;
    private boolean closed = false;

    private static final Logger log = LoggerFactory.getLogger(DockerContainer.class);

    /**
     * Конструктор для создания нового контейнера
     */
    public DockerContainer(DockerClient dockerClient, FileManagementUtil fileManagementUtil,
                           String lang, String langVersion, String code,
                           int memoryLimit, TaskType taskType) throws Exception {
        this.dockerClient = dockerClient;
        this.fileManagementUtil = fileManagementUtil;
        this.containerInfo = dockerClient.createContainer(lang, langVersion, code, memoryLimit, taskType);

        // Получаем или создаём разделяемые ресурсы через статический реестр
        this.containerResource = ResourceRegistry.getContainerResource(containerInfo.containerName(), dockerClient);
        this.tmpDirResource = ResourceRegistry.getTmpDirectoryResource(containerInfo.tmpDirPath(), fileManagementUtil);

        log.debug("Container created: {}", containerInfo.containerName());
    }

    /**
     * Конструктор для обёртки над существующим контейнером
     */
    public DockerContainer(DockerClient dockerClient, FileManagementUtil fileManagementUtil,
                           ContainerInformation containerInfo) {
        this.dockerClient = dockerClient;
        this.fileManagementUtil = fileManagementUtil;
        this.containerInfo = containerInfo;

        // Получаем разделяемые ресурсы (они уже должны существовать)
        this.containerResource = ResourceRegistry.getContainerResource(containerInfo.containerName(), dockerClient);
        this.tmpDirResource = ResourceRegistry.getTmpDirectoryResource(containerInfo.tmpDirPath(), fileManagementUtil);

        log.debug("Container wrapper created for existing container: {}", containerInfo.containerName());
    }

    public void compile() throws Exception {
        ensureNotClosed();
        dockerClient.compileCode(containerInfo);
        log.debug("Code compiled successfully in container: {}", containerInfo.containerName());
    }

    public String execute(String inputData, float timeLimit, TaskType taskType, ContainerType containerType) throws Exception {
        ensureNotClosed();
        String output = dockerClient.executeCode(containerInfo, inputData, timeLimit, taskType, containerType);
        log.atDebug().addArgument(() -> output != null ? output.length() : 0)
                .log("Code executed successfully, output length: {} chars");
        return output;
    }

    public ContainerInformation getContainerInfo() {
        return containerInfo;
    }

    public String getContainerName() {
        return containerInfo != null ? containerInfo.containerName() : null;
    }

    public String getTmpDirPath() {
        return containerInfo != null ? containerInfo.tmpDirPath() : null;
    }

    /**
     * Для интерактивных задач - подготовка чекера
     */
    public DockerContainer prepareChecker(CheckerDTO checkerDTO, int checkerMemoryLimit) throws Exception {
        ensureNotClosed();
        ContainerInformation checkerInfo = dockerClient.prepareChecker(
                checkerDTO.lang(),
                checkerDTO.langVersion(),
                checkerMemoryLimit,
                checkerDTO.path(),
                containerInfo.tmpDirPath()  // Та же tmpDir
        );
        log.debug("Checker container prepared: {}", checkerInfo.containerName());

        // Создаём новый DockerContainer для чекера
        // Он автоматически получит +1 к tmpDirResource (та же папка) и создаст новый containerResource
        return new DockerContainer(dockerClient, fileManagementUtil, checkerInfo);
    }

    /**
     * Для получения результата интерактивных задач
     */
    public InteractiveResult parseInteractiveResult() throws Exception {
        ensureNotClosed();
        Path resultPath = tmpDirResource.getTmpDirPath().resolve("result");
        log.trace("Parsing interactive result from: {}", resultPath);
        InteractiveResult result = InteractiveResultParser.parse(resultPath);
        log.debug("Interactive result parsed successfully");
        return result;
    }

    @Override
    public void close() {
        if (!closed) {
            try {
                log.trace("Releasing resources for container: {}", containerInfo.containerName());

                // Освобождаем разделяемые ресурсы
                // Каждый ресурс удалится только когда его refCount достигнет 0
                if (containerResource != null) {
                    containerResource.release();
                }
                if (tmpDirResource != null) {
                    tmpDirResource.release();
                }

                closed = true;
                log.trace("Resources released for container: {}", containerInfo.containerName());
            } catch (Exception e) {
                log.error("Error releasing resources for container: {}", containerInfo.containerName(), e);
                // Не перебрасываем исключение из close()
            }
        }
    }

    private void ensureNotClosed() {
        if (closed) {
            throw new IllegalStateException("Container is already closed: " +
                    (containerInfo != null ? containerInfo.containerName() : "unknown"));
        }

        // Дополнительная проверка на disposed ресурсы
        if (containerResource != null && containerResource.isDisposed()) {
            throw new IllegalStateException("Container resource is disposed: " + containerInfo.containerName());
        }
        if (tmpDirResource != null && tmpDirResource.isDisposed()) {
            throw new IllegalStateException("TmpDir resource is disposed: " + containerInfo.tmpDirPath());
        }
    }

    public DockerContainer share() {
        return new DockerContainer(dockerClient, fileManagementUtil, containerInfo);
    }

    public void cleanup() {
        Path tmpDirPath = Paths.get(containerInfo.tmpDirPath());
        fileManagementUtil.truncateFile(tmpDirPath.resolve("input"));
        fileManagementUtil.truncateFile(tmpDirPath.resolve("output"));
        try {
            fileManagementUtil.deleteDirectoryFiles(tmpDirPath.resolve("result"), true);
        } catch (IOException ignored) {
        }
    }
}
