package com.educode.educodeApi.services;

import com.educode.educodeApi.enums.TreeNodeType;
import com.educode.educodeApi.lazyinit.GroupInclude;
import com.educode.educodeApi.models.Group;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.repositories.GroupRepository;
import com.educode.educodeApi.services.base.BaseEntityService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * Сервис для работы с Group - содержит только специфичную для Group логику
 */
@Service
public class GroupService implements BaseEntityService<Group, Long> {
    private final GroupRepository groupRepository;
    private final TreeNodeService treeNodeService;
    private final LazyInitializerService lazyInitializerService;

    public GroupService(GroupRepository groupRepository,
                        TreeNodeService treeNodeService,
                        LazyInitializerService lazyInitializerService) {
        this.groupRepository = groupRepository;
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

    /**
     * Создает новую Group с TreeNode
     */
    @Transactional
    public Group createGroup(String title, String description, TreeNode parent) {
        // Создаем TreeNode (группы НЕ могут иметь детей - это листья)
        TreeNode treeNode = treeNodeService.createTreeNode(parent, TreeNodeType.GROUP, false);

        // Создаем Group
        Group group = new Group(title, description, treeNode);
        return groupRepository.save(group);
    }

    /**
     * Находит Group по TreeNode
     */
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

    /**
     * Обновляет Group
     */
    @Transactional
    public Group update(Group group) {
        return groupRepository.save(group);
    }

    /**
     * Удаляет Group (также удалится связанный TreeNode через cascade)
     */
    @Transactional
    public void delete(Group group) {
        if (group != null) {
            groupRepository.delete(group);
        }
    }

    /**
     * Переносит Group к другому родителю
     */
    @Transactional
    public void moveGroup(Group group, TreeNode newParent) {
        if (group == null || group.getTreeNode() == null) return;

        TreeNode treeNode = group.getTreeNode();
        treeNode.setParent(newParent);
        treeNodeService.save(treeNode);
    }
}
