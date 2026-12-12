package com.educode.educodeApi.properties;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@ConfigurationProperties(prefix = "docker")
@Validated
public class DockerProperties {
    @NotNull(message = "Host must not be null")
    private String host;

    @NotNull(message = "Seccomp profile must not be null")
    private String seccompProfile;

    @NotNull
    private String workspace = "/run/educode-runner";

    @Positive
    private long workspaceMaxBytes = 512L * 1024 * 1024;

    public long getWorkspaceMaxBytes() {
        return workspaceMaxBytes;
    }

    public void setWorkspaceMaxBytes(long workspaceMaxBytes) {
        this.workspaceMaxBytes = workspaceMaxBytes;
    }

    public String getWorkspace() {
        return workspace;
    }

    public void setWorkspace(String workspace) {
        this.workspace = workspace;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public String getSeccompProfile() {
        return seccompProfile;
    }

    public void setSeccompProfile(String seccompProfile) {
        this.seccompProfile = seccompProfile;
    }
}
