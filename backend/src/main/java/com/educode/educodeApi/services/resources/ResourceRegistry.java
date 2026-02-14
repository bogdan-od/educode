package com.educode.educodeApi.services.resources;

import com.educode.educodeApi.services.DockerClient;
import com.educode.educodeApi.utils.FileManagementUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Статический реестр разделяемых ресурсов.
 * Использует статические Map для глобального доступа к системным ресурсам.
 */
public class ResourceRegistry {
    private static final Logger log = LoggerFactory.getLogger(ResourceRegistry.class);

    private static final ConcurrentHashMap<String, SharedDockerContainer> containers = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, SharedTmpDirectory> tmpDirectories = new ConcurrentHashMap<>();

    /**
     * Получает или создаёт разделяемый ресурс Docker контейнера
     */
    public static SharedDockerContainer getContainerResource(String containerName, DockerClient dockerClient) {
        return containers.compute(containerName, (name, existing) -> {
            if (existing != null && !existing.isDisposed()) {
                log.trace("Reusing existing container resource: {}", name);
                return (SharedDockerContainer) existing.acquire();
            } else {
                log.trace("Creating new container resource: {}", name);
                return new SharedDockerContainer(name, dockerClient);
            }
        });
    }

    /**
     * Получает или создаёт разделяемый ресурс временной директории
     */
    public static SharedTmpDirectory getTmpDirectoryResource(String tmpDirPath, FileManagementUtil fileManagementUtil) {
        return tmpDirectories.compute(tmpDirPath, (path, existing) -> {
            if (existing != null && !existing.isDisposed()) {
                log.trace("Reusing existing tmp dir resource: {}", path);
                return (SharedTmpDirectory) existing.acquire();
            } else {
                log.trace("Creating new tmp dir resource: {}", path);
                return new SharedTmpDirectory(path, fileManagementUtil);
            }
        });
    }

    // Методы для удаления из реестра (вызываются из onDisposed)
    static void removeContainer(String containerName) {
        containers.remove(containerName);
        log.trace("Container resource removed from registry: {}", containerName);
    }

    static void removeTmpDirectory(String tmpDirPath) {
        tmpDirectories.remove(tmpDirPath);
        log.trace("Tmp dir resource removed from registry: {}", tmpDirPath);
    }

    /**
     * Для мониторинга и отладки
     */
    public static void printResourceStats() {
        log.info("Active container resources: {}", containers.size());
        log.info("Active tmp dir resources: {}", tmpDirectories.size());

        containers.forEach((name, resource) ->
                log.debug("Container {}: refs={}, disposed={}", name, resource.getReferenceCount(), resource.isDisposed()));
        tmpDirectories.forEach((path, resource) ->
                log.debug("TmpDir {}: refs={}, disposed={}", path, resource.getReferenceCount(), resource.isDisposed()));
    }

    /**
     * Для тестов - очистка всех ресурсов
     */
    public static void clearAll() {
        containers.values().forEach(SharedResource::release);
        tmpDirectories.values().forEach(SharedResource::release);
        containers.clear();
        tmpDirectories.clear();
    }
}
