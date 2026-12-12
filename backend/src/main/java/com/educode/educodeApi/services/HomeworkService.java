package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.homework.HomeworkUpdateDTO;
import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.exceptions.BadRequestError;
import com.educode.educodeApi.exceptions.NotFoundError;
import com.educode.educodeApi.mappers.HomeworkMapper;
import com.educode.educodeApi.models.Group;
import com.educode.educodeApi.models.Homework;
import com.educode.educodeApi.models.Puzzle;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.repositories.HomeworkRepository;
import com.educode.educodeApi.services.base.BaseEntityService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
public class HomeworkService implements BaseEntityService<Homework, Long> {
    private final HomeworkRepository homeworkRepository;
    private final LazyInitializerService lazyInitializerService;
    private final GroupService groupService;
    private final TreeNodeService treeNodeService;
    private final HomeworkMapper homeworkMapper;

    public HomeworkService(HomeworkRepository homeworkRepository, LazyInitializerService lazyInitializerService, GroupService groupService, TreeNodeService treeNodeService, HomeworkMapper homeworkMapper) {
        this.homeworkRepository = homeworkRepository;
        this.lazyInitializerService = lazyInitializerService;
        this.groupService = groupService;
        this.treeNodeService = treeNodeService;
        this.homeworkMapper = homeworkMapper;
    }

    @Transactional
    public void update(Long id, HomeworkUpdateDTO update, Puzzle puzzle) {
        Homework current = homeworkRepository.lockById(id).orElseThrow(NotFoundError::new);
        if (!Objects.equals(current.getPuzzleId(), puzzle == null ? null : puzzle.getId())
                && getSubmissionsCount(current) > 0) {
            throw new BadRequestError("Неможливо змінити задачу в домашньому завданні, яке вже має здані рішення");
        }
        homeworkMapper.setFromUpdateDTO(current, update, puzzle);
        homeworkRepository.save(current);
    }

    @Transactional
    public void delete(Long id) {
        Homework current = homeworkRepository.lockById(id).orElseThrow(NotFoundError::new);
        if (getSubmissionsCount(current) > 0) {
            throw new BadRequestError("Неможливо видалити домашнє завдання, яке вже має здані рішення");
        }
        homeworkRepository.delete(current);
    }


    @Override
    public JpaRepository<Homework, Long> getRepository() {
        return homeworkRepository;
    }

    @Override
    public LazyInitializerService getLazyInitializerService() {
        return lazyInitializerService;
    }

    @Transactional(readOnly = true)
    public boolean hasPermission(Homework homework, User user, PermissionType permissionType) {
        if (homework == null || user == null || permissionType == null) return false;
        return treeNodeService.hasPermission(() -> homework.getGroup().getTreeNode(), user, permissionType);
    }

    @Transactional(readOnly = true)
    public boolean isMember(Homework homework, User user) {
        if (homework == null || user == null) return false;
        return treeNodeService.isMember(() -> homework.getGroup().getTreeNode(), user);
    }

    @Transactional(readOnly = true)
    public Page<Homework> findByGroup(Group group, Pageable pageable) {
        if (group == null) return Page.empty();
        return homeworkRepository.findByGroupOrderByCreatedAtDesc(group, pageable);
    }

    @Transactional(readOnly = true)
    public Page<Homework> findByGroupAndDeadline(Group group, boolean includeExpired, Pageable pageable) {
        if (group == null) return Page.empty();

        if (includeExpired) {
            return homeworkRepository.findByGroupOrderByCreatedAtDesc(group, pageable);
        } else {
            return homeworkRepository.findByGroupAndDeadlineAfterNowOrderByCreatedAtDesc(group, pageable);
        }
    }

    @Transactional(readOnly = true)
    public Page<Homework> findByUserMembership(User user, Pageable pageable) {
        if (user == null) return Page.empty();
        return homeworkRepository.findHomeworksByUserMembership(user.getId(), pageable);
    }

    @Transactional(readOnly = true)
    public Page<Homework> findActiveByUserMembership(User user, Pageable pageable) {
        if (user == null) return Page.empty();
        return homeworkRepository.findActiveHomeworksByUserMembership(user.getId(), pageable);
    }

    @Transactional(readOnly = true)
    public boolean hasUserSubmitted(Homework homework, User user) {
        if (homework == null || user == null) return false;
        return homeworkRepository.existsSubmissionByHomeworkAndUser(homework.getId(), user.getId());
    }

    @Transactional(readOnly = true)
    public long getSubmissionsCount(Homework homework) {
        if (homework == null) return 0;
        return homeworkRepository.countSubmissionsByHomework(homework.getId());
    }
}
