package com.educode.educodeApi.utils;

import com.educode.educodeApi.DTO.code.ProcessResult;
import com.educode.educodeApi.interfaces.InputWriter;
import com.educode.educodeApi.interfaces.ResultingStreamHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

@Service
public class ProcessRunner {

    private static final Logger log = LoggerFactory.getLogger(ProcessRunner.class);

    public ProcessResult runProcess(Process process,
                                    ResultingStreamHandler stdoutHandler,
                                    ResultingStreamHandler stderrHandler,
                                    InputWriter stdinWriter) {
        log.atDebug().addArgument(() -> process.toHandle().info().command().orElse(""))
                .addArgument(() -> String.join(" ", process.toHandle().info().arguments().orElse(new String[0])))
                .log("Running command: {} {}");

        ExecutorService executor = Executors.newFixedThreadPool(3);
        List<Future<?>> futures = new ArrayList<>();

        try {
            // Запускаем задачи-ридеры/райтеры
            if (stdoutHandler != null) {
                futures.add(executor.submit(() -> {
                    stdoutHandler.handle(process.getInputStream());
                    return null;
                }));
            }
            if (stderrHandler != null) {
                futures.add(executor.submit(() -> {
                    stderrHandler.handle(process.getErrorStream());
                    return null;
                }));
            }
            if (stdinWriter != null) {
                futures.add(executor.submit(() -> {
                    stdinWriter.write(process.getOutputStream());
                    // обязательно закрыть поток вывода процесса, чтобы дочерний процесс знал EOF
                    try { process.getOutputStream().close(); } catch (IOException ignored) {}
                    return null;
                }));
            }

            // Ждём завершения процесса
            int exitCode = process.waitFor();

            // Ждём завершения всех ридеров/райтеров и поднимаем их исключения, если были
            for (Future<?> f : futures) {
                try {
                    // даём немного времени на "слив" оставшегося вывода, но не вечно
                    f.get(5, TimeUnit.SECONDS);
                } catch (TimeoutException te) {
                    // если кто-то завис — прерываем
                    f.cancel(true);
                    log.warn("Stream handler didn't finish in time, cancelled");
                }
            }

            // Получаем результаты уже ПОСЛЕ того, как handlers отработали
            String stdout = stdoutHandler != null ? stdoutHandler.getResult() : null;
            String stderr = stderrHandler != null ? stderrHandler.getResult() : null;

            return new ProcessResult(exitCode, stdout, stderr);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        } catch (ExecutionException e) {
            // пробрасываем исключение, которое случилось внутри handler-а
            throw new RuntimeException("Exception in stream handler", e.getCause());
        } finally {
            // Попытка аккуратно закрыть потоки процесса
            try { process.getInputStream().close(); } catch (IOException ignored) {}
            try { process.getErrorStream().close(); } catch (IOException ignored) {}
            try { process.getOutputStream().close(); } catch (IOException ignored) {}

            // Убиваем процесс если он почему-то ещё висит и принудительно завершить executor
            process.destroyForcibly();
            executor.shutdown();
            try {
                if (!executor.awaitTermination(2, TimeUnit.SECONDS)) executor.shutdownNow();
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
