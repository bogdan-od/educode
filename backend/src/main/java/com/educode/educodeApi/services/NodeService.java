package com.educode.educodeApi.services;

import com.educode.educodeApi.enums.TreeNodeType;
import com.educode.educodeApi.lazyinit.NodeInclude;
import com.educode.educodeApi.models.Node;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.repositories.NodeRepository;
import com.educode.educodeApi.services.base.BaseEntityService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Сервис для работы с Node - содержит только специфичную для Node логику
 */
@Service
public class NodeService implements BaseEntityService<Node, Long> {
    private final NodeRepository nodeRepository;
    private final TreeNodeService treeNodeService;
    private final LazyInitializerService lazyInitializerService;

    public NodeService(NodeRepository nodeRepository,
                       TreeNodeService treeNodeService,
                       LazyInitializerService lazyInitializerService) {
        this.nodeRepository = nodeRepository;
        this.treeNodeService = treeNodeService;
        this.lazyInitializerService = lazyInitializerService;
    }

    @Override
    public JpaRepository<Node, Long> getRepository() {
        return nodeRepository;
    }

    @Override
    public LazyInitializerService getLazyInitializerService() {
        return lazyInitializerService;
    }

    /**
     * Создает новый Node с TreeNode
     */
    @Transactional
    public Node createNode(String title, String description, TreeNode parent) {
        // Создаем TreeNode (узлы могут иметь детей)
        TreeNode treeNode = treeNodeService.createTreeNode(parent, TreeNodeType.NODE, true);

        // Создаем Node
        Node node = new Node(title, description, treeNode);
        return nodeRepository.save(node);
    }

    /**
     * Находит Node по TreeNode
     */
    @Transactional(readOnly = true)
    public Node findByTreeNode(TreeNode treeNode) {
        if (treeNode == null) return null;
        return nodeRepository.findByTreeNode(treeNode);
    }

    @Transactional(readOnly = true)
    public Node findByTreeNodeId(Long treeNodeId, Set<NodeInclude> nodeIncludes) {
        if (treeNodeId == null) return null;
        var node = nodeRepository.findByTreeNodeId(treeNodeId);
        lazyInitializerService.initialize(node, nodeIncludes);
        return node;
    }

    /**
     * Обновляет Node
     */
    @Transactional
    public Node update(Node node) {
        return nodeRepository.save(node);
    }

    /**
     * Удаляет Node (также удалится связанный TreeNode через cascade)
     */
    @Transactional
    public void delete(Node node) {
        if (node != null) {
            nodeRepository.delete(node);
        }
    }

    /**
     * Переносит Node к другому родителю
     */
    @Transactional
    public void moveNode(Node node, TreeNode newParent) {
        if (node == null || node.getTreeNode() == null) return;

        TreeNode treeNode = node.getTreeNode();
        treeNode.setParent(newParent);
        treeNodeService.save(treeNode);
    }

    @Transactional(readOnly = true)
    public List<Node> findAllByTreeNode_ParentIsNull(Set<NodeInclude> includes) {
        var entities = nodeRepository.findAllByTreeNode_ParentIsNull();
        getLazyInitializerService().initializeAll(entities, includes);
        return entities;
    }
}
