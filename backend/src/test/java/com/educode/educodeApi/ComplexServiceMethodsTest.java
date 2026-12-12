package com.educode.educodeApi;

import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.enums.TreeNodeType;
import com.educode.educodeApi.models.*;
import com.educode.educodeApi.repositories.*;
import com.educode.educodeApi.services.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тести для складної сервісної логіки, особливо для успадкування.
 * Використовує @SpringBootTest для доступу до репозиторіїв і реальної БД (H2),
 * але не використовує MockMvc.
 */
@SpringBootTest
@Transactional
@ActiveProfiles("test")
public class ComplexServiceMethodsTest {

    @Autowired
    private UserService userService; // Використовуємо реальний (або мок) з Abstract

    @Autowired
    private RoleService roleService;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private NodeRepository nodeRepository;

    @Autowired
    private TreeNodeRepository treeNodeRepository;

    @Autowired
    private TreeNodeMemberRepository memberRepository;

    @Autowired
    private TreeNodeService treeNodeService;

    @Autowired
    private TreeNodePermissionService permissionService;

    @Autowired
    private TreeNodeHierarchyService hierarchyService;

    @Autowired
    private UserRepository userRepository;

    private User user;
    private Node root, child, grandChild;
    private Role nodeRoleView, nodeRoleEdit, childRoleManage;

    @BeforeEach
    void setUp() {
        roleService.initializeDefaultRoles();

        user = new User("testUser", "test@user.com", "Test User", "pass");
        user = userRepository.save(user);

        nodeRoleView = roleRepository.save(new Role("TEST_VIEW", "View", Set.of(PermissionType.VIEW_NODE_MEMBERS), 10L, com.educode.educodeApi.enums.RoleScope.NODE));
        nodeRoleEdit = roleRepository.save(new Role("TEST_EDIT", "Edit", Set.of(PermissionType.EDIT_NODES), 20L, com.educode.educodeApi.enums.RoleScope.NODE));
        childRoleManage = roleRepository.save(new Role("TEST_MANAGE", "Manage", Set.of(PermissionType.INVITE_USERS), 30L, com.educode.educodeApi.enums.RoleScope.NODE));

        TreeNode rootTn = treeNodeService.createTreeNode(null, TreeNodeType.NODE, true);
        root = nodeRepository.save(new Node("Root", "Desc", rootTn));

        TreeNode childTn = treeNodeService.createTreeNode(rootTn, TreeNodeType.NODE, true);
        child = nodeRepository.save(new Node("Child", "Desc", childTn));

        TreeNode grandChildTn = treeNodeService.createTreeNode(childTn, TreeNodeType.NODE, true);
        grandChild = nodeRepository.save(new Node("GrandChild", "Desc", grandChildTn));
    }

    @Test
    void testHasPermission_Direct() {
        memberRepository.save(new TreeNodeMember(user, child.getTreeNode(), Set.of(nodeRoleEdit)));

        assertTrue(treeNodeService.hasPermission(child.getTreeNode(), user, PermissionType.EDIT_NODES));
    }

    @Test
    void testHasPermission_Inherited() {
        memberRepository.save(new TreeNodeMember(user, root.getTreeNode(), Set.of(nodeRoleView)));

        assertTrue(treeNodeService.hasPermission(child.getTreeNode(), user, PermissionType.VIEW_NODE_MEMBERS));
        assertTrue(treeNodeService.hasPermission(grandChild.getTreeNode(), user, PermissionType.VIEW_NODE_MEMBERS));
    }

    @Test
    void testHasPermission_Fail_NoPermission() {
        assertFalse(treeNodeService.hasPermission(grandChild.getTreeNode(), user, PermissionType.EDIT_NODES));
    }

    @Test
    void testHasPermission_Fail_PermissionDoesNotFlowUp() {
        memberRepository.save(new TreeNodeMember(user, grandChild.getTreeNode(), Set.of(nodeRoleEdit)));

        assertFalse(treeNodeService.hasPermission(child.getTreeNode(), user, PermissionType.EDIT_NODES));
    }

    @Test
    void testGetAllEffectivePermissions_Combined() {
        memberRepository.save(new TreeNodeMember(user, root.getTreeNode(), Set.of(nodeRoleView)));
        memberRepository.save(new TreeNodeMember(user, child.getTreeNode(), Set.of(nodeRoleEdit)));
        memberRepository.save(new TreeNodeMember(user, grandChild.getTreeNode(), Set.of(childRoleManage)));

        Set<PermissionType> permissions = permissionService.getAllEffectivePermissions(grandChild.getTreeNode(), user);

        assertTrue(permissions.contains(PermissionType.VIEW_NODE_MEMBERS)); // Від root
        assertTrue(permissions.contains(PermissionType.EDIT_NODES)); // Від child
        assertTrue(permissions.contains(PermissionType.INVITE_USERS)); // Від grandChild
        assertEquals(3, permissions.size());
    }

    @Test
    void testGetAllEffectivePermissions_OnlyRoot() {
        memberRepository.save(new TreeNodeMember(user, root.getTreeNode(), Set.of(nodeRoleView)));

        Set<PermissionType> permissions = permissionService.getAllEffectivePermissions(grandChild.getTreeNode(), user);

        assertTrue(permissions.contains(PermissionType.VIEW_NODE_MEMBERS));
        assertEquals(1, permissions.size());
    }

    @Test
    void testCanMoveTo_Success() {
        Node otherRoot = createNode("Other Root", null);
        // newParent (otherRoot) може мати дітей (getCanHaveChildren=true)
        assertTrue(hierarchyService.canMoveTo(child.getTreeNode(), otherRoot.getTreeNode()));
    }

    @Test
    void testCanMoveTo_Fail_MoveToSelf() {
        assertFalse(hierarchyService.canMoveTo(child.getTreeNode(), child.getTreeNode()));
    }

    @Test
    void testCanMoveTo_Fail_MoveToDescendant() {
        assertFalse(hierarchyService.canMoveTo(root.getTreeNode(), grandChild.getTreeNode()));
    }

    @Test
    void testCanMoveTo_Fail_TargetCannotHaveChildren() {
        // Створюємо Group (у її TreeNode canHaveChildren=false)
        TreeNode groupTn = treeNodeService.createTreeNode(null, TreeNodeType.GROUP, false);

        assertFalse(hierarchyService.canMoveTo(child.getTreeNode(), groupTn));
    }

    protected Node createNode(String title, TreeNode parent) {
        TreeNode treeNode = treeNodeService.createTreeNode(parent, TreeNodeType.NODE, true);
        Node node = new Node(title, "Description for " + title, treeNode);
        return nodeRepository.save(node);
    }
}
