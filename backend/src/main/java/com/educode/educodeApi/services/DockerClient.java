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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

import static java.nio.charset.StandardCharsets.UTF_8;

@Service
public class DockerClient {

    private static final Duration DOCKER_START_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration DOCKER_BUILD_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration DOCKER_REMOVE_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration EXEC_TIMEOUT_GRACE = Duration.ofSeconds(5);
    private static final String TIMEOUT_PROGRAM = "/usr/bin/timeout";
    private static final int TIMEOUT_EXIT_CODE = 137;
    private static final String TIMEOUT_DIAGNOSTIC = "timeout: sending signal KILL to command '/scripts/entrypoint.sh'";
    private static final int MAX_OUTPUT_BYTES = 1024 * 1024;
    private static final String RUNNER_LABEL = "type=code-runner";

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

        Path executionDirectory = fileManagementUtil.createBoundedTmpfsDirectory(
                Path.of(dockerProperties.getWorkspace()), dockerProperties.getWorkspaceMaxBytes(), "educode_code_run_");
        log.trace("Created execution directory: {}", executionDirectory);

        try {
            Path sourceCodeFile = fileManagementUtil.createFile(executionDirectory.resolve("source"));
            Path inputFile = executionDirectory.resolve("input");
            Path outputFile = executionDirectory.resolve("output");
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
                    "--cpus=1", "--pids-limit=50", "--shm-size=20m", "--rm",
                    "--security-opt", String.format("seccomp=%s", dockerProperties.getSeccompProfile()), "--cap-drop=ALL",
                    "--read-only", "--tmpfs", "/tmp:size=20m,nr_inodes=2048,noexec", "--tmpfs", "/run:size=20m,nr_inodes=2048,noexec",
                    "--tmpfs", "/var/tmp:size=20m,nr_inodes=2048,noexec",
                    "--tmpfs", "/app:size=100m,nr_inodes=2048,mode=0755,uid=65534,gid=65534,exec",
                    "--security-opt", "no-new-privileges", String.format("--memory-swap=%dm", memoryLimit),
                    "--hostname=sandbox", "--workdir=/app", "--device-read-bps=/dev/zero:1mb", "--device-write-bps=/dev/zero:1mb",
                    "--label", RUNNER_LABEL, "--volume", String.format("%s:/code/source:ro", sourceCodeFile.toAbsolutePath()),
                    "--volume", String.format("%s:/code/input:ro", inputFile.toAbsolutePath()), "--volume", String.format("%s:/code/output:rw", outputFile.toAbsolutePath()),
                    "--user", "nobody:nogroup",
                    "-d", "--network", "none", dockerImage, "sleep 300"
            );
            ProcessResult createResult = runDockerForContainer(createContainer, containerName, DOCKER_START_TIMEOUT);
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

    public void compileCode(ContainerInformation containerInformation) throws IOException, InterruptedException {
        log.debug("Compiling code in container: {}", containerInformation.containerName());

        ProcessResult buildResult = runInContainer(containerInformation.containerName(), DOCKER_BUILD_TIMEOUT,
                "build", "/code");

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

    public String compileAndSaveBinary(String lang, String langVersion, String code, String outputBinaryPrefix, Long maxBytesFileSize) throws IOException, InterruptedException {
        log.debug("Compiling and saving binary for language={}, version={}, outputPrefix={}",
                lang, langVersion, outputBinaryPrefix);

        int memoryLimit = containerProperties.getMemoryLimit();
        String dockerImage = programmingLanguageService.getDockerImage(lang, langVersion);
        String containerName = UUID.randomUUID().toString();
        String directoryName = UUID.randomUUID().toString();

        log.trace("Using container: {}, directory: {}, image: {}", containerName, directoryName, dockerImage);

        Path executionDirectory = fileManagementUtil.createBoundedTmpfsDirectory(
                Path.of(dockerProperties.getWorkspace()), dockerProperties.getWorkspaceMaxBytes(), "educode_code_run_");
        Path outputBinaryDirectory = Path.of(outputBinaryPrefix).resolve(directoryName);
        boolean outputCreated = false;
        try {
            Path sourceCodeFile = fileManagementUtil.createFile(executionDirectory.resolve("source"));
            fileManagementUtil.writeStringToFile(sourceCodeFile, code);
            Path stagingDirectory = fileManagementUtil.createDirectory(executionDirectory.resolve("build"));
            fileManagementUtil.setPosixFilePermissions(sourceCodeFile, PosixFilePermissions.fromString("r--r--r--"));
            fileManagementUtil.setPosixFilePermissions(stagingDirectory, PosixFilePermissions.fromString("rwxrwxrwx"));

            ProcessBuilder createContainer = new ProcessBuilder(
                    "docker", "run", "--name", containerName, String.format("--memory=%dm", memoryLimit),
                    "--cpus=1", "--pids-limit=50", "--shm-size=20m", "--rm",
                    "--security-opt", String.format("seccomp=%s", dockerProperties.getSeccompProfile()), "--cap-drop=ALL",
                    "--read-only", "--tmpfs", "/tmp:size=20m,nr_inodes=2048,noexec", "--tmpfs", "/run:size=20m,nr_inodes=2048,noexec",
                    "--tmpfs", "/var/tmp:size=20m,nr_inodes=2048,noexec",
                    "--volume", String.format("%s:/app:rw", stagingDirectory.toAbsolutePath()),
                    "--security-opt", "no-new-privileges", String.format("--memory-swap=%dm", memoryLimit),
                    "--hostname=sandbox", "--workdir=/app", "--device-read-bps=/dev/zero:1mb", "--device-write-bps=/dev/zero:1mb",
                    "--label", RUNNER_LABEL, "--volume", String.format("%s:/code/source:ro", sourceCodeFile.toAbsolutePath()),
                    "--user", "nobody:nogroup",
                    "-d", "--network", "none", dockerImage, "sleep 300"
            );
            ProcessResult createResult = runDockerForContainer(createContainer, containerName, DOCKER_START_TIMEOUT);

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

            fileManagementUtil.createDirectory(outputBinaryDirectory);
            outputCreated = true;
            fileManagementUtil.copyRegularFiles(stagingDirectory, outputBinaryDirectory, maxBytesFileSize);
            return directoryName;
        } catch (Exception e) {
            if (outputCreated) {
                try {
                    fileManagementUtil.deleteDirectoryFiles(outputBinaryDirectory);
                } catch (IOException cleanupEx) {
                    e.addSuppressed(cleanupEx);
                }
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
                "--cpus=1", "--pids-limit=50", "--shm-size=20m", "--rm",
                "--security-opt", String.format("seccomp=%s", dockerProperties.getSeccompProfile()), "--cap-drop=ALL",
                "--read-only", "--tmpfs", "/tmp:size=20m,nr_inodes=2048,noexec", "--tmpfs", "/run:size=20m,nr_inodes=2048,noexec",
                "--tmpfs", "/var/tmp:size=20m,nr_inodes=2048,noexec",
                "--volume", String.format("%s:/app:ro", codePath),
                "--security-opt", "no-new-privileges", String.format("--memory-swap=%dm", memoryLimit),
                "--hostname=sandbox", "--workdir=/app", "--device-read-bps=/dev/zero:1mb", "--device-write-bps=/dev/zero:1mb",
                "--label", RUNNER_LABEL, "--volume", String.format("%s:/code/result:rw", resultFile.toAbsolutePath()),
                // Since this process must communicate with the main process, inputFile (FIFO) is input for that process and output for this one, and same goes for outputFile - so this is not a bug
                "--volume", String.format("%s:/code/input:ro", outputFile.toAbsolutePath()), "--volume", String.format("%s:/code/output:rw", inputFile.toAbsolutePath()),
                "--volume", String.format("%s:/code/checker.log:rw", checkerLogFile.toAbsolutePath()),
                "--user", "nobody:nogroup",
                "-d", "--network", "none", dockerImage, "sleep 300"
        );
        ProcessResult createResult = runDockerForContainer(createContainer, containerName, DOCKER_START_TIMEOUT);

        if (!createResult.isSuccess()) {
            log.error("Failed to create checker container {}: exit code {}, error: {}",
                    containerName, createResult.exitCode(), createResult.getErrorMessage());
            throw new ContainerCreateException(createResult.getErrorMessage(), createResult.exitCode());
        }

        log.debug("Checker container prepared successfully: {}", containerName);
        return new ContainerInformation(containerName, userExecutionDirPath);
    }

    public String executeCode(ContainerInformation containerInformation, String inputData, float timeLimit, TaskType taskType, ContainerType containerType) throws Exception {
        if (!Float.isFinite(timeLimit) || timeLimit <= 0) {
            throw new IllegalArgumentException("Execution time limit must be positive and finite");
        }
        Duration timeout = Duration.ofMillis(Math.max(1, Math.round(timeLimit * 1000.0)));
        boolean usesOutputFile = taskType != TaskType.FULL_INTERACTIVE;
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

        ProcessResult execution = runInContainer(containerName, timeout,
                "run", "/code", containerType.getScriptRunType());
        if (!execution.isSuccess()) {
            String diagnostic = execution.getErrorMessage();
            if (diagnostic.isBlank() && usesOutputFile) {
                diagnostic = readOutput(outputFile);
            }
            throw new ContainerExecutionException(diagnostic, execution.exitCode());
        }
        return usesOutputFile ? readOutput(outputFile) : null;
    }

    private String readOutput(Path outputFile) throws IOException {
        try (var output = Files.newInputStream(outputFile)) {
            byte[] bytes = output.readNBytes(MAX_OUTPUT_BYTES + 1);
            if (bytes.length > MAX_OUTPUT_BYTES) {
                throw new ContainerExecutionException("Output exceeds " + MAX_OUTPUT_BYTES + " bytes", 1);
            }
            return new String(bytes, UTF_8);
        }
    }

    private ProcessResult runInContainer(String containerName, Duration timeout, String... arguments)
            throws IOException, InterruptedException {
        var command = new ArrayList<>(List.of("docker", "exec", "-e", "LC_ALL=C",
                containerName, TIMEOUT_PROGRAM, "--verbose", "--signal=KILL",
                BigDecimal.valueOf(timeout.toMillis(), 3).toPlainString() + "s",
                "/scripts/entrypoint.sh"));
        command.addAll(List.of(arguments));
        try {
            ProcessResult execution = runDocker(new ProcessBuilder(command), timeout.plus(EXEC_TIMEOUT_GRACE));
            if (execution.exitCode() == TIMEOUT_EXIT_CODE && execution.stderr().contains(TIMEOUT_DIAGNOSTIC)) {
                throw new ContainerTimeoutException(timeout.toMillis());
            }
            return execution;
        } catch (TimeoutException e) {
            var failure = new ContainerTimeoutException(timeout.toMillis());
            failure.addSuppressed(e);
            throw failure;
        }
    }

    private ProcessResult runDockerForContainer(ProcessBuilder command, String containerName, Duration timeout)
            throws IOException, InterruptedException {
        try {
            return runDocker(command, timeout);
        } catch (TimeoutException e) {
            var failure = new ContainerTimeoutException(timeout.toMillis());
            failure.addSuppressed(e);
            removeAfterFailure(containerName, failure);
            throw failure;
        } catch (InterruptedException e) {
            try {
                removeAfterFailure(containerName, e);
            } finally {
                Thread.currentThread().interrupt();
            }
            throw e;
        } catch (IOException e) {
            removeAfterFailure(containerName, e);
            throw e;
        }
    }

    private ProcessResult runDocker(ProcessBuilder command, Duration timeout)
            throws IOException, InterruptedException, TimeoutException {
        command.environment().put("DOCKER_HOST", dockerProperties.getHost());
        return processRunner.runProcess(command, timeout);
    }

    private void removeAfterFailure(String containerName, Exception failure) {
        try {
            deleteContainer(containerName);
        } catch (RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    public void deleteContainer(String containerName) {
        if (containerName == null) {
            return;
        }
        try {
            ProcessResult removal = runDocker(new ProcessBuilder("docker", "rm", "-f", containerName), DOCKER_REMOVE_TIMEOUT);
            if (!removal.isSuccess() && !removal.getErrorMessage().contains("No such container")) {
                throw new IllegalStateException("Docker could not remove container " + containerName + ": " + removal.getErrorMessage());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while removing container " + containerName, e);
        } catch (IOException | TimeoutException e) {
            throw new IllegalStateException("Could not remove container " + containerName, e);
        }
    }
}
