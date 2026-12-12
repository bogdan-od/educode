package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.checker.CheckerCreateDTO;
import com.educode.educodeApi.DTO.checker.CheckerUpdateDTO;
import com.educode.educodeApi.DTO.code.ProgrammingLanguage;
import com.educode.educodeApi.enums.LogLevel;
import com.educode.educodeApi.events.CheckerCreatedEvent;
import com.educode.educodeApi.events.CheckerDeleteEvent;
import com.educode.educodeApi.events.CheckerUpdateEvent;
import com.educode.educodeApi.exceptions.BadRequestError;
import com.educode.educodeApi.exceptions.ContainerBuildingException;
import com.educode.educodeApi.exceptions.NotFoundError;
import com.educode.educodeApi.lazyinit.CheckerInclude;
import com.educode.educodeApi.mappers.CheckerMapper;
import com.educode.educodeApi.models.Checker;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.properties.CheckerProperties;
import com.educode.educodeApi.repositories.CheckerRepository;
import com.educode.educodeApi.services.base.BaseEntityService;
import com.educode.educodeApi.utils.FileManagementUtil;
import com.educode.educodeApi.utils.LogDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class CheckerService implements BaseEntityService<Checker, Long> {
    private static final Logger log = LoggerFactory.getLogger(CheckerService.class);
    private final CheckerRepository checkerRepository;
    private final ApplicationEventPublisher publisher;
    private final FileManagementUtil fileManagementUtil;
    private final LazyInitializerService lazyInitializerService;
    private final ProgrammingLanguageService programmingLanguageService;
    private final CheckerProperties checkerProperties;
    private final DockerClient dockerClient;
    private final CheckerMapper checkerMapper;

    public CheckerService(CheckerRepository checkerRepository, ApplicationEventPublisher publisher, FileManagementUtil fileManagementUtil, LazyInitializerService lazyInitializerService, ProgrammingLanguageService programmingLanguageService, CheckerProperties checkerProperties, DockerClient dockerClient, CheckerMapper checkerMapper) {
        this.checkerRepository = checkerRepository;
        this.publisher = publisher;
        this.fileManagementUtil = fileManagementUtil;
        this.lazyInitializerService = lazyInitializerService;
        this.programmingLanguageService = programmingLanguageService;
        this.checkerProperties = checkerProperties;
        this.dockerClient = dockerClient;
        this.checkerMapper = checkerMapper;
    }

    @Transactional
    public Checker createChecker(CheckerCreateDTO dto, Path compiledFilePath, User user) {
        Checker checker = checkerMapper.fromCreateDTO(dto, user, compiledFilePath);
        publisher.publishEvent(new CheckerCreatedEvent(this, checker.getId(), compiledFilePath, dto));
        checkerRepository.save(checker);
        return checker;
    }

    @Transactional
    public void renameChecker(Long id, CheckerUpdateDTO dto) {
        Checker current = checkerRepository.lockById(id).orElseThrow(NotFoundError::new);
        if (!current.getLanguageId().equals(dto.languageId())) {
            throw new BadRequestError("Для зміни мови перевіряючої програми потрібен новий файл");
        }
        current.setName(dto.name());
    }

    @Transactional
    public void updateChecker(Checker checker, CheckerUpdateDTO dto, Path compiledFilePath) {
        Path oldCompiledFilePath = Paths.get(checkerProperties.getBasePath()).resolve(checker.getFilename());
        checkerMapper.setFromUpdateDTO(checker, dto, compiledFilePath);
        publisher.publishEvent(new CheckerUpdateEvent(this, checker.getId(), dto, compiledFilePath, oldCompiledFilePath));
        checkerRepository.save(checker);
    }

    @Transactional(readOnly = true)
    public Checker findById(Long id, Set<CheckerInclude> checkerIncludeSet) {
        Checker checker = findById(id);
        lazyInitializerService.initialize(checker, checkerIncludeSet);
        return checker;
    }

    @Override
    public JpaRepository<Checker, Long> getRepository() {
        return checkerRepository;
    }

    @Override
    public LazyInitializerService getLazyInitializerService() {
        return lazyInitializerService;
    }

    public Path validateChecker(User authUser, String languageId, MultipartFile file, Checker checker) {
        ProgrammingLanguage programmingLanguage = programmingLanguageService.getProgrammingLanguage(languageId).orElse(null);

        if (programmingLanguage == null) {
            throw new BadRequestError("Не знайдено мову програмування", LogDescriptor.of(
                    LogLevel.DEBUG, "Programming language with ID {} not found", List.of(() -> languageId)
            ));
        }

        if (!programmingLanguageService.canUseLanguageForChecker(languageId)) {
            throw new BadRequestError("Ця мова програмування не підтримується для перевіряючої програми", LogDescriptor.of(
                    LogLevel.DEBUG, "Programming language with ID {} is not allowed for checker creation", List.of(() -> languageId)
            ));
        }

        if (file == null) {
            if (checker != null)
                return Paths.get(checkerProperties.getBasePath()).resolve(checker.getFilename());
            else
                throw new BadRequestError("Файл для checker не може бути відсутнім");
        }

        if (file.getSize() == 0) {
            throw new BadRequestError("Розмір файла 0 байт", LogDescriptor.of(
                    LogLevel.DEBUG, "Uploaded file has zero size"
            ));
        }

        if (file.getSize() > checkerProperties.getCodeFileSizeLimit()) {
            throw new BadRequestError("Розмір файла перевищує ліміт у " + checkerProperties.getCodeFileSizeLimit() + " байт", LogDescriptor.of(
                    LogLevel.DEBUG, "Uploaded file size {} bytes exceeds limit of {} bytes",
                    List.of(file::getSize, checkerProperties::getCodeFileSizeLimit)
            ));
        }

        if (authUser.getCheckers().size() + (checker != null ? 0 : 1) > checkerProperties.getAmountPerUserLimit()) {
            throw new BadRequestError("Досягнуто максимальну кількість перевіряючих програм", LogDescriptor.of(
                    LogLevel.DEBUG, "User {} has reached maximum checker limit: {} checkers (limit: {})",
                    List.of(authUser::getId, () -> authUser.getCheckers().size(), checkerProperties::getAmountPerUserLimit)
            ));
        }

        String code;
        try (Stream<String> lines = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8)).lines()) {
            code = lines.collect(Collectors.joining("\n"));
        } catch (IOException e) {
            throw new BadRequestError("Помилка при зчитуванні файлу", LogDescriptor.of(
                    LogLevel.DEBUG, "Failed to read uploaded file content: {}", List.of(e::getMessage)
            ));
        }

        Path checkerBasePath = Paths.get(checkerProperties.getBasePath());
        Long userCheckersSize = authUser.getCheckers().stream().mapToLong(Checker::getSizeBytes).sum();

        long replacedBytes = checker == null ? 0 : checker.getSizeBytes();
        String filename;
        try {
            filename = dockerClient.compileAndSaveBinary(
                    programmingLanguage.id(),
                    programmingLanguage.version(),
                    code,
                    checkerProperties.getBasePath(),
                    checkerProperties.getBytesPerUserLimit() - userCheckersSize + replacedBytes
            );

            log.debug("Successfully compiled and saved checker binary with filename: {}", filename);
        } catch (ContainerBuildingException e) {
            throw new BadRequestError("Помилка при компіляції:\n" + e.getOutput(), LogDescriptor.of(
                    LogLevel.DEBUG, "Compilation failed for programming language {} (version {}): {}",
                    List.of(programmingLanguage::name, programmingLanguage::version, e::getOutput)
            ));
        } catch (Exception e) {
            throw new BadRequestError("Несподівана помилка при компіляції та збережені програми", LogDescriptor.of(
                    LogLevel.ERROR, "Unexpected error occurred during checker compilation and saving: {}",
                    List.of(e::getMessage)
            ));
        }

        Path compiledFilePath = checkerBasePath.resolve(filename);
        long compiledFileSize = fileManagementUtil.getDirectorySize(compiledFilePath);

        if (userCheckersSize + compiledFileSize - replacedBytes > checkerProperties.getBytesPerUserLimit()) {
            try {
                fileManagementUtil.deleteDirectoryFiles(compiledFilePath);
                log.debug("Cleaned up compiled files at path: {}", compiledFilePath);
            } catch (IOException e) {
                log.error("Failed to delete compiled files at path {}: {}", compiledFilePath, e.getMessage());
            }

            throw new BadRequestError("Ви вичерпали свій ліміт на загальний розмір перевіряючих програм", LogDescriptor.of(
                    LogLevel.DEBUG, "User {} exceeded storage limit: current {} bytes + new {} bytes > limit {} bytes",
                    List.of(authUser::getId, () -> userCheckersSize, () -> compiledFileSize, checkerProperties::getBytesPerUserLimit)
            ));
        }

        log.debug("Checker validation completed successfully for user {}", authUser.getId());
        return compiledFilePath;
    }

    public Path validateChecker(User authUser, CheckerCreateDTO createDTO, MultipartFile file) {
        return validateChecker(authUser, createDTO.languageId(), file, null);
    }

    public Path validateChecker(User authUser, CheckerUpdateDTO updateDTO, MultipartFile file, Checker checker) {
        return validateChecker(authUser, updateDTO.languageId(), file, checker);
    }

    public Page<Checker> findAll(Pageable pageable) {
        return checkerRepository.findAll(pageable);
    }

    @Transactional
    public void delete(Checker checker) {
        checkerRepository.delete(checker);
        publisher.publishEvent(new CheckerDeleteEvent(this, checkerMapper.toTechDTO(checker)));
    }
}
