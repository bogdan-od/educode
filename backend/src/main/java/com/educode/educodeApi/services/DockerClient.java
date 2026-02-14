package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.code.ContainerInformation;
import com.educode.educodeApi.DTO.code.ProcessResult;
import com.educode.educodeApi.enums.ContainerType;
import com.educode.educodeApi.enums.TaskType;
import com.educode.educodeApi.exceptions.ContainerBuildingException;
import com.educode.educodeApi.exceptions.ContainerCreateException;
import com.educode.educodeApi.exceptions.ContainerExecutionException;
import com.educode.educodeApi.exceptions.ContainerTimeoutException;
import com.educode.educodeApi.properties.ContainerProperties;
import com.educode.educodeApi.properties.DockerProperties;
import com.educode.educodeApi.utils.FileManagementUtil;
import com.educode.educodeApi.utils.ProcessRunner;
import com.educode.educodeApi.utils.StringCollector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.UUID;

@Service
public class DockerClient {

    private final FileManagementUtil fileManagementUtil;
    private final ProcessRunner processRunner;
    private final DockerProperties dockerProperties;
    private final ContainerProperties containerProperties;
    private final ProgrammingLanguageService programmingLanguageService;

    private static final Logger log = LoggerFactory.getLogger(DockerClient.class);

    public DockerClient(FileManagementUtil fileManagementUtil, ProcessRunner processRunner, DockerProperties dockerProperties, ContainerProperties containerProperties, ProgrammingLanguageService programmingLanguageService) {
        this.fileManagementUtil = fileManagementUtil;
        this.processRunner = processRunner;
        this.dockerProperties = dockerProperties;
        this.containerProperties = containerProperties;
        this.programmingLanguageService = programmingLanguageService;
    }

    public ContainerInformation createContainer(String lang, String langVersion, String code, int memoryLimit, TaskType taskType) throws IOException, InterruptedException {
        log.debug("Creating container for language={}, version={}, taskType={}, memoryLimit={}mb",
                lang, langVersion, taskType, memoryLimit);

        String dockerImage = programmingLanguageService.getDockerImage(lang, langVersion);
        log.trace("Using docker image: {}", dockerImage);

        String containerName = UUID.randomUUID().toString();
        log.trace("Generated container name: {}", containerName);

        Path executionDirectory = fileManagementUtil.createTempDirectory("educode_code_run_");
        log.trace("Created execution directory: {}", executionDirectory);

        Path sourceCodeFile = fileManagementUtil.createFile(executionDirectory.resolve("source"));
        Path inputFile = executionDirectory.resolve("input");
        Path outputFile = executionDirectory.resolve("output");

        try {
            if (taskType == TaskType.NON_INTERACTIVE || taskType == TaskType.OUTPUT_CHECKING) {
                log.trace("Creating regular input/output files for task type: {}", taskType);
                fileManagementUtil.createFile(inputFile);
                fileManagementUtil.createFile(outputFile);
            } else if (taskType == TaskType.FULL_INTERACTIVE) {
                log.trace("Creating FIFO files for interactive task");
                fileManagementUtil.createFIFO(executionDirectory, "input");
                fileManagementUtil.createFIFO(executionDirectory, "output");
            }

            fileManagementUtil.writeStringToFile(sourceCodeFile, code);
            log.atTrace().addArgument(() -> code != null ? code.length() : 0)
                    .log("Written source code to file, length: {} chars");

            if (fileManagementUtil.supportsPosixFilePermissions(sourceCodeFile)) {
                fileManagementUtil.setPosixFilePermissions(sourceCodeFile, PosixFilePermissions.fromString("r--r--r--")); // 0444
                fileManagementUtil.setPosixFilePermissions(inputFile, PosixFilePermissions.fromString("rw-rw-rw-")); // 0666
                fileManagementUtil.setPosixFilePermissions(outputFile, PosixFilePermissions.fromString("rw-rw-rw-")); // 0666
            }

            ProcessBuilder createContainer = new ProcessBuilder(
                    "docker", "run", "--name", containerName, String.format("--memory=%dm", memoryLimit),
                    "--cpus=1", "--pids-limit=50", "--rm",
                    "--security-opt", String.format("seccomp=%s", dockerProperties.getSeccompProfile()), "--cap-drop=ALL",
                    "--read-only", "--tmpfs", "/tmp:size=20m,nr_inodes=2048,noexec", "--tmpfs", "/run:size=20m,nr_inodes=2048,noexec",
                    "--tmpfs", "/var/tmp:size=20m,nr_inodes=2048,noexec",
                    "--tmpfs", "/app:size=100m,nr_inodes=2048,mode=0755,uid=65534,gid=65534,exec",
                    "--security-opt", "no-new-privileges", String.format("--memory-swap=%dm", memoryLimit),
                    "--hostname=sandbox", "--workdir=/app", "--device-read-bps=/dev/zero:1mb", "--device-write-bps=/dev/zero:1mb",
                    "--label=\"type=code-runner\"", "--volume", String.format("%s:/code/source:ro", sourceCodeFile.toAbsolutePath()),
                    "--volume", String.format("%s:/code/input:ro", inputFile.toAbsolutePath()), "--volume", String.format("%s:/code/output:rw", outputFile.toAbsolutePath()),
                    "--user", "nobody:nogroup",
                    "-d", "--network", "none", dockerImage, "sleep 300"
            );
            createContainer.environment().put("DOCKER_HOST", dockerProperties.getHost());
            log.trace("Starting docker run process for container: {}", containerName);

            Process createProcess = createContainer.start();

            ProcessResult createResult = processRunner.runProcess(createProcess, new StringCollector(), new StringCollector(), null);
            if (!createResult.isSuccess()) {
                log.error("Failed to create container {}: exit code {}, error: {}",
                        containerName, createResult.exitCode(), createResult.getErrorMessage());
                throw new ContainerCreateException(createResult.getErrorMessage(), createResult.exitCode());
            }

            log.debug("Container created successfully: {}", containerName);
            return new ContainerInformation(containerName, executionDirectory.toAbsolutePath().toString());
        } catch (Exception e) {
            try {
                fileManagementUtil.deleteDirectoryFiles(executionDirectory);
            } catch (Exception cleanupEx) {
                log.warn("Failed to cleanup execution directory after container creation failure", cleanupEx);
            }
            throw e;
        }
    }

    public void compileCode(ContainerInformation containerInformation) throws IOException {
        log.debug("Compiling code in container: {}", containerInformation.containerName());

        ProcessBuilder buildContainer = new ProcessBuilder(
                "docker", "exec", "-i", containerInformation.containerName(), "/scripts/entrypoint.sh", "build", "/code"
        );
        buildContainer.environment().put("DOCKER_HOST", dockerProperties.getHost());

        Process buildProcess = buildContainer.start();
        ProcessResult buildResult = processRunner.runProcess(buildProcess, new StringCollector(), new StringCollector(), null);

        Path executionDirectory = Paths.get(containerInformation.tmpDirPath());

        if (!buildResult.isSuccess()) {
            String errorMessage = buildResult.getErrorMessage();
            log.error("Code compilation failed in container {}: exit code {}, error: {}",
                    containerInformation.containerName(), buildResult.exitCode(), errorMessage);

            throw new ContainerBuildingException(errorMessage, buildResult.exitCode());
        }

        log.debug("Code compiled successfully in container: {}", containerInformation.containerName());

        Path sourceCodeFile = executionDirectory.resolve("source");
        try {
            fileManagementUtil.truncateFile(sourceCodeFile);
            log.trace("Source file truncated after compilation");
        } catch (Exception e) {
            log.warn("Failed to truncate source file: {}", sourceCodeFile, e);
        }
    }

    public String compileAndSaveBinary(String lang, String langVersion, String code, String outputBinaryPrefix, Long maxBytesFileSize) throws IOException {
        log.debug("Compiling and saving binary for language={}, version={}, outputPrefix={}",
                lang, langVersion, outputBinaryPrefix);

        int memoryLimit = containerProperties.getMemoryLimit();
        String dockerImage = programmingLanguageService.getDockerImage(lang, langVersion);
        String containerName = UUID.randomUUID().toString();
        String directoryName = UUID.randomUUID().toString();

        log.trace("Using container: {}, directory: {}, image: {}", containerName, directoryName, dockerImage);

        Path executionDirectory = fileManagementUtil.createTempDirectory("educode_code_run_");
        Path sourceCodeFile = fileManagementUtil.createFile(executionDirectory.resolve("source"));
        fileManagementUtil.writeStringToFile(sourceCodeFile, code);

        Path outputBinaryDirectory = fileManagementUtil.createDirectory(Paths.get(outputBinaryPrefix).resolve(directoryName));
        log.trace("Created binary output directory: {}", outputBinaryDirectory);

        try {
            if (fileManagementUtil.supportsPosixFilePermissions(sourceCodeFile)) {
                fileManagementUtil.setPosixFilePermissions(sourceCodeFile, PosixFilePermissions.fromString("r--r--r--")); // 0444
                fileManagementUtil.setPosixFilePermissions(outputBinaryDirectory, PosixFilePermissions.fromString("rwxrwxrwx")); // 0777
            }

            ProcessBuilder createContainer = new ProcessBuilder(
                    "docker", "run", "--name", containerName, String.format("--memory=%dm", memoryLimit),
                    "--cpus=1", "--pids-limit=50", "--rm",
                    "--security-opt", String.format("seccomp=%s", dockerProperties.getSeccompProfile()), "--cap-drop=ALL",
                    "--read-only", "--tmpfs", "/tmp:size=20m,nr_inodes=2048,noexec", "--tmpfs", "/run:size=20m,nr_inodes=2048,noexec",
                    "--tmpfs", "/var/tmp:size=20m,nr_inodes=2048,noexec",
                    "--volume", String.format("%s:/app:rw", outputBinaryDirectory.toAbsolutePath()),
                    "--security-opt", "no-new-privileges", String.format("--memory-swap=%dm", memoryLimit),
                    "--hostname=sandbox", "--workdir=/app", "--device-read-bps=/dev/zero:1mb", "--device-write-bps=/dev/zero:1mb",
                    "--label=\"type=code-runner\"", "--volume", String.format("%s:/code/source:ro", sourceCodeFile.toAbsolutePath()),
                    "--user", "nobody:nogroup",
                    "-d", "--network", "none", dockerImage, "sleep 300"
            );
            createContainer.environment().put("DOCKER_HOST", dockerProperties.getHost());

            Process createProcess = createContainer.start();
            ProcessResult createResult = processRunner.runProcess(createProcess, new StringCollector(), new StringCollector(), null);

            if (!createResult.isSuccess()) {
                log.error("Failed to create binary compilation container {}: exit code {}, error: {}",
                        containerName, createResult.exitCode(), createResult.getErrorMessage());

                throw new ContainerCreateException(createResult.getErrorMessage(), createResult.exitCode());
            }

            log.debug("Binary compilation container created: {}", containerName);

            try {
                compileCode(new ContainerInformation(containerName, executionDirectory.toAbsolutePath().toString()));
                log.debug("Binary compiled successfully");
            } finally {
                deleteContainer(containerName);
            }

            return directoryName;
        } catch (Exception e) {
            try {
                fileManagementUtil.deleteDirectoryFiles(outputBinaryDirectory);
            } catch (Exception cleanupEx) {
                log.warn("Failed to cleanup output directory after failure", cleanupEx);
            }
            throw e;
        } finally {
            try {
                fileManagementUtil.deleteDirectoryFiles(executionDirectory);
            } catch (Exception cleanupEx) {
                log.warn("Failed to cleanup execution directory", cleanupEx);
            }
        }
    }

    public ContainerInformation prepareChecker(String lang, String langVersion, int memoryLimit, String codePath, String userExecutionDirPath) throws IOException, InterruptedException {
        log.debug("Preparing checker container: language={}, version={}, memoryLimit={}mb, codePath={}",
                lang, langVersion, memoryLimit, codePath);

        String dockerImage = programmingLanguageService.getDockerImage(lang, langVersion);
        String containerName = UUID.randomUUID().toString();

        log.trace("Checker container name: {}, image: {}", containerName, dockerImage);

        Path executionDirectory = Paths.get(userExecutionDirPath);
        Path inputFile = executionDirectory.resolve("input");
        Path outputFile = executionDirectory.resolve("output");
        fileManagementUtil.createFIFO(executionDirectory, "checker_log");
        Path checkerLogFile = executionDirectory.resolve("checker_log");
        Path resultFile = fileManagementUtil.createDirectory(executionDirectory.resolve("result"));

        if (fileManagementUtil.supportsPosixFilePermissions(resultFile)) {
            fileManagementUtil.setPosixFilePermissions(resultFile, PosixFilePermissions.fromString("rwxrwxrwx")); // 0777
            fileManagementUtil.setPosixFilePermissions(checkerLogFile, PosixFilePermissions.fromString("rwxrwxrwx"));
        }

        ProcessBuilder createContainer = new ProcessBuilder(
                "docker", "run", "--name", containerName, String.format("--memory=%dm", memoryLimit),
                "--cpus=1", "--pids-limit=50", "--rm",
                "--security-opt", String.format("seccomp=%s", dockerProperties.getSeccompProfile()), "--cap-drop=ALL",
                "--read-only", "--tmpfs", "/tmp:size=20m,nr_inodes=2048,noexec", "--tmpfs", "/run:size=20m,nr_inodes=2048,noexec",
                "--tmpfs", "/var/tmp:size=20m,nr_inodes=2048,noexec",
                "--volume", String.format("%s:/app:ro", codePath),
                "--security-opt", "no-new-privileges", String.format("--memory-swap=%dm", memoryLimit),
                "--hostname=sandbox", "--workdir=/app", "--device-read-bps=/dev/zero:1mb", "--device-write-bps=/dev/zero:1mb",
                "--label=\"type=code-runner\"", "--volume", String.format("%s:/code/result:rw", resultFile.toAbsolutePath()),
                // Since this process must communicate with the main process, inputFile (FIFO) is input for that process and output for this one, and same goes for outputFile - so this is not a bug
                "--volume", String.format("%s:/code/input:ro", outputFile.toAbsolutePath()), "--volume", String.format("%s:/code/output:rw", inputFile.toAbsolutePath()),
                "--volume", String.format("%s:/code/checker.log:rw", checkerLogFile.toAbsolutePath()),
                "--user", "nobody:nogroup",
                "-d", "--network", "none", dockerImage, "sleep 300"
        );
        createContainer.environment().put("DOCKER_HOST", dockerProperties.getHost());

        log.trace("Starting checker container creation");
        Process createProcess = createContainer.start();
        ProcessResult createResult = processRunner.runProcess(createProcess, new StringCollector(), new StringCollector(), null);

        if (!createResult.isSuccess()) {
            log.error("Failed to create checker container {}: exit code {}, error: {}",
                    containerName, createResult.exitCode(), createResult.getErrorMessage());
            throw new ContainerCreateException(createResult.getErrorMessage(), createResult.exitCode());
        }

        log.debug("Checker container prepared successfully: {}", containerName);
        return new ContainerInformation(containerName, userExecutionDirPath);
    }

    public String executeCode(ContainerInformation containerInformation, String inputData, float timeLimit, TaskType taskType, ContainerType containerType) throws Exception {
        final double finalTimeLimit = timeLimit * 1000.0f;
        final String containerName = containerInformation.containerName();
        log.debug("Executing code in container: {}, type: {}, timeLimit: {}s", containerName, containerType, timeLimit);

        Path executionDirectory = Paths.get(containerInformation.tmpDirPath());

        Path inputFile = executionDirectory.resolve("input");
        Path outputFile = executionDirectory.resolve("output");

        if (inputData != null && taskType != TaskType.FULL_INTERACTIVE) {
            log.atTrace().addArgument(inputData::length)
                    .log("Writing input data to file, length: {} chars");
            fileManagementUtil.writeStringToFile(inputFile, inputData);
        }

        // Запуск коду в контейнері за допомогою entrypoint.sh з опцією run
        ProcessBuilder startContainer = new ProcessBuilder(
                "docker", "exec", "-i", containerName, "/scripts/entrypoint.sh", "run", "/code", containerType.getScriptRunType()
        );
        startContainer.environment().put("DOCKER_HOST", dockerProperties.getHost());

        log.trace("Starting code execution process for container: {}", containerName);
        Process containerProcess = startContainer.start();
        long startTime = System.currentTimeMillis();
        Exception[] endException = new Exception[1];

        // Потік для відстеження часу виконання
        Thread timeThread = new Thread(() -> {
            try {
                while (System.currentTimeMillis() - startTime < finalTimeLimit) {
                    if (!containerProcess.isAlive()) {
                        log.trace("Container process completed within time limit");
                        return; // Завершуємо потік, якщо контейнер завершився
                    }

                    Thread.sleep((long) (finalTimeLimit / 100));
                }

                // Якщо час вийшов, зупиняємо контейнер
                if (System.currentTimeMillis() - startTime >= finalTimeLimit) {
                    log.debug("Container {} execution timed out after {}ms", containerName, finalTimeLimit);
                    containerProcess.destroy();
                    throw new ContainerTimeoutException(Math.round(finalTimeLimit));
                }
            } catch (InterruptedException | ContainerTimeoutException e) {
                endException[0] = e;
                Thread.currentThread().interrupt();
            }
        });

        // Потік для читання виводу контейнера
        Thread readThread = new Thread(() -> {
            ProcessResult executeResult = processRunner.runProcess(containerProcess, new StringCollector(), new StringCollector(), null);
            if (!executeResult.isSuccess()) {
                log.error("Container {} execution failed: exit code {}, error: {}",
                        containerName, executeResult.exitCode(), executeResult.getErrorMessage());

                try {
                    endException[0] = new ContainerExecutionException(!executeResult.getErrorMessage().isEmpty() ? executeResult.getErrorMessage() : (taskType != TaskType.FULL_INTERACTIVE ? fileManagementUtil.readStringFromFile(outputFile.toAbsolutePath()) : null), executeResult.exitCode());
                } catch (IOException e) {
                    log.error("Failed to read output file after execution failure: {}", e.getMessage());
                    endException[0] = new ContainerExecutionException("", executeResult.exitCode());
                }
            } else {
                log.trace("Container {} execution completed successfully", containerName);
            }
        });

        timeThread.start();
        readThread.start();

        // Видалення контейнер після виконання
        // Очікуємо завершення потоків
        try {
            timeThread.join();
        } catch (InterruptedException exception) { // Коли ми у timeThread викликаємо interrupt, то тут спрацює цей виняток
            log.trace("Time thread interrupted for container: {}", containerName);
            readThread.interrupt();
        }

        if (endException[0] != null)
            throw endException[0];

        String result = (taskType != TaskType.FULL_INTERACTIVE ? fileManagementUtil.readStringFromFile(outputFile.toAbsolutePath()) : null);
        if (result != null) {
            log.atDebug().addArgument(containerName).addArgument(result::length)
                    .log("Container {} execution completed, output length: {} chars");
        } else {
            log.debug("Container {} execution completed (interactive mode)", containerName);
        }

        return result;
    }

    public void deleteContainer(String containerName) {
        if (containerName == null)
            return;

        // Опція -f використовується для безумовного видалення контейнера, навіть якщо він не завершився
        ProcessBuilder removeContainer = new ProcessBuilder(
                "docker", "rm", "-f", containerName
        );
        removeContainer.environment().put("DOCKER_HOST", dockerProperties.getHost());

        try {
            Process process = removeContainer.start();
            int exitCode = process.waitFor();
            if (exitCode == 0) {
                log.trace("Container {} deleted successfully", containerName);
            } else {
                log.warn("Container {} deletion completed with non-zero exit code: {}", containerName, exitCode);
            }
        } catch (Exception e) {
            log.debug("Error deleting container {}", containerName, e);
            throw new RuntimeException(e);
        }
    }
}
