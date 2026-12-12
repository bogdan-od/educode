package com.educode.educodeApi.services;

import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.enums.TreeNodeType;
import com.educode.educodeApi.exceptions.BadRequestError;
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

    @Transactional(readOnly = true)
    public boolean hasPermission(Supplier<TreeNode> treeNode, User user, PermissionType permissionType) {
        return hasPermission(treeNode.get(), user, permissionType);
    }

    @Transactional(readOnly = true)
    public boolean hasPermission(TreeNode treeNode, User user, PermissionType permissionType) {
        if (treeNode == null || user == null || user.getId() == null || permissionType == null) {
            return false;
        }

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

    @Transactional(readOnly = true)
    public long checkAssignableRoles(TreeNode treeNode, User actor, Set<Role> roles) {
        long maxPriority = getMaxRolePriorityInNodeOrAncestors(treeNode, actor);
        if (roles.stream().anyMatch(role -> role.getPriority() == null || role.getPriority() > maxPriority)) {
            throw new BadRequestError("Ви не можете призначити роль, що має пріоритет вище за ваш");
        }
        return maxPriority;
    }

    @Transactional(readOnly = true)
    public boolean hasGlobalPermission(TreeNode treeNode, User user, PermissionType permissionType) {
        if (treeNode == null && user.hasPermission(permissionType)) {
            return true;
        }

        return treeNode != null && hasPermission(treeNode, user, permissionType);
    }

    @Transactional(readOnly = true)
    public boolean isMember(Supplier<TreeNode> treeNode, User user) {
        return isMember(treeNode.get(), user);
    }

    @Transactional(readOnly = true)
    public boolean isMember(TreeNode treeNode, User user) {
        if (treeNode == null || user == null || user.getId() == null) {
            return false;
        }
        return treeNodeRepository.isMemberOfNodeOrAncestors(treeNode.getId(), user.getId()) != 0;
    }

    @Transactional(readOnly = true)
    public boolean hasResource(TreeNode treeNode, Puzzle puzzle) {
        if (treeNode == null || puzzle == null || puzzle.getId() == null) {
            return false;
        }
        return treeNodeRepository.hasResourceInNodeOrAncestors(treeNode.getId(), puzzle.getId()) != 0;
    }

    @Transactional(readOnly = true)
    public boolean isDescendantOf(TreeNode potentialAncestor, TreeNode potentialDescendant) {
        if (potentialAncestor == null || potentialDescendant == null) return false;
        Long ancestorId = potentialAncestor.getId();
        Long currentId = potentialDescendant.getId();
        if (ancestorId == null || currentId == null) return false;
        if (Objects.equals(ancestorId, currentId)) return true;

        Set<Long> visited = new HashSet<>();
        TreeNode current = treeNodeRepository.findById(currentId).orElse(null);
        while (current != null && current.getParentId() != null && visited.add(current.getId())) {
            if (Objects.equals(current.getParentId(), ancestorId)) return true;
            current = treeNodeRepository.findById(current.getParentId()).orElse(null);
        }
        return false;
    }

    @Transactional
    public void changeParent(TreeNode treeNode, TreeNode newParent) {
        TreeNode current = treeNodeRepository.lockById(treeNode.getId()).orElseThrow(NotFoundError::new);
        TreeNode parent = newParent == null ? null
                : treeNodeRepository.lockById(newParent.getId()).orElseThrow(NotFoundError::new);
        if (parent != null && !Boolean.TRUE.equals(parent.getCanHaveChildren())) {
            throw new BadRequestError("Неможливо перемістити вузол до вказаного батька");
        }
        Set<Long> visited = new HashSet<>();
        visited.add(current.getId());
        for (TreeNode ancestor = parent; ancestor != null;) {
            if (!visited.add(ancestor.getId())) {
                throw new BadRequestError("Неможливо перемістити вузол до вказаного батька");
            }
            Long parentId = ancestor.getParentId();
            ancestor = parentId == null ? null
                    : treeNodeRepository.lockById(parentId).orElseThrow(NotFoundError::new);
        }
        current.setParent(parent);
    }

    @Transactional(readOnly = true)
    public boolean hasChildren(TreeNode treeNode) {
        if (treeNode == null) return false;
        return treeNodeRepository.existsByParent(treeNode);
    }

    @Transactional(readOnly = true)
    public List<TreeNode> getAllDescendants(TreeNode treeNode) {
        if (treeNode == null) return List.of();

        List<TreeNode> result = new ArrayList<>();
        result.add(treeNode);

        // Явно завантажуємо дітей, якщо вони lazy
        TreeNode loadedNode = treeNodeRepository.findByIdWithChildren(treeNode.getId()).orElse(null);
        if (loadedNode == null) return result;

        if (loadedNode.getChildren() != null) {
            for (TreeNode child : loadedNode.getChildren()) {
                result.addAll(getAllDescendants(child));
            }
        }

        return result;
    }

    @Transactional(readOnly = true)
    public Page<Long> getAllAccessiblePuzzlesIds(TreeNode treeNode, Pageable pageable) {
        if (treeNode == null) return Page.empty();
        Page<Long> ids = treeNodeRepository.findAllAccessiblePuzzles(treeNode.getId(), pageable);
        return ids;
    }

    @Transactional
    public TreeNode createTreeNode(TreeNode parent, Boolean canHaveChildren) {
        TreeNode treeNode = new TreeNode(parent, canHaveChildren);
        return treeNodeRepository.save(treeNode);
    }

    @Transactional
    public TreeNode createTreeNode(TreeNode parent, TreeNodeType type, Boolean canHaveChildren) {
        TreeNode treeNode = new TreeNode(parent, canHaveChildren, type);
        return treeNodeRepository.save(treeNode);
    }

    @Transactional
    public void deleteTreeNode(TreeNode treeNode) {
        if (treeNode != null) {
            treeNodeRepository.delete(treeNode);
        }
    }

    @Transactional(readOnly = true)
    public TreeNode findById(Long id) {
        return id != null ? treeNodeRepository.findById(id).orElse(null) : null;
    }

    @Transactional
    public TreeNode save(TreeNode treeNode) {
        return treeNodeRepository.save(treeNode);
    }

    @Transactional(readOnly = true)
    public List<TreeNode> getPath(TreeNode treeNode) {
        List<Long> breadcrumbIds = treeNodeRepository.getBreadcrumbIds(treeNode.getId());
        List<TreeNode> nodes = treeNodeRepository.findAllById(breadcrumbIds);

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
