package com.educode.educodeApi.services;

import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.models.TreeNodeMember;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.repositories.TreeNodeMemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Оптимизированный сервис для работы с разрешениями
 */
@Service
public class TreeNodePermissionService {
    private final TreeNodeService treeNodeService;
    private final TreeNodeMemberRepository memberRepository;
    private final TreeNodeHierarchyService hierarchyService;

    public TreeNodePermissionService(TreeNodeService treeNodeService,
                                     TreeNodeMemberRepository memberRepository,
                                     TreeNodeHierarchyService hierarchyService) {
        this.treeNodeService = treeNodeService;
        this.memberRepository = memberRepository;
        this.hierarchyService = hierarchyService;
    }

    /**
     * Получает все разрешения пользователя в узле (с учетом наследования)
     */
    @Transactional(readOnly = true)
    public Set<PermissionType> getAllEffectivePermissions(TreeNode treeNode, User user) {
        Set<PermissionType> permissions = new HashSet<>();

        List<TreeNode> path = hierarchyService.getPathFromRoot(treeNode);

        for (TreeNode node : path) {
            TreeNodeMember member = memberRepository.findByUserAndTreeNode(user, node);
            if (member != null) {
                permissions.addAll(member.getAllPermissions());
            }
        }

        return permissions;
    }

    /**
     * Проверяет множество разрешений одним запросом
     */
    @Transactional(readOnly = true)
    public Map<PermissionType, Boolean> checkMultiplePermissions(
            TreeNode treeNode,
            User user,
            Set<PermissionType> permissionsToCheck) {

        Set<PermissionType> effectivePermissions = getAllEffectivePermissions(treeNode, user);

        return permissionsToCheck.stream()
                .collect(Collectors.toMap(
                        p -> p,
                        effectivePermissions::contains
                ));
    }

    /**
     * Находит всех пользователей с определенным разрешением в поддереве
     */
    @Transactional(readOnly = true)
    public Set<User> findAllUsersWithPermissionInSubtree(
            TreeNode rootNode,
            PermissionType permission) {

        List<TreeNode> allNodes = hierarchyService.getAllDescendants(rootNode);
        Set<User> users = new HashSet<>();

        for (TreeNode node : allNodes) {
            List<TreeNodeMember> members = memberRepository
                    .findByTreeNode(node, org.springframework.data.domain.Pageable.unpaged())
                    .getContent();

            users.addAll(members.stream()
                    .filter(m -> m.hasPermission(permission))
                    .map(TreeNodeMember::getUser)
                    .collect(Collectors.toSet()));
        }

        return users;
    }

    /**
     * Получает эффективные разрешения для всех узлов пользователя
     */
    @Transactional(readOnly = true)
    public Map<TreeNode, Set<PermissionType>> getAllUserPermissions(User user) {
        List<TreeNodeMember> memberships = memberRepository
                .findByUser(user, org.springframework.data.domain.Pageable.unpaged())
                .getContent();

        Map<TreeNode, Set<PermissionType>> result = new HashMap<>();

        for (TreeNodeMember member : memberships) {
            TreeNode node = member.getTreeNode();
            Set<PermissionType> permissions = getAllEffectivePermissions(node, user);
            result.put(node, permissions);
        }

        return result;
    }
}
