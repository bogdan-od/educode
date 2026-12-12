package com.educode.educodeApi;

import com.educode.educodeApi.utils.FileManagementUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileManagementUtilTest {
    @TempDir
    Path directory;
    private final FileManagementUtil files = new FileManagementUtil();

    @Test
    void testWorkspace_Fail_NoDedicatedTmpfs() {
        assertThrows(IOException.class,
                () -> files.createBoundedTmpfsDirectory(directory, Long.MAX_VALUE, "runner_"));
    }

    @Test
    void testCopyArtifact_Success_PreservesExecutableBit() throws IOException {
        Path source = Files.createDirectory(directory.resolve("staging"));
        Path destination = Files.createDirectory(directory.resolve("persistent"));
        Path artifact = Files.writeString(Files.createDirectory(source.resolve("bin")).resolve("main"), "1234");
        Files.setPosixFilePermissions(artifact, PosixFilePermissions.fromString("rwx------"));

        files.copyRegularFiles(source, destination, 4);

        Path copy = destination.resolve("bin/main");
        assertEquals("1234", Files.readString(copy));
        assertEquals(PosixFilePermissions.fromString("rwxr-xr-x"), Files.getPosixFilePermissions(copy));
    }

    @Test
    void testCopyArtifact_Fail_OverQuota() throws IOException {
        Path source = Files.createDirectory(directory.resolve("staging"));
        Path destination = Files.createDirectory(directory.resolve("persistent"));
        Files.writeString(source.resolve("main"), "1234");

        assertThrows(IOException.class, () -> files.copyRegularFiles(source, destination, 3));
        assertFalse(Files.exists(destination.resolve("main")));
    }

    @Test
    void testCopyArtifact_Fail_Symlink() throws IOException {
        Path source = Files.createDirectory(directory.resolve("staging"));
        Path destination = Files.createDirectory(directory.resolve("persistent"));
        Path target = Files.writeString(directory.resolve("outside"), "content");
        Files.createSymbolicLink(source.resolve("main"), target);

        assertThrows(IOException.class, () -> files.copyRegularFiles(source, destination, 100));
        assertFalse(Files.isSymbolicLink(destination.resolve("main")));
    }
}
