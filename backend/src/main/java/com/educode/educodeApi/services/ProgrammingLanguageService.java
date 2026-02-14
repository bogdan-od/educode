package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.code.ProgrammingLanguage;
import com.educode.educodeApi.exceptions.UnsupportedLanguageException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class ProgrammingLanguageService {

    private final List<ProgrammingLanguage> programmingLanguages;
    private final List<ProgrammingLanguage> checkerProgrammingLanguages;

    public ProgrammingLanguageService(StaticJsonService staticJsonService) throws IOException {
        ObjectMapper objectMapper = new ObjectMapper();
        programmingLanguages = objectMapper.readValue(staticJsonService.load("programmingLanguages.json").getJson(), new TypeReference<List<ProgrammingLanguage>>() {});
        checkerProgrammingLanguages = objectMapper.readValue(staticJsonService.load("checkerLanguages.json").getJson(), new TypeReference<List<ProgrammingLanguage>>() {});
    }

    public String getLanguageFromDockerImage(String dockerImage) {
        return dockerImage.split("-compiler:")[0];
    }

    public String getDockerImageFromLanguage(String language, String version) {
        return language + "-compiler:" + version;
    }

    public String getDockerImage(String lang, String langVersion) {
        String serverId = getServerId(lang, langVersion);

        // Перевірка підтримки мови
        if (!programmingLanguages.stream().map(ProgrammingLanguage::serverId).toList().contains(serverId))
            throw new UnsupportedLanguageException(lang);

        return getDockerImageFromLanguage(lang, langVersion);
    }

    public String getServerId(String language, String version) {
        return language + ":" + version;
    }

    public Optional<ProgrammingLanguage> getProgrammingLanguage(String serverId) {
        return programmingLanguages.stream().filter(programmingLanguage -> Objects.equals(programmingLanguage.serverId(), serverId)).findFirst();
    }

    public boolean canUseLanguageForChecker(String languageServerName) {
        return checkerProgrammingLanguages.stream().anyMatch(o -> Objects.equals(o.serverId(), languageServerName));
    }

    public boolean canUseLanguageForChecker(String language, String version) {
        return canUseLanguageForChecker(getServerId(language, version));
    }

    public boolean canUseLanguageForChecker(ProgrammingLanguage programmingLanguage) {
        return canUseLanguageForChecker(programmingLanguage.serverId());
    }

    public List<ProgrammingLanguage> getProgrammingLanguages() {
        return programmingLanguages;
    }

    public List<ProgrammingLanguage> getCheckerProgrammingLanguages() {
        return checkerProgrammingLanguages;
    }
}
