package com.educode.educodeApi;

import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.enums.RoleScope;
import com.educode.educodeApi.models.Node;
import com.educode.educodeApi.models.Puzzle;
import com.educode.educodeApi.models.Role;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.models.TreeNodeMember;
import com.educode.educodeApi.models.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class TreeNodeResourceHierarchyControllerTest extends AbstractIntegrationTest {

    private User puzzleAuthor;
    private User nodeAdmin;
    private Puzzle testPuzzle;
    private Node parentNode;
    private Node childNode;

    @BeforeEach
    public void setupResources() {
        puzzleAuthor = setupUser("pAuthor");
        nodeAdmin = setupUser("nAdmin");

        testPuzzle = createPuzzle("Test Puzzle", puzzleAuthor, false);

        parentNode = createNode("Parent Node", null);
        childNode = createNode("Child Node", parentNode.getTreeNode());
    }

    @Test
    public void testAssignPuzzle_Success() throws Exception {
        loginUser(puzzleAuthor);
        setupMember(parentNode.getTreeNode(), puzzleAuthor, "NODE_OWNER"); // NODE_OWNER має ASSIGN_PUZZLE_TO_NODE

        mvc.perform(post("/api/tree-node/{treeNodeId}/puzzles/{puzzleId}/assign",
                        parentNode.getTreeNode().getId(), testPuzzle.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", containsString("Задачу успішно додано")));

        assertTrue(puzzleRepository.existsByTreeNodesContainingAndId(parentNode.getTreeNode(), testPuzzle.getId()));
    }

    @Test
    public void testAssignPuzzle_Success_ByAdmin() throws Exception {
        User admin = setupUser("admin", PermissionType.PUBLISH_PUZZLE);
        loginUser(admin);
        setupMember(parentNode.getTreeNode(), admin, "NODE_OWNER");

        // Адмін призначає задачу (testPuzzle), створену іншим користувачем (puzzleAuthor)
        mvc.perform(post("/api/tree-node/{treeNodeId}/puzzles/{puzzleId}/assign",
                        parentNode.getTreeNode().getId(), testPuzzle.getId()))
                .andExpect(status().isOk());
    }

    @Test
    public void testAssignPuzzle_Fail_NoPermissionInNode() throws Exception {
        loginUser(puzzleAuthor);
        // Але не даємо йому прав у вузлі

        mvc.perform(post("/api/tree-node/{treeNodeId}/puzzles/{puzzleId}/assign",
                        parentNode.getTreeNode().getId(), testPuzzle.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("не дозволено додавати задачі")));
    }

    @Test
    public void testAssignPuzzle_Fail_NotAuthorAndNotAdmin() throws Exception {
        loginUser(nodeAdmin);
        setupMember(parentNode.getTreeNode(), nodeAdmin, "NODE_OWNER");

        // Але він не автор задачі і не адмін (PUBLISH_PUZZLE)
        mvc.perform(post("/api/tree-node/{treeNodeId}/puzzles/{puzzleId}/assign",
                        parentNode.getTreeNode().getId(), testPuzzle.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("тільки свої задачі")));
    }

    @Test
    public void testAssignPuzzle_Fail_AlreadyAssigned() throws Exception {
        loginUser(puzzleAuthor);
        setupMember(parentNode.getTreeNode(), puzzleAuthor, "NODE_OWNER");

        parentNode.getTreeNode().addPuzzle(testPuzzle);
        treeNodeRepository.save(parentNode.getTreeNode());

        mvc.perform(post("/api/tree-node/{treeNodeId}/puzzles/{puzzleId}/assign",
                        parentNode.getTreeNode().getId(), testPuzzle.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("вже додана")));
    }

    @Test
    public void testGetPuzzles_Success_Direct() throws Exception {
        loginUser(nodeAdmin);
        setupMember(parentNode.getTreeNode(), nodeAdmin, "MEMBER"); // Достатньо бути учасником

        parentNode.getTreeNode().addPuzzle(testPuzzle);
        treeNodeRepository.save(parentNode.getTreeNode());

        mvc.perform(get("/api/tree-node/{treeNodeId}/puzzles", parentNode.getTreeNode().getId())
                        .param("includeInherited", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.puzzles[0].id", is(testPuzzle.getId().intValue())));
    }

    @Test
    public void testGetPuzzles_Success_Inherited() throws Exception {
        loginUser(nodeAdmin);
        setupMember(childNode.getTreeNode(), nodeAdmin, "MEMBER");

        parentNode.getTreeNode().addPuzzle(testPuzzle);
        treeNodeRepository.save(parentNode.getTreeNode());

        mvc.perform(get("/api/tree-node/{treeNodeId}/puzzles", childNode.getTreeNode().getId())
                        .param("includeInherited", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.puzzles[0].id", is(testPuzzle.getId().intValue())));
    }

    @Test
    public void testGetPuzzles_Success_NoInheritance() throws Exception {
        loginUser(nodeAdmin);
        setupMember(childNode.getTreeNode(), nodeAdmin, "MEMBER");

        parentNode.getTreeNode().addPuzzle(testPuzzle);
        treeNodeRepository.save(parentNode.getTreeNode());

        mvc.perform(get("/api/tree-node/{treeNodeId}/puzzles", childNode.getTreeNode().getId())
                        .param("includeInherited", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(0)));
    }

    @Test
    public void testMoveNode_Success_ToRoot() throws Exception {
        loginUser(nodeAdmin);
        Long childId = childNode.getTreeNode().getId();
        setupMember(childNode.getTreeNode(), nodeAdmin, "NODE_OWNER");

        mvc.perform(put("/api/tree-node/{id}/move", childId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newParentId").hasJsonPath())
                .andExpect(jsonPath("$.newParentId").value(org.hamcrest.Matchers.nullValue()));

        entityManager.flush();
        entityManager.clear();
        org.junit.jupiter.api.Assertions.assertNull(treeNodeRepository.findById(childId).orElseThrow().getParentId());
    }

    @Test
    public void testMoveNode_Fail_UnknownParent() throws Exception {
        loginUser(nodeAdmin);
        setupMember(childNode.getTreeNode(), nodeAdmin, "NODE_OWNER");
        Long childId = childNode.getTreeNode().getId();

        mvc.perform(put("/api/tree-node/{id}/move", childId).param("newParentId", Long.toString(Long.MAX_VALUE)))
                .andExpect(status().isNotFound());

        assertEquals(parentNode.getTreeNode().getId(), treeNodeRepository.findById(childId).orElseThrow().getParentId());
    }

    @Test
    public void testMoveNode_Success() throws Exception {
        loginUser(nodeAdmin);
        setupMember(childNode.getTreeNode(), nodeAdmin, "NODE_OWNER");

        Node newParent = createNode("New Parent", null);
        setupMember(newParent.getTreeNode(), nodeAdmin, "NODE_OWNER");

        mvc.perform(put("/api/tree-node/{treeNodeId}/move", childNode.getTreeNode().getId())
                        .param("newParentId", newParent.getTreeNode().getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newParentId", is(newParent.getTreeNode().getId().intValue())));

        TreeNode updatedChild = treeNodeRepository.findById(childNode.getTreeNode().getId()).get();
        assertEquals(newParent.getTreeNode().getId(), updatedChild.getParent().getId());
    }

    @Test
    public void testMoveGroup_Success_GroupPermission() throws Exception {
        loginUser(nodeAdmin);
        var group = createGroup("Group to move", parentNode.getTreeNode());
        Node destination = createNode("Destination", null);
        var groupMover = roleRepository.save(new Role("TEST_GROUP_MOVER", "Group mover",
                Set.of(PermissionType.CREATE_GROUPS, PermissionType.MOVE_GROUPS), 1L, RoleScope.NODE));
        memberRepository.save(new TreeNodeMember(nodeAdmin, parentNode.getTreeNode(), Set.of(groupMover)));
        memberRepository.save(new TreeNodeMember(nodeAdmin, destination.getTreeNode(), Set.of(groupMover)));

        mvc.perform(put("/api/tree-node/{treeNodeId}/move", group.getTreeNode().getId())
                        .param("newParentId", destination.getTreeNode().getId().toString()))
                .andExpect(status().isOk());
        mvc.perform(put("/api/tree-node/{treeNodeId}/move", childNode.getTreeNode().getId())
                        .param("newParentId", destination.getTreeNode().getId().toString()))
                .andExpect(status().isForbidden());

        entityManager.flush();
        entityManager.clear();
        assertEquals(destination.getTreeNode().getId(),
                treeNodeRepository.findById(group.getTreeNode().getId()).orElseThrow().getParentId());
        assertEquals(parentNode.getTreeNode().getId(),
                treeNodeRepository.findById(childNode.getTreeNode().getId()).orElseThrow().getParentId());
    }

    @Test
    public void testMoveNode_Fail_Cycle() throws Exception {
        loginUser(nodeAdmin);
        setupMember(parentNode.getTreeNode(), nodeAdmin, "NODE_OWNER");
        setupMember(childNode.getTreeNode(), nodeAdmin, "NODE_OWNER");

        mvc.perform(put("/api/tree-node/{treeNodeId}/move", parentNode.getTreeNode().getId())
                        .param("newParentId", childNode.getTreeNode().getId().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Неможливо перемістити")));
    }

    @Test
    public void testMoveNode_Fail_NoPermissionToMove() throws Exception {
        loginUser(nodeAdmin);
        // Даємо права "STUDENT" (недостатньо)
        setupMember(childNode.getTreeNode(), nodeAdmin, "STUDENT");

        Node newParent = createNode("New Parent", null);
        setupMember(newParent.getTreeNode(), nodeAdmin, "NODE_OWNER");

        mvc.perform(put("/api/tree-node/{treeNodeId}/move", childNode.getTreeNode().getId())
                        .param("newParentId", newParent.getTreeNode().getId().toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("не дозволено переміщувати")));
    }

    @Test
    public void testMoveNode_Fail_NoPermissionInTarget() throws Exception {
        loginUser(nodeAdmin);
        setupMember(childNode.getTreeNode(), nodeAdmin, "NODE_OWNER");

        Node newParent = createNode("New Parent", null);
        // Прав на додавання в newParent немає (setupMember не викликаємо)

        mvc.perform(put("/api/tree-node/{treeNodeId}/move", childNode.getTreeNode().getId())
                        .param("newParentId", newParent.getTreeNode().getId().toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("не дозволено додавати вузли")));
    }

    @Test
    public void testAssignPuzzle_Success_ByAdminNonAuthor() throws Exception {
        User admin = setupUser("admin", PermissionType.PUBLISH_PUZZLE);
        loginUser(admin);
        setupMember(parentNode.getTreeNode(), admin, "NODE_OWNER"); // NODE_OWNER має ASSIGN_PUZZLE_TO_NODE

        // (testPuzzle створено 'puzzleAuthor' у @BeforeEach)

        mvc.perform(post("/api/tree-node/{treeNodeId}/puzzles/{puzzleId}/assign",
                        parentNode.getTreeNode().getId(), testPuzzle.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", containsString("Задачу успішно додано")));
    }
}
