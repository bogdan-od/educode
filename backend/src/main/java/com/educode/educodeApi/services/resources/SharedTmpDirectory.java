package com.educode.educodeApi.services.resources;

import com.educode.educodeApi.utils.FileManagementUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Ресурс временной директории
 */
public class SharedTmpDirectory extends SharedResource {
    private final Path tmpDirPath;
    private final FileManagementUtil fileManagementUtil;
    private static final Logger log = LoggerFactory.getLogger(SharedTmpDirectory.class);

    SharedTmpDirectory(String tmpDirPath, FileManagementUtil fileManagementUtil) {
        this.tmpDirPath = Paths.get(tmpDirPath);
        this.fileManagementUtil = fileManagementUtil;
        log.debug("Created shared tmp directory resource: {}", tmpDirPath);
    }

    public Path getTmpDirPath() {
        return tmpDirPath;
    }

    public String getTmpDirPathAsString() {
        return tmpDirPath.toString();
    }

    @Override
    protected void doDispose() {
        try {
            log.debug("Disposing tmp directory: {}", tmpDirPath);
            fileManagementUtil.deleteDirectoryFiles(tmpDirPath);
            log.debug("Tmp directory disposed successfully: {}", tmpDirPath);
        } catch (Exception e) {
            log.error("Failed to dispose tmp directory: {}", tmpDirPath, e);
        }
    }

    @Override
    protected void onDisposed() {
        ResourceRegistry.removeTmpDirectory(tmpDirPath.toString());
    }
}
