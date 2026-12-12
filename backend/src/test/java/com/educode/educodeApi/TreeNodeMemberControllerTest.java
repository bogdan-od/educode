package com.educode.educodeApi;

import com.educode.educodeApi.DTO.treenode.AddMemberDTO;
import com.educode.educodeApi.DTO.treenode.UpdateMemberRolesDTO;
import com.educode.educodeApi.models.Node;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.models.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class TreeNodeMemberControllerTest extends AbstractIntegrationTest {

    private User adminUser;
    private User targetUser;
    private Node testNode;

    @BeforeEach
    public void setupMembers() {
        adminUser = setupUser("admin");
        targetUser = setupUser("target");

        Node parent = createNode("Parent Node", null);
        setupMember(parent.getTreeNode(), targetUser, "STUDENT");
        testNode = createNode("Test Node", parent.getTreeNode());
    }

    @Test
    public void testAddMember_Success() throws Exception {
        loginUser(adminUser);
        setupMember(testNode.getTreeNode(), adminUser, "NODE_OWNER");

        AddMemberDTO dto = new AddMemberDTO(targetUser.getId(), Set.of("STUDENT"), false);

        mvc.perform(post("/api/tree-node/{treeNodeId}/members/add", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("Користувача успішно додано")));

        assertTrue(memberRepository.existsByUserAndTreeNode(targetUser, testNode.getTreeNode()));
    }

    @Test
    public void testAddMember_Fail_Unauthenticated() throws Exception {
        AddMemberDTO dto = new AddMemberDTO(targetUser.getId(), Set.of("STUDENT"), false);

        mvc.perform(post("/api/tree-node/{treeNodeId}/members/add", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void testAddMember_Fail_NoPermission() throws Exception {
        loginUser(adminUser);
        setupMember(testNode.getTreeNode(), adminUser, "STUDENT");

        AddMemberDTO dto = new AddMemberDTO(targetUser.getId(), Set.of("STUDENT"), false);

        mvc.perform(post("/api/tree-node/{treeNodeId}/members/add", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("не дозволено додавати користувачів")));
    }

    @Test
    public void testAddMember_Fail_AlreadyMember() throws Exception {
        loginUser(adminUser);
        setupMember(testNode.getTreeNode(), adminUser, "NODE_OWNER");

        // targetUser вже є учасником
        setupMember(testNode.getTreeNode(), targetUser, "STUDENT");

        AddMemberDTO dto = new AddMemberDTO(targetUser.getId(), Set.of("STUDENT"), false);

        mvc.perform(post("/api/tree-node/{treeNodeId}/members/add", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("вже є учасником")));
    }

    @Test
    public void testAddMember_Fail_UserNotFound() throws Exception {
        loginUser(adminUser);
        setupMember(testNode.getTreeNode(), adminUser, "NODE_OWNER");

        AddMemberDTO dto = new AddMemberDTO(9999L, Set.of("STUDENT"), false); // Неіснуючий ID

        // (userService.findById(9999L) поверне null, бо не був замокований)
        mvc.perform(post("/api/tree-node/{treeNodeId}/members/add", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest()) // 400
                .andExpect(jsonPath("$.error", containsString("Не знайдено користувача")));
    }

    @Test
    public void testRemoveMember_Success() throws Exception {
        loginUser(adminUser);
        setupMember(testNode.getTreeNode(), adminUser, "NODE_OWNER");
        setupMember(testNode.getTreeNode(), targetUser, "STUDENT");

        assertTrue(memberRepository.existsByUserAndTreeNode(targetUser, testNode.getTreeNode()));

        mvc.perform(delete("/api/tree-node/{treeNodeId}/members/{userId}",
                        testNode.getTreeNode().getId(), targetUser.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("Користувача успішно видалено з вузла")));

        assertFalse(memberRepository.existsByUserAndTreeNode(targetUser, testNode.getTreeNode()));
    }

    @Test
    public void testRemoveMember_Fail_NoPermission() throws Exception {
        loginUser(adminUser);
        // Даємо права "STUDENT" (недостатньо для видалення)
        setupMember(testNode.getTreeNode(), adminUser, "STUDENT");
        setupMember(testNode.getTreeNode(), targetUser, "STUDENT");

        mvc.perform(delete("/api/tree-node/{treeNodeId}/members/{userId}",
                        testNode.getTreeNode().getId(), targetUser.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("не дозволено видаляти")));
    }

    @Test
    public void testRemoveMember_Fail_LastOwner() throws Exception {
        loginUser(adminUser);
        // adminUser - єдиний власник
        setupMember(testNode.getTreeNode(), adminUser, "NODE_OWNER");

        assertEquals(1, memberRepository.countMembersWithRole(testNode.getTreeNode().getId(), "NODE_OWNER"));

        mvc.perform(delete("/api/tree-node/{treeNodeId}/members/{userId}",
                        testNode.getTreeNode().getId(), adminUser.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("останнього адміністратора")));
    }

    @Test
    public void testRemoveMember_Success_RemoveSelfAsNonLastOwner() throws Exception {
        loginUser(adminUser);
        setupMember(testNode.getTreeNode(), adminUser, "NODE_OWNER");

        User otherOwner = setupUser("other");
        setupMember(testNode.getTreeNode(), otherOwner, "NODE_OWNER");

        assertEquals(2, memberRepository.countMembersWithRole(testNode.getTreeNode().getId(), "NODE_OWNER"));

        mvc.perform(delete("/api/tree-node/{treeNodeId}/members/{userId}",
                        testNode.getTreeNode().getId(), adminUser.getId()))
                .andExpect(status().isOk());

        assertEquals(1, memberRepository.countMembersWithRole(testNode.getTreeNode().getId(), "NODE_OWNER"));
    }

    @Test
    public void testUpdateMemberRoles_Success() throws Exception {
        loginUser(adminUser);
        setupMember(testNode.getTreeNode(), adminUser, "NODE_OWNER");
        setupMember(testNode.getTreeNode(), targetUser, "STUDENT");

        UpdateMemberRolesDTO dto = new UpdateMemberRolesDTO(Set.of("TEACHER"));

        mvc.perform(put("/api/tree-node/{treeNodeId}/members/{userId}/roles",
                        testNode.getTreeNode().getId(), targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", hasItem("TEACHER")));

        var member = memberRepository.findByUserAndTreeNode(targetUser, testNode.getTreeNode());
        assertTrue(member.hasRole("TEACHER"));
        assertFalse(member.hasRole("STUDENT"));
    }

    @Test
    public void testUpdateMemberRoles_Fail_HighPriority() throws Exception {
        loginUser(adminUser);
        setupMember(testNode.getTreeNode(), adminUser, "NODE_OWNER");
        setupMember(testNode.getTreeNode(), targetUser, "STUDENT");

        UpdateMemberRolesDTO dto = new UpdateMemberRolesDTO(Set.of("ADMIN"));

        mvc.perform(put("/api/tree-node/{treeNodeId}/members/{userId}/roles",
                        testNode.getTreeNode().getId(), targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("пріоритет вище")));
    }

    @Test
    public void testUpdateMemberRoles_Success_HighPriorityAncestor() throws Exception {
        loginUser(adminUser);
        TreeNode childNode = createNode("Child Node", testNode.getTreeNode()).getTreeNode();
        setupMember(testNode.getTreeNode(), adminUser, "NODE_OWNER");
        setupMember(childNode, targetUser, "STUDENT");

        UpdateMemberRolesDTO dto = new UpdateMemberRolesDTO(Set.of("NODE_OWNER"));

        mvc.perform(put("/api/tree-node/{treeNodeId}/members/{userId}/roles",
                        childNode.getId(), targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk());

        var member = memberRepository.findByUserAndTreeNode(targetUser, childNode);
        assertTrue(member.hasRole("NODE_OWNER"));
        assertFalse(member.hasRole("STUDENT"));
    }

    @Test
    public void testUpdateMemberRoles_Fail_NoPermission() throws Exception {
        loginUser(adminUser);
        setupMember(testNode.getTreeNode(), adminUser, "STUDENT");
        setupMember(testNode.getTreeNode(), targetUser, "STUDENT");

        UpdateMemberRolesDTO dto = new UpdateMemberRolesDTO(Set.of("TEACHER"));

        mvc.perform(put("/api/tree-node/{treeNodeId}/members/{userId}/roles",
                        testNode.getTreeNode().getId(), targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("не дозволено змінювати ролі")));
    }

    @Test
    public void testUpdateMemberRoles_Fail_RemoveLastOwnerRole() throws Exception {
        loginUser(adminUser);
        // adminUser - єдиний власник
        setupMember(testNode.getTreeNode(), adminUser, "NODE_OWNER");

        UpdateMemberRolesDTO dto = new UpdateMemberRolesDTO(Set.of("STUDENT"));

        mvc.perform(put("/api/tree-node/{treeNodeId}/members/{userId}/roles",
                        testNode.getTreeNode().getId(), adminUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("останнього адміністратора")));
    }
}
