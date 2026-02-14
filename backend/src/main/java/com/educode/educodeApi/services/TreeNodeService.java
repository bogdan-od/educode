package com.educode.educodeApi.services;

import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.enums.TreeNodeType;
import com.educode.educodeApi.exceptions.NotFoundError;
import com.educode.educodeApi.exceptions.ServerError;
import com.educode.educodeApi.lazyinit.GroupInclude;
import com.educode.educodeApi.lazyinit.NodeInclude;
import com.educode.educodeApi.models.*;
import com.educode.educodeApi.repositories.GroupRepository;
import com.educode.educodeApi.repositories.NodeRepository;
import com.educode.educodeApi.repositories.TreeNodeRepository;
import com.educode.educodeApi.repositories.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class TreeNodeService {
    private final TreeNodeRepository treeNodeRepository;
    private final GroupService groupService;
    private final NodeService nodeService;
    private final NodeRepository nodeRepository;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final TreeNodeMemberService memberService;
    private final LazyInitializerService lazyInitializerService;

    private static final Logger log = LoggerFactory.getLogger(TreeNodeService.class);


    public TreeNodeService(TreeNodeRepository treeNodeRepository, @Lazy GroupService groupService, @Lazy NodeService nodeService, NodeRepository nodeRepository, GroupRepository groupRepository, UserRepository userRepository, TreeNodeMemberService memberService,
                           LazyInitializerService lazyInitializerService) {
        this.treeNodeRepository = treeNodeRepository;
        this.groupService = groupService;
        this.nodeService = nodeService;
        this.nodeRepository = nodeRepository;
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.memberService = memberService;
        this.lazyInitializerService = lazyInitializerService;
    }

    /**
     * Проверяет наличие разрешения у пользователя в узле с учетом наследования
     * ИСПРАВЛЕНО: Теперь использует один нативный SQL-запрос (CTE).
     */
    @Transactional(readOnly = true)
    public boolean hasPermission(Supplier<TreeNode> treeNode, User user, PermissionType permissionType) {
        return hasPermission(treeNode.get(), user, permissionType);
    }

    /**
     * Проверяет наличие разрешения у пользователя в узле с учетом наследования
     * ИСПРАВЛЕНО: Теперь использует один нативный SQL-запрос (CTE).
     */
    @Transactional(readOnly = true)
    public boolean hasPermission(TreeNode treeNode, User user, PermissionType permissionType) {
        if (treeNode == null || user == null || user.getId() == null || permissionType == null) {
            return false;
        }

        // Используем новый метод репозитория
        // Передаем .getCode() (Integer) в нативный запрос
        return treeNodeRepository.hasPermissionInNodeOrAncestors(
                treeNode.getId(),
                user.getId(),
                permissionType.getCode()
        ) != 0;
    }

    @Transactional(readOnly = true)
    public Long getMaxRolePriorityInNodeOrAncestors(TreeNode treeNode, User user) {
        if (treeNode == null || user == null) return 0L;
        return treeNodeRepository.getMaxRolePriorityInNodeOrAncestors(treeNode.getId(), user.getId());
    }

    /**
     * Проверяет разрешение с учетом глобального контекста
     */
    @Transactional(readOnly = true)
    public boolean hasGlobalPermission(TreeNode treeNode, User user, PermissionType permissionType) {
        // Проверяем глобальное разрешение пользователя
        if (treeNode == null && user.hasPermission(permissionType)) {
            return true;
        }

        // Проверяем в иерархии (теперь это быстрый запрос)
        return treeNode != null && hasPermission(treeNode, user, permissionType);
    }

    /**
     * Проверяет членство пользователя в узле с учетом наследования
     * ИСПРАВЛЕНО: Теперь использует один нативный SQL-запрос (CTE).
     */
    @Transactional(readOnly = true)
    public boolean isMember(Supplier<TreeNode> treeNode, User user) {
        return isMember(treeNode.get(), user);
    }

    /**
     * Проверяет членство пользователя в узле с учетом наследования
     * ИСПРАВЛЕНО: Теперь использует один нативный SQL-запрос (CTE).
     */
    @Transactional(readOnly = true)
    public boolean isMember(TreeNode treeNode, User user) {
        if (treeNode == null || user == null || user.getId() == null) {
            return false;
        }
        // Используем новый метод репозитория
        return treeNodeRepository.isMemberOfNodeOrAncestors(treeNode.getId(), user.getId()) != 0;
    }

    /**
     * Проверяет наличие ресурса (Puzzle) в узле с учетом наследования
     * ИСПРАВЛЕНО: Теперь использует один нативный SQL-запрос (CTE).
     */
    @Transactional(readOnly = true)
    public boolean hasResource(TreeNode treeNode, Puzzle puzzle) {
        if (treeNode == null || puzzle == null || puzzle.getId() == null) {
            return false;
        }
        // Используем новый метод репозитория
        return treeNodeRepository.hasResourceInNodeOrAncestors(treeNode.getId(), puzzle.getId()) != 0;
    }

    /**
     * Проверяет, является ли один узел потомком другого
     * (Этот метод можно также оптимизировать с помощью CTE, если он станет узким местом)
     */
    @Transactional(readOnly = true)
    public boolean isDescendantOf(TreeNode potentialAncestor, TreeNode potentialDescendant) {
        if (potentialAncestor == null || potentialDescendant == null) return false;
        Long ancestorId = potentialAncestor.getId();
        Long currentId = potentialDescendant.getId();
        if (ancestorId == null || currentId == null) return false;
        if (Objects.equals(ancestorId, currentId)) return true;

        // Идем вверх по parentId до корня
        TreeNode current = treeNodeRepository.findById(currentId).orElse(null);
        while (current != null && current.getParentId() != null) {
            if (Objects.equals(current.getParentId(), ancestorId)) return true;
            current = treeNodeRepository.findById(current.getParentId()).orElse(null);
        }
        return false;
    }

    /**
     * Проверяет наличие дочерних элементов
     */
    @Transactional(readOnly = true)
    public boolean hasChildren(TreeNode treeNode) {
        if (treeNode == null) return false;
        // Оптимизация: используем existsByParent вместо загрузки всей коллекции
        return treeNodeRepository.existsByParent(treeNode);
    }

    /**
     * Получает всех потомков узла рекурсивно
     * (ВНИМАНИЕ: Этот метод все еще загружает всех потомков в память.
     * Если он нужен для hasPermission/isMember, он больше не используется.
     * Если он используется для других целей, его тоже можно переписать на CTE.)
     */
    @Transactional(readOnly = true)
    public List<TreeNode> getAllDescendants(TreeNode treeNode) {
        if (treeNode == null) return List.of();

        List<TreeNode> result = new ArrayList<>();
        result.add(treeNode);

        // Загружаем детей явно, если они LAZY
        TreeNode loadedNode = treeNodeRepository.findByIdWithChildren(treeNode.getId()).orElse(null);
        if (loadedNode == null) return result;

        if (loadedNode.getChildren() != null) {
            for (TreeNode child : loadedNode.getChildren()) {
                result.addAll(getAllDescendants(child)); // Рекурсивный вызов
            }
        }

        return result;
    }

    /**
     * Получает все ресурсы, доступные в узле (включая унаследованные)
     * ИСПРАВЛЕНО: Принимает Pageable и делегирует репозиторию.
     */
    @Transactional(readOnly = true)
    public Page<Long> getAllAccessiblePuzzlesIds(TreeNode treeNode, Pageable pageable) {
        if (treeNode == null) return Page.empty();
        // Используем новый метод репозитория с CTE
        Page<Long> ids = treeNodeRepository.findAllAccessiblePuzzles(treeNode.getId(), pageable);
        return ids;
    }

    /**
     * Создает новый узел дерева
     */
    @Transactional
    public TreeNode createTreeNode(TreeNode parent, Boolean canHaveChildren) {
        TreeNode treeNode = new TreeNode(parent, canHaveChildren);
        return treeNodeRepository.save(treeNode);
    }

    /**
     * Создает новый узел дерева
     */
    @Transactional
    public TreeNode createTreeNode(TreeNode parent, TreeNodeType type, Boolean canHaveChildren) {
        TreeNode treeNode = new TreeNode(parent, canHaveChildren, type);
        return treeNodeRepository.save(treeNode);
    }

    /**
     * Удаляет узел дерева
     */
    @Transactional
    public void deleteTreeNode(TreeNode treeNode) {
        if (treeNode != null) {
            treeNodeRepository.delete(treeNode);
        }
    }

    /**
     * Находит узел по ID
     */
    @Transactional(readOnly = true)
    public TreeNode findById(Long id) {
        return id != null ? treeNodeRepository.findById(id).orElse(null) : null;
    }

    /**
     * Сохраняет изменения в узле
     */
    @Transactional
    public TreeNode save(TreeNode treeNode) {
        return treeNodeRepository.save(treeNode);
    }

    @Transactional(readOnly = true)
    public List<TreeNode> getPath(TreeNode treeNode) {
        List<Long> breadcrumbIds = treeNodeRepository.getBreadcrumbIds(treeNode.getId());
        List<TreeNode> nodes = treeNodeRepository.findAllById(breadcrumbIds);

        // Сортируем в том же порядке, что и breadcrumbIds
        Map<Long, TreeNode> nodeMap = nodes.stream()
                .collect(Collectors.toMap(TreeNode::getId, Function.identity()));

        return breadcrumbIds.stream()
                .map(nodeMap::get)
                .collect(Collectors.toList());
    }

    public TreeNodeEntity findByTreeNode(TreeNode treeNode) {
        if (treeNode.getType() == TreeNodeType.FREE) {
            throw new NotFoundError("Цей вузол вільний");
        } else if (treeNode.getType() == TreeNodeType.GROUP) {
            return groupService.findByTreeNodeId(treeNode.getId(), Set.of(GroupInclude.TREE_NODE));
        } else if (treeNode.getType() == TreeNodeType.NODE) {
            return nodeService.findByTreeNodeId(treeNode.getId(), Set.of(NodeInclude.TREE_NODE));
        } else {
            throw new ServerError("Сервер ще не знайомий з таким типом вузла");
        }
    }

    public List<TreeNodeEntity> findAllByTreeNodes(List<TreeNode> treeNodes) {
        List<Long> nodeTnIds = new ArrayList<>();
        List<Long> groupTnIds = new ArrayList<>();

        for (TreeNode treeNode : treeNodes) {
            if (treeNode.getType() == TreeNodeType.NODE) nodeTnIds.add(treeNode.getId());
            else if (treeNode.getType() == TreeNodeType.GROUP) groupTnIds.add(treeNode.getId());
        }

        List<Node> nodes = nodeRepository.findAllByTreeNodeIdIn(nodeTnIds);
        List<Group> groups = groupRepository.findAllByTreeNodeIdIn(groupTnIds);
        List<TreeNodeEntity> result = new ArrayList<>(nodes.size() + groups.size());
        result.addAll(nodes);
        result.addAll(groups);

        return result;
    }

    public Page<User> findAccessibleUsersByLogin(TreeNode treeNode, String query, Pageable pageable) {
        Page<Long> ids = treeNodeRepository.findAccessibleUsersByLogin(treeNode.getId(), query, pageable);
        return new PageImpl<>(userRepository.findAllById(ids), pageable, ids.getTotalElements());
    }

    public boolean isLastTreeNodeAdmin(TreeNode treeNode, TreeNodeMember member) {
        String adminRoleName = getAdminRoleName(treeNode);

        if (adminRoleName != null && member.hasRole(adminRoleName)) {
            long ownerCount = memberService.countMembersWithRole(treeNode, adminRoleName);

            return ownerCount <= 1;
        }

        return false;
    }

    public String getAdminRoleName(TreeNode treeNode) {
        return switch (treeNode.getType()) {
            case NODE -> "NODE_OWNER";
            case GROUP -> "GROUP_OWNER";
            case null, default -> null;
        };
    }
}
