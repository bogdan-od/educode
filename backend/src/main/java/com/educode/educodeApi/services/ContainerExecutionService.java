package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.checker.CheckerDTO;
import com.educode.educodeApi.DTO.code.InteractiveResult;
import com.educode.educodeApi.enums.ContainerType;
import com.educode.educodeApi.enums.TaskType;
import com.educode.educodeApi.properties.ContainerProperties;
import com.educode.educodeApi.utils.Ref;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Paths;

@Service
public class ContainerExecutionService {

    private final ContainerProperties containerProperties;
    private final DockerContainerFactory dockerContainerFactory;
    private final CheckerLogCollector checkerLogCollector;

    private static final Logger log = LoggerFactory.getLogger(ContainerExecutionService.class);

    public ContainerExecutionService(ContainerProperties containerProperties, DockerContainerFactory dockerContainerFactory, CheckerLogCollector checkerLogCollector) {
        this.containerProperties = containerProperties;
        this.dockerContainerFactory = dockerContainerFactory;
        this.checkerLogCollector = checkerLogCollector;
    }

    public String runCode(String lang, String langVersion, String code, String inputData, int memoryLimit, float timeLimit) throws Exception {
        log.debug("Request to run code, language={}, version={}, timeLimit={}s, memoryLimit={}mb", lang, langVersion, timeLimit, memoryLimit);
        log.atDebug().addArgument(() -> code != null ? code.length() : 0)
                .addArgument(() -> inputData != null ? inputData.length() : 0)
                .log("Code length: {} chars, input data length: {} chars");

        try (DockerContainer dockerContainer = dockerContainerFactory.create(lang, langVersion, code, memoryLimit, TaskType.NON_INTERACTIVE)) {
            dockerContainer.compile();
            return dockerContainer.execute(inputData, timeLimit, TaskType.NON_INTERACTIVE, ContainerType.USER);
        }
    }

    public DockerContainer prepareForRun(String lang, String langVersion, String code, int memoryLimit, TaskType taskType) throws Exception {
        log.debug("Request to compile code, language={}, version={}, memoryLimit={}mb", lang, langVersion, memoryLimit);
        log.atDebug().addArgument(() -> code != null ? code.length() : 0)
                .log("Code length: {} chars");

        try (DockerContainer container = dockerContainerFactory.create(lang, langVersion, code, memoryLimit, taskType)) {
            container.compile();
            return container.share();
        }
    }

    public DockerContainer prepareForRun(String lang, String langVersion, String code, int memoryLimit) throws Exception {
        return prepareForRun(lang, langVersion, code, memoryLimit, TaskType.NON_INTERACTIVE);
    }

    public String runCode(DockerContainer dockerContainer, String inputData, float timeLimit) throws Exception {
        log.debug("Request to execute code, containerName={}, tmpDir={}, timeLimit={}s", dockerContainer.getContainerName(), dockerContainer.getTmpDirPath(), timeLimit);
        log.atDebug().addArgument(() -> inputData != null ? inputData.length() : 0)
                .log("Input data length: {} chars");

        return dockerContainer.execute(inputData, timeLimit, TaskType.NON_INTERACTIVE, ContainerType.USER);
    }

    public InteractiveResult runCodeInteractive(String lang, String langVersion, String code, int memoryLimit, float timeLimit, CheckerDTO checkerDTO) throws Exception {
        log.debug("Starting interactive code execution: language={}, version={}, checker={}:{}",
                lang, langVersion, checkerDTO.lang(), checkerDTO.langVersion());
        log.trace("Checker path: {}, memory limit: {}mb, time limit: {}s", checkerDTO.path(), memoryLimit, timeLimit);

        try (DockerContainer userContainer = dockerContainerFactory.create(lang, langVersion, code, memoryLimit, TaskType.FULL_INTERACTIVE);
            DockerContainer checkerContainer = userContainer.prepareChecker(checkerDTO, containerProperties.getCheckerMemoryLimit())) {

            userContainer.compile();
            log.trace("User code compiled successfully");

            Ref<Exception> ex = new Ref<>();
            final float checkerTimeLimit = containerProperties.getCheckerTimeLimit(timeLimit);

            Thread checkerThread = new Thread(() -> {
                try {
                    log.trace("Starting checker thread execution with time limit: {}s", checkerTimeLimit);
                    checkerContainer.execute(null, checkerTimeLimit, TaskType.FULL_INTERACTIVE, ContainerType.CHECKER);
                    log.trace("Checker thread completed successfully");
                } catch (Exception e) {
                    log.debug("Checker thread failed");
                    if (ex.get() == null)
                        ex.set(e);
                }
            });

            Thread userRunThread = new Thread(() -> {
                try {
                    log.trace("Starting user thread execution with time limit: {}s", timeLimit);
                    userContainer.execute(null, timeLimit, TaskType.FULL_INTERACTIVE, ContainerType.USER);
                    log.trace("User thread completed successfully");
                } catch (Exception e) {
                    log.debug("User thread failed");
                    if (ex.get() == null)
                        ex.set(e);
                }
            });

            log.debug("Starting checker and user threads");
            try (var logs = checkerLogCollector.startLogCollection(checkerDTO.logPath(),
                    Paths.get(userContainer.getTmpDirPath()).resolve("checker_log"), Paths.get(checkerDTO.logPath()))) {
                checkerThread.start();
                userRunThread.start();
                checkerThread.join();
                userRunThread.join();
            }
            log.debug("Both threads completed");

            if (ex.get() == null) {
                return userContainer.parseInteractiveResult();
            } else {
                throw ex.get();
            }
        }
    }


    public InteractiveResult runCodeCheckingOutput(String lang, String langVersion, String code, String inputData, int memoryLimit, float timeLimit, CheckerDTO checkerDTO) throws Exception {
        log.debug("Starting output checking execution: language={}, version={}, checker={}:{}",
                lang, langVersion, checkerDTO.lang(), checkerDTO.langVersion());

        try (DockerContainer userContainer = dockerContainerFactory.create(lang, langVersion, code, memoryLimit, TaskType.OUTPUT_CHECKING);
             DockerContainer checkerContainer = userContainer.prepareChecker(checkerDTO, containerProperties.getCheckerMemoryLimit())) {
            userContainer.compile();
            log.trace("User code compiled successfully");

            return runCodeCheckingOutput(userContainer, checkerContainer, inputData, timeLimit, checkerDTO);
        }
    }

    public InteractiveResult runCodeCheckingOutput(DockerContainer userContainer, DockerContainer checkerContainer, String inputData, float timeLimit, CheckerDTO checkerDTO) throws Exception {
        log.atDebug().addArgument(() -> inputData != null ? inputData.length() : 0)
                .log("Input data length: {} chars");

        final float checkerTimeLimit = containerProperties.getCheckerTimeLimit(timeLimit);

        log.trace("Executing user code with time limit: {}s", timeLimit);
        userContainer.execute(inputData, timeLimit, TaskType.OUTPUT_CHECKING, ContainerType.USER);
        log.debug("User code executed successfully");

        log.trace("Executing checker code with time limit: {}s", checkerTimeLimit);
        try (var logs = checkerLogCollector.startLogCollection(checkerDTO.logPath(),
                Paths.get(userContainer.getTmpDirPath()).resolve("checker_log"), Paths.get(checkerDTO.logPath()))) {
            checkerContainer.execute(null, checkerTimeLimit, TaskType.OUTPUT_CHECKING, ContainerType.CHECKER);
        }
        log.debug("Checker code executed successfully");

        InteractiveResult result = userContainer.parseInteractiveResult();
        userContainer.cleanup();
        return result;
    }
}
