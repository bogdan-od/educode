package com.educode.educodeApi.services;

import com.educode.educodeApi.enums.TreeNodeType;
import com.educode.educodeApi.lazyinit.GroupInclude;
import com.educode.educodeApi.lazyinit.NodeInclude;
import com.educode.educodeApi.models.Group;
import com.educode.educodeApi.models.Node;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.repositories.GroupRepository;
import com.educode.educodeApi.repositories.NodeRepository;
import com.educode.educodeApi.repositories.TreeNodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Сервис для навигации по иерархии дерева
 */
@Service
public class TreeNodeHierarchyService {
    private final TreeNodeRepository treeNodeRepository;
    private final NodeRepository nodeRepository;
    private final GroupRepository groupRepository;
    private final TreeNodeService treeNodeService;
    private final LazyInitializerService lazyInitializerService;

    public TreeNodeHierarchyService(TreeNodeRepository treeNodeRepository,
                                    NodeRepository nodeRepository,
                                    GroupRepository groupRepository,
                                    TreeNodeService treeNodeService, LazyInitializerService lazyInitializerService) {
        this.treeNodeRepository = treeNodeRepository;
        this.nodeRepository = nodeRepository;
        this.groupRepository = groupRepository;
        this.treeNodeService = treeNodeService;
        this.lazyInitializerService = lazyInitializerService;
    }

    /**
     * Получает путь от корня до узла
     */
    @Transactional(readOnly = true)
    public List<TreeNode> getPathFromRoot(TreeNode treeNode) {
        return treeNodeService.getPath(treeNode);
    }

    /**
     * Получает все корневые узлы
     */
    @Transactional(readOnly = true)
    public List<TreeNode> getRootNodes() {
        return treeNodeRepository.findAllByParentIsNull();
    }

    /**
     * Получает все дочерние TreeNode
     */
    @Transactional(readOnly = true)
    public List<TreeNode> getChildren(TreeNode treeNode) {
        if (treeNode == null) return List.of();
        return treeNodeRepository.findAllByParent(treeNode);
    }

    /**
     * Получает все дочерние Node
     */
    @Transactional(readOnly = true)
    public List<Node> getChildNodes(TreeNode treeNode) {
        if (treeNode == null) return List.of();

        return getChildren(treeNode).stream()
                .filter(tn -> tn.getType() == TreeNodeType.NODE)
                .map(nodeRepository::findByTreeNode)
                .filter(node -> node != null)
                .peek(node -> lazyInitializerService.initialize(node, Set.of(NodeInclude.TREE_NODE)))
                .collect(Collectors.toList());
    }

    /**
     * Получает все дочерние Group
     */
    @Transactional(readOnly = true)
    public List<Group> getChildGroups(TreeNode treeNode) {
        if (treeNode == null) return List.of();

        return getChildren(treeNode).stream()
                .filter(tn -> tn.getType() == TreeNodeType.GROUP)
                .filter(tn -> !tn.getCanHaveChildren()) // Группы не могут иметь детей
                .map(groupRepository::findByTreeNode)
                .filter(group -> group != null)
                .peek(group -> lazyInitializerService.initialize(group, Set.of(GroupInclude.TREE_NODE)))
                .collect(Collectors.toList());
    }

    /**
     * Получает всех потомков рекурсивно
     */
    @Transactional(readOnly = true)
    public List<TreeNode> getAllDescendants(TreeNode treeNode) {
        return treeNodeService.getAllDescendants(treeNode);
    }

    /**
     * Получает всех потомков Node рекурсивно
     */
    @Transactional(readOnly = true)
    public List<Node> getAllDescendantNodes(TreeNode treeNode) {
        return getAllDescendants(treeNode).stream()
                .map(nodeRepository::findByTreeNode)
                .filter(node -> node != null)
                .collect(Collectors.toList());
    }

    /**
     * Получает всех потомков Group рекурсивно
     */
    @Transactional(readOnly = true)
    public List<Group> getAllDescendantGroups(TreeNode treeNode) {
        return getAllDescendants(treeNode).stream()
                .filter(tn -> !tn.getCanHaveChildren())
                .map(groupRepository::findByTreeNode)
                .filter(group -> group != null)
                .collect(Collectors.toList());
    }

    /**
     * Проверяет, является ли один узел потомком другого
     */
    @Transactional(readOnly = true)
    public boolean isDescendantOf(TreeNode ancestor, TreeNode descendant) {
        return treeNodeService.isDescendantOf(ancestor, descendant);
    }

    /**
     * Получает уровень узла в дереве (0 для корня)
     */
    @Transactional(readOnly = true)
    public int getLevel(TreeNode treeNode) {
        if (treeNode == null) return -1;

        int level = 0;
        TreeNode current = treeNode.getParent();

        while (current != null) {
            level++;
            current = current.getParent();
        }

        return level;
    }

    /**
     * Получает количество потомков узла
     */
    @Transactional(readOnly = true)
    public long countDescendants(TreeNode treeNode) {
        if (treeNode == null) return 0;
        return getAllDescendants(treeNode).size() - 1; // -1 чтобы не считать сам узел
    }

    /**
     * Проверяет, может ли узел быть перемещен к новому родителю
     * (проверяет что не создается циклическая зависимость)
     */
    @Transactional(readOnly = true)
    public boolean canMoveTo(TreeNode nodeToMove, TreeNode newParent) {
        if (nodeToMove == null) return false;
        if (newParent == null) return true; // Можно перемещать в корень

        // Нельзя переместить узел в самого себя или в своих потомков
        if (nodeToMove.getId().equals(newParent.getId())) return false;
        if (isDescendantOf(nodeToMove, newParent)) return false;

        // Проверяем что новый родитель может иметь детей
        return newParent.getCanHaveChildren();
    }

    /**
     * Перемещает узел к новому родителю
     */
    @Transactional
    public void moveTreeNode(TreeNode nodeToMove, TreeNode newParent) {
        if (!canMoveTo(nodeToMove, newParent)) {
            throw new IllegalArgumentException("Неможливо перемістити вузол до вказаного батька");
        }

        TreeNode loaded = treeNodeRepository.findById(nodeToMove.getId()).orElse(null);
        if (loaded != null) {
            loaded.setParent(newParent);
            treeNodeRepository.save(loaded);
        }
    }
}
