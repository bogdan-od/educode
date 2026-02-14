package com.educode.educodeApi.services;

import com.educode.educodeApi.models.Group;
import com.educode.educodeApi.models.Node;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.repositories.GroupRepository;
import com.educode.educodeApi.repositories.NodeRepository;
import com.educode.educodeApi.repositories.TreeNodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Сервис для поиска и фильтрации узлов
 */
@Service
public class TreeNodeSearchService {
    private final TreeNodeRepository treeNodeRepository;
    private final NodeRepository nodeRepository;
    private final GroupRepository groupRepository;
    private final TreeNodeHierarchyService hierarchyService;
    private final TreeNodeService treeNodeService;

    public TreeNodeSearchService(TreeNodeRepository treeNodeRepository,
                                 NodeRepository nodeRepository,
                                 GroupRepository groupRepository,
                                 TreeNodeHierarchyService hierarchyService,
                                 TreeNodeService treeNodeService) {
        this.treeNodeRepository = treeNodeRepository;
        this.nodeRepository = nodeRepository;
        this.groupRepository = groupRepository;
        this.hierarchyService = hierarchyService;
        this.treeNodeService = treeNodeService;
    }

    /**
     * Поиск Node по названию
     */
    @Transactional(readOnly = true)
    public List<Node> searchNodesByTitle(String query) {
        return nodeRepository.findAll().stream()
                .filter(n -> n.getTitle() != null &&
                        n.getTitle().toLowerCase().contains(query.toLowerCase()))
                .collect(Collectors.toList());
    }

    /**
     * Поиск Group по названию
     */
    @Transactional(readOnly = true)
    public List<Group> searchGroupsByTitle(String query) {
        return groupRepository.findAll().stream()
                .filter(g -> g.getTitle() != null &&
                        g.getTitle().toLowerCase().contains(query.toLowerCase()))
                .collect(Collectors.toList());
    }

    /**
     * Находит все узлы, где пользователь является участником
     */
    @Transactional(readOnly = true)
    public List<TreeNode> findUserNodes(User user) {
        List<TreeNode> allNodes = treeNodeRepository.findAll();
        return allNodes.stream()
                .filter(tn -> treeNodeService.isMember(tn, user))
                .collect(Collectors.toList());
    }

    /**
     * Находит все узлы определенной глубины
     */
    @Transactional(readOnly = true)
    public List<TreeNode> findNodesByDepth(int depth) {
        return treeNodeRepository.findAll().stream()
                .filter(tn -> hierarchyService.getLevel(tn) == depth)
                .collect(Collectors.toList());
    }

    /**
     * Находит все узлы в пределах определенной глубины от корня
     */
    @Transactional(readOnly = true)
    public List<TreeNode> findNodesWithinDepth(TreeNode root, int maxDepth) {
        List<TreeNode> result = new ArrayList<>();
        findNodesWithinDepthRecursive(root, maxDepth, 0, result);
        return result;
    }

    private void findNodesWithinDepthRecursive(TreeNode node, int maxDepth,
                                               int currentDepth, List<TreeNode> result) {
        if (node == null || currentDepth > maxDepth) return;

        result.add(node);

        if (currentDepth < maxDepth && node.getChildren() != null) {
            for (TreeNode child : node.getChildren()) {
                findNodesWithinDepthRecursive(child, maxDepth, currentDepth + 1, result);
            }
        }
    }
}
