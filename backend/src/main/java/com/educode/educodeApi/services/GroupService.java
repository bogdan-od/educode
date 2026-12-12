package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.group.GroupUpdateDTO;
import com.educode.educodeApi.enums.TreeNodeType;
import com.educode.educodeApi.exceptions.BadRequestError;
import com.educode.educodeApi.exceptions.NotFoundError;
import com.educode.educodeApi.lazyinit.GroupInclude;
import com.educode.educodeApi.models.Group;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.repositories.GroupRepository;
import com.educode.educodeApi.repositories.HomeworkRepository;
import com.educode.educodeApi.services.base.BaseEntityService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class GroupService implements BaseEntityService<Group, Long> {
    private final GroupRepository groupRepository;
    private final HomeworkRepository homeworkRepository;
    private final TreeNodeService treeNodeService;
    private final LazyInitializerService lazyInitializerService;

    public GroupService(GroupRepository groupRepository,
                        HomeworkRepository homeworkRepository,
                        TreeNodeService treeNodeService,
                        LazyInitializerService lazyInitializerService) {
        this.groupRepository = groupRepository;
        this.homeworkRepository = homeworkRepository;
        this.treeNodeService = treeNodeService;
        this.lazyInitializerService = lazyInitializerService;
    }

    @Override
    public JpaRepository<Group, Long> getRepository() {
        return groupRepository;
    }

    @Override
    public LazyInitializerService getLazyInitializerService() {
        return lazyInitializerService;
    }

    @Transactional
    public Group createGroup(String title, String description, TreeNode parent) {
        TreeNode treeNode = treeNodeService.createTreeNode(parent, TreeNodeType.GROUP, false);

        Group group = new Group(title, description, treeNode);
        return groupRepository.save(group);
    }

    @Transactional(readOnly = true)
    public Group findByTreeNode(TreeNode treeNode) {
        if (treeNode == null) return null;
        return groupRepository.findByTreeNode(treeNode);
    }

    @Transactional(readOnly = true)
    public Group findByTreeNodeId(Long treeNodeId, Set<GroupInclude> groupIncludes) {
        if (treeNodeId == null) return null;
        var group = groupRepository.findByTreeNodeId(treeNodeId);
        lazyInitializerService.initialize(group, groupIncludes);
        return group;
    }

    @Transactional
    public void updateGroup(Long id, GroupUpdateDTO update, boolean changeParent, TreeNode newParent) {
        Group current = groupRepository.lockById(id).orElseThrow(NotFoundError::new);
        if (changeParent) {
            treeNodeService.changeParent(current.getTreeNode(), newParent);
        }
        current.setTitle(update.title());
        current.setDescription(update.description());
    }

    /**
     * Видаляє Group (також видаляється пов'язаний TreeNode через cascade)
     */
    @Transactional
    public void delete(Group group) {
        Long id = group.getId();
        Group current = groupRepository.lockById(id).orElseThrow(NotFoundError::new);
        homeworkRepository.lockAllByGroupId(id);
        if (homeworkRepository.existsSubmissionByGroup(id)) {
            throw new BadRequestError("Неможливо видалити групу, в якій є здані рішення");
        }
        groupRepository.delete(current);
    }
}
