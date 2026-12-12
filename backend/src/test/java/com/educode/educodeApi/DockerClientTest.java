package com.educode.educodeApi;

import com.educode.educodeApi.DTO.code.ContainerInformation;
import com.educode.educodeApi.DTO.code.ProcessResult;
import com.educode.educodeApi.enums.ContainerType;
import com.educode.educodeApi.enums.TaskType;
import com.educode.educodeApi.exceptions.ContainerExecutionException;
import com.educode.educodeApi.exceptions.ContainerTimeoutException;
import com.educode.educodeApi.properties.ContainerProperties;
import com.educode.educodeApi.properties.DockerProperties;
import com.educode.educodeApi.services.DockerClient;
import com.educode.educodeApi.services.DockerContainer;
import com.educode.educodeApi.services.ProgrammingLanguageService;
import com.educode.educodeApi.utils.FileManagementUtil;
import com.educode.educodeApi.utils.ProcessRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeoutException;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class DockerClientTest {
    @TempDir
    Path executionDir;
    private final ProcessRunner processRunner = mock(ProcessRunner.class);

    @Test
    void testTimeout_Success_KeepsContainerForOtherLease() throws Exception {
        var bothRunning = new CountDownLatch(2);
        var otherMayFinish = new CountDownLatch(1);
        when(processRunner.runProcess(any(), any())).thenAnswer(invocation -> {
            ProcessBuilder builder = invocation.getArgument(0);
            if (builder.command().get(1).equals("rm")) {
                return new ProcessResult(0, "", "");
            }
            bothRunning.countDown();
            assertTrue(bothRunning.await(5, SECONDS));
            if (invocation.getArgument(1).equals(Duration.ofSeconds(7))) {
                return new ProcessResult(137, "", "timeout: sending signal KILL to command '/scripts/entrypoint.sh'");
            }
            assertTrue(otherMayFinish.await(5, SECONDS));
            return new ProcessResult(0, "", "");
        });

        try (var executor = Executors.newVirtualThreadPerTaskExecutor();
             var slow = new DockerContainer(client(), new FileManagementUtil(), container());
             var other = slow.share()) {
            var timedOut = executor.submit(() -> assertThrows(ContainerTimeoutException.class,
                    () -> slow.execute(null, 2, TaskType.FULL_INTERACTIVE, ContainerType.USER)));
            var completed = executor.submit(() -> other.execute(null, 3, TaskType.FULL_INTERACTIVE, ContainerType.USER));
            try {
                timedOut.get(5, SECONDS);
                slow.close();
                verify(processRunner, never()).runProcess(argThat(cmd -> cmd.command().get(1).equals("rm")), any());
            } finally {
                otherMayFinish.countDown();
            }
            assertNull(completed.get(5, SECONDS));
        }

        verify(processRunner).runProcess(argThat(cmd -> cmd.command().equals(List.of("docker", "rm", "-f", "test-runner"))),
                eq(Duration.ofSeconds(5)));
    }

    @Test
    void testDockerCliTimeout_Success_KeepsContainer() throws Exception {
        when(processRunner.runProcess(any(), any())).thenThrow(new TimeoutException());

        assertThrows(ContainerTimeoutException.class, () -> client().compileCode(container()));

        var command = ArgumentCaptor.forClass(ProcessBuilder.class);
        verify(processRunner).runProcess(command.capture(), eq(Duration.ofSeconds(35)));
        assertEquals(List.of("docker", "exec", "-e", "LC_ALL=C", "test-runner", "/usr/bin/timeout",
                "--verbose", "--signal=KILL", "30.000s", "/scripts/entrypoint.sh", "build", "/code"),
                command.getValue().command());
        verifyNoMoreInteractions(processRunner);
    }

    @Test
    void testOutput_Fail_OversizedOutput() throws Exception {
        Files.write(executionDir.resolve("output"), new byte[1024 * 1024 + 1]);
        when(processRunner.runProcess(any(), any())).thenReturn(new ProcessResult(0, "", ""));

        assertThrows(ContainerExecutionException.class, this::execute);
    }

    private String execute() throws Exception {
        return client().executeCode(container(), null, 2, TaskType.NON_INTERACTIVE, ContainerType.USER);
    }

    private ContainerInformation container() {
        return new ContainerInformation("test-runner", executionDir.toString());
    }

    private DockerClient client() {
        var dockerProperties = new DockerProperties();
        dockerProperties.setHost("unix:///var/run/docker.sock");
        return new DockerClient(new FileManagementUtil(), processRunner, dockerProperties,
                new ContainerProperties(), mock(ProgrammingLanguageService.class));
    }
}
