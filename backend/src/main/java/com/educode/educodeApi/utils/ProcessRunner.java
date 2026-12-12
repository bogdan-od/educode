package com.educode.educodeApi.utils;

import com.educode.educodeApi.DTO.code.ProcessResult;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class ProcessRunner {
    public ProcessResult runProcess(ProcessBuilder command, Duration timeout)
            throws IOException, InterruptedException, TimeoutException {
        Process process = command.start();
        long deadline = System.nanoTime() + timeout.toNanos();
        ExecutorService readers = Executors.newVirtualThreadPerTaskExecutor();
        try {
            process.getOutputStream().close();
            StringCollector stdout = new StringCollector();
            StringCollector stderr = new StringCollector();
            Future<?> stdoutRead = readers.submit(() -> {
                stdout.handle(process.getInputStream());
                return null;
            });
            Future<?> stderrRead = readers.submit(() -> {
                stderr.handle(process.getErrorStream());
                return null;
            });
            if (!process.waitFor(deadline - System.nanoTime(), TimeUnit.NANOSECONDS)) {
                throw new TimeoutException("Process did not exit before its deadline");
            }
            stdoutRead.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            stderrRead.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            return new ProcessResult(process.exitValue(), stdout.getResult(), stderr.getResult());
        } catch (ExecutionException e) {
            throw new IOException("Could not read process output", e.getCause());
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
            readers.shutdownNow();
        }
    }
}
