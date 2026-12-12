package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.node.NodeUpdateDTO;
import com.educode.educodeApi.enums.TreeNodeType;
import com.educode.educodeApi.exceptions.NotFoundError;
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

    @Transactional
    public Node createNode(String title, String description, TreeNode parent) {
        TreeNode treeNode = treeNodeService.createTreeNode(parent, TreeNodeType.NODE, true);

        Node node = new Node(title, description, treeNode);
        return nodeRepository.save(node);
    }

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

    @Transactional
    public void updateNode(Long id, NodeUpdateDTO update, boolean changeParent, TreeNode newParent) {
        Node current = nodeRepository.findById(id).orElseThrow(NotFoundError::new);
        if (changeParent) {
            treeNodeService.changeParent(current.getTreeNode(), newParent);
        }
        current.setTitle(update.title());
        current.setDescription(update.description());
    }

    /**
     * Видаляє Node (також видаляється пов'язаний TreeNode через cascade)
     */
    @Transactional
    public void delete(Node node) {
        if (node != null) {
            nodeRepository.delete(node);
        }
    }

    @Transactional(readOnly = true)
    public List<Node> findAllByTreeNode_ParentIsNull(Set<NodeInclude> includes) {
        var entities = nodeRepository.findAllByTreeNode_ParentIsNull();
        getLazyInitializerService().initializeAll(entities, includes);
        return entities;
    }
}
