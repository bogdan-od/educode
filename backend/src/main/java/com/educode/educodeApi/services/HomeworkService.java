package com.educode.educodeApi.services;

import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.models.Group;
import com.educode.educodeApi.models.Homework;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.repositories.HomeworkRepository;
import com.educode.educodeApi.services.base.BaseEntityService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HomeworkService implements BaseEntityService<Homework, Long> {
    private final HomeworkRepository homeworkRepository;
    private final LazyInitializerService lazyInitializerService;
    private final GroupService groupService;
    private final TreeNodeService treeNodeService;

    public HomeworkService(HomeworkRepository homeworkRepository, LazyInitializerService lazyInitializerService, GroupService groupService, TreeNodeService treeNodeService) {
        this.homeworkRepository = homeworkRepository;
        this.lazyInitializerService = lazyInitializerService;
        this.groupService = groupService;
        this.treeNodeService = treeNodeService;
    }


    @Override
    public JpaRepository<Homework, Long> getRepository() {
        return homeworkRepository;
    }

    @Override
    public LazyInitializerService getLazyInitializerService() {
        return lazyInitializerService;
    }

    /**
     * Проверяет, имеет ли пользователь роль в группе домашнего задания
     * @param homework домашнее задание
     * @param user пользователь
     * @param permissionType проверяемая роль
     * @return true если пользователь имеет роль
     */
    @Transactional(readOnly = true)
    public boolean hasPermission(Homework homework, User user, PermissionType permissionType) {
        if (homework == null || user == null || permissionType == null) return false;
        return treeNodeService.hasPermission(() -> homework.getGroup().getTreeNode(), user, permissionType);
    }

    /**
     * Проверяет, является ли пользователь участником группы домашнего задания
     * @param homework домашнее задание
     * @param user пользователь
     * @return true если пользователь является участником группы
     */
    @Transactional(readOnly = true)
    public boolean isMember(Homework homework, User user) {
        if (homework == null || user == null) return false;
        return treeNodeService.isMember(() -> homework.getGroup().getTreeNode(), user);
    }

    /**
     * Получает список домашних заданий для группы
     * @param group группа
     * @param pageable параметры пагинации
     * @return страница домашних заданий
     */
    @Transactional(readOnly = true)
    public Page<Homework> findByGroup(Group group, Pageable pageable) {
        if (group == null) return Page.empty();
        return homeworkRepository.findByGroupOrderByCreatedAtDesc(group, pageable);
    }

    /**
     * Получает список домашних заданий для группы с фильтрацией по дедлайну
     * @param group группа
     * @param includeExpired включать ли просроченные задания
     * @param pageable параметры пагинации
     * @return страница домашних заданий
     */
    @Transactional(readOnly = true)
    public Page<Homework> findByGroupAndDeadline(Group group, boolean includeExpired, Pageable pageable) {
        if (group == null) return Page.empty();

        if (includeExpired) {
            return homeworkRepository.findByGroupOrderByCreatedAtDesc(group, pageable);
        } else {
            return homeworkRepository.findByGroupAndDeadlineAfterNowOrderByCreatedAtDesc(group, pageable);
        }
    }

    /**
     * Получает домашние задания пользователя (где он участник группы)
     * @param user пользователь
     * @param pageable параметры пагинации
     * @return страница домашних заданий
     */
    @Transactional(readOnly = true)
    public Page<Homework> findByUserMembership(User user, Pageable pageable) {
        if (user == null) return Page.empty();
        return homeworkRepository.findHomeworksByUserMembership(user.getId(), pageable);
    }

    /**
     * Получает активные (не просроченные) домашние задания пользователя
     * @param user пользователь
     * @param pageable параметры пагинации
     * @return страница активных домашних заданий
     */
    @Transactional(readOnly = true)
    public Page<Homework> findActiveByUserMembership(User user, Pageable pageable) {
        if (user == null) return Page.empty();
        return homeworkRepository.findActiveHomeworksByUserMembership(user.getId(), pageable);
    }

    /**
     * Проверяет, сдал ли пользователь домашнее задание
     * @param homework домашнее задание
     * @param user пользователь
     * @return true если пользователь уже сдал задание
     */
    @Transactional(readOnly = true)
    public boolean hasUserSubmitted(Homework homework, User user) {
        if (homework == null || user == null) return false;
        return homeworkRepository.existsSubmissionByHomeworkAndUser(homework.getId(), user.getId());
    }

    /**
     * Получает количество решений для домашнего задания
     * @param homework домашнее задание
     * @return количество решений
     */
    @Transactional(readOnly = true)
    public long getSubmissionsCount(Homework homework) {
        if (homework == null) return 0;
        return homeworkRepository.countSubmissionsByHomework(homework.getId());
    }
}
