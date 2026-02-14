package com.educode.educodeApi.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

@Service
public class FileManagementUtil {

    private static final Logger log = LoggerFactory.getLogger(FileManagementUtil.class);

    public void createFIFO(Path path, String name) throws IOException, InterruptedException {
        String[] command = { "bash", "-c", String.format("(cd %s && mkfifo %s)", path.toAbsolutePath(), name) };

        Files.deleteIfExists(path.resolve(name));

        ProcessBuilder processBuilder = new ProcessBuilder(command);
        Process process = processBuilder.start();
        process.waitFor();
    }

    public void deleteDirectoryFiles(Path dirPath, boolean saveRoot) throws IOException {
        if (Files.notExists(dirPath)) {
            log.debug("Directory doesn't exists: {}", dirPath);
            return;
        }

        Files.walkFileTree(dirPath, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                if (!saveRoot || dir != dirPath) Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    public void deleteDirectoryFiles(Path dirPath) throws IOException {
        deleteDirectoryFiles(dirPath, false);
    }

    public void truncateFile(Path filePath) {
        try {
            Files.newOutputStream(
                    filePath,
                    StandardOpenOption.TRUNCATE_EXISTING
            ).close();
        } catch (IOException ignored) {
        }
    }

    public Path createTempDirectory(String prefix) throws IOException {
        return Files.createTempDirectory(prefix);
    }

    public Path createFile(Path path) throws IOException {
        return Files.createFile(path);
    }

    public Path createFileIfNotExists(Path path) throws IOException {
        if (!Files.exists(path))
            return Files.createFile(path);
        else
            return path;
    }

    public Path createDirectory(Path path) throws IOException {
        return Files.createDirectory(path);
    }

    public void writeStringToFile(Path path, String content) throws IOException {
        Files.writeString(path, content);
    }

    public void setPosixFilePermissions(Path path, Set<PosixFilePermission> permissions) throws IOException {
        Files.setPosixFilePermissions(path, permissions);
    }

    public String readStringFromFile(Path path) throws IOException {
        return Files.readString(path);
    }

    public boolean supportsPosixFilePermissions(Path file) throws IOException {
        return Files.getFileStore(file).supportsFileAttributeView("posix");
    }

    public Long getFileSize(String path) {
        return getFileSize(Paths.get(path));
    }

    public Long getFileSize(Path p) {
        if (Files.exists(p) && Files.isRegularFile(p)) {
            try {
                return Files.size(p);
            } catch (IOException e) {
                return null;
            }
        } else {
            return null;
        }
    }

    public Long getDirectorySize(Path path) {
        if (!Files.exists(path)) return 0L;
        try (java.util.stream.Stream<Path> stream = Files.walk(path)) {
            return stream
                    .filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .mapToLong(p -> {
                        try { return Files.size(p); }
                        catch (IOException e) {
                            log.error("Error get file size: {}", p, e);
                            return 0L;
                        }
                    })
                    .sum();
        } catch (IOException e) {
            log.error("Error get directory size: {}", path, e);
        }

        return null;
    }
}
