package com.educode.educodeApi.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

@Service
public class FileManagementUtil {

    private static final Logger log = LoggerFactory.getLogger(FileManagementUtil.class);

    public void createFIFO(Path path, String name) throws IOException, InterruptedException {
        Path fifo = path.resolve(name).toAbsolutePath();
        Files.deleteIfExists(fifo);
        Process process = new ProcessBuilder("mkfifo", "--", fifo.toString())
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        if (process.waitFor() != 0) {
            throw new IOException("Could not create FIFO: " + fifo);
        }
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

    public Path createBoundedTmpfsDirectory(Path mountPoint, long maxCapacityBytes, String prefix) throws IOException {
        Path directory = mountPoint.toRealPath();
        FileStore store = Files.getFileStore(directory);
        long capacity = store.getTotalSpace();
        if (!Files.isDirectory(directory) || directory.getParent() == null || !store.type().equals("tmpfs")
                || store.equals(Files.getFileStore(directory.getParent())) || capacity <= 0 || capacity > maxCapacityBytes) {
            throw new IOException("Expected a dedicated tmpfs mount of at most " + maxCapacityBytes + " bytes at " + mountPoint);
        }
        return Files.createTempDirectory(directory, prefix);
    }

    public void copyRegularFiles(Path source, Path destination, long maxBytes) throws IOException {
        if (maxBytes < 0) {
            throw new IOException("No space left in checker artifact quota");
        }
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            private long remaining = maxBytes;

            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Path copy = destination.resolve(source.relativize(dir));
                if (!dir.equals(source)) {
                    Files.createDirectory(copy);
                }
                Files.setPosixFilePermissions(copy, PosixFilePermissions.fromString("rwxr-xr-x"));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) throws IOException {
                if (!attrs.isRegularFile()) {
                    throw new IOException("Unexpected non-regular checker artifact: " + source.relativize(path));
                }
                if (attrs.size() > remaining) {
                    throw new IOException("Checker artifacts exceed " + maxBytes + " bytes");
                }
                remaining -= attrs.size();
                Path copy = destination.resolve(source.relativize(path));
                Files.copy(path, copy, LinkOption.NOFOLLOW_LINKS);
                boolean executable = Files.getPosixFilePermissions(path, LinkOption.NOFOLLOW_LINKS)
                        .contains(PosixFilePermission.OWNER_EXECUTE);
                Files.setPosixFilePermissions(copy, PosixFilePermissions.fromString(
                        executable ? "rwxr-xr-x" : "rw-r--r--"));
                return FileVisitResult.CONTINUE;
            }
        });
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
