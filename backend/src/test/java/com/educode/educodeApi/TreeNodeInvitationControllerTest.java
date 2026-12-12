package com.educode.educodeApi;

import com.educode.educodeApi.DTO.treenode.invitation.InvitationCreateDTO;
import com.educode.educodeApi.DTO.treenode.invitation.InvitationUpdateDTO;
import com.educode.educodeApi.enums.InvitationType;
import com.educode.educodeApi.models.Node;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.models.TreeNodeInvitation;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.repositories.TreeNodeInvitationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class TreeNodeInvitationControllerTest extends AbstractIntegrationTest {

    @Autowired
    private TreeNodeInvitationRepository invitationRepository;

    private User owner;
    private User student1;
    private User student2;
    private User otherNodeUser;
    private Node testNode;
    private Node otherNode;

    @BeforeEach
    public void setupInvitations() {
        invitationRepository.deleteAll();

        owner = setupUser("inv_owner");
        student1 = setupUser("inv_student1");
        student2 = setupUser("inv_student2");
        otherNodeUser = setupUser("inv_othernode_user");

        testNode = createNode("Invitation Node", null);
        otherNode = createNode("Other Node", null);

        // Власник має права на INVITE_USERS
        setupMember(testNode.getTreeNode(), owner, "NODE_OWNER");
        // student2 - звичайний учасник без прав
        setupMember(testNode.getTreeNode(), student2, "STUDENT");
        // otherNodeUser - учасник іншого вузла
        setupMember(otherNode.getTreeNode(), otherNodeUser, "STUDENT");
    }

    @Test
    public void testUpdateInvitation_Fail_OtherNode() throws Exception {
        loginUser(owner);
        TreeNodeInvitation invitation = createInvite(InvitationType.PUBLIC, null, null);
        Long otherTreeNodeId = otherNode.getTreeNode().getId();
        String path = "/api/tree-node/{treeNodeId}/invitations/{invitationId}";

        mvc.perform(put(path, otherTreeNodeId, invitation.getId())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete(path, otherTreeNodeId, invitation.getId()))
                .andExpect(status().isNotFound());

        assertTrue(invitationRepository.findById(invitation.getId()).orElseThrow().getActive());
    }

    @Test
    public void testCreateInvitation_Success_Public() throws Exception {
        loginUser(owner);

        InvitationCreateDTO dto = new InvitationCreateDTO(
                Set.of("STUDENT"),
                null, // Вічне
                InvitationType.PUBLIC,
                null,
                Collections.emptySet(), true
        );

        mvc.perform(post("/api/tree-node/{treeNodeId}/invitations", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.code").exists())
                .andExpect(jsonPath("$.invitationType", is("Публічне")))
                .andExpect(jsonPath("$.expiresAt", is(nullValue())));

        assertEquals(1, invitationRepository.count());
    }

    @Test
    public void testCreateInvitation_Success_SingleUse() throws Exception {
        loginUser(owner);

        InvitationCreateDTO dto = new InvitationCreateDTO(
                Set.of("STUDENT"),
                LocalDateTime.now().plusDays(1),
                InvitationType.SINGLE_USE,
                null,
                Set.of(student1.getId()), true // Для student1
        );

        mvc.perform(post("/api/tree-node/{treeNodeId}/invitations", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitationType", is("Для одного користувача")))
                .andExpect(jsonPath("$.userCount", is(1)));
    }

    @Test
    public void testCreateInvitation_Success_NodeBased() throws Exception {
        loginUser(owner);

        InvitationCreateDTO dto = new InvitationCreateDTO(
                Set.of("STUDENT"),
                null,
                InvitationType.NODE_BASED,
                otherNode.getTreeNode().getId(), // Лише для учасників otherNode
                Collections.emptySet(), true
        );

        mvc.perform(post("/api/tree-node/{treeNodeId}/invitations", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitationType", is("Для учасників вузла")))
                .andExpect(jsonPath("$.invitationTypeKey", is("NODE_BASED")))
                .andExpect(jsonPath("$.allowedTreeNodeId", is(otherNode.getTreeNode().getId().intValue())));
    }

    @Test
    public void testCreateInvitation_Fail_NoPermission() throws Exception {
        loginUser(student2); // У student2 немає прав INVITE_USERS

        InvitationCreateDTO dto = new InvitationCreateDTO(
                Set.of("STUDENT"), null, InvitationType.PUBLIC, null, Collections.emptySet(), true
        );

        mvc.perform(post("/api/tree-node/{treeNodeId}/invitations", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("У вас немає прав для створення запрошень")));
    }

    @Test
    public void testCreateInvitation_Fail_ValidationError_SingleUseMultipleUsers() throws Exception {
        loginUser(owner);

        InvitationCreateDTO dto = new InvitationCreateDTO(
                Set.of("STUDENT"),
                null,
                InvitationType.SINGLE_USE,
                null,
                Set.of(student1.getId(), student2.getId()), true // Помилка: 2 користувачі
        );

        mvc.perform(post("/api/tree-node/{treeNodeId}/invitations", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Для типу SINGLE_USE потрібен рівно 1 користувач")));
    }

    @Test
    public void testCreateInvitation_Fail_RolePriority() throws Exception {
        loginUser(owner);
        var create = new InvitationCreateDTO(Set.of("SUPER_ADMIN"), null, InvitationType.PUBLIC, null, Set.of(), true);
        mvc.perform(post("/api/tree-node/{treeNodeId}/invitations", testNode.getTreeNode().getId())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(create)))
                .andExpect(status().isBadRequest());
        assertEquals(0, invitationRepository.count());

        var invitation = createInvite(InvitationType.PUBLIC, null, null);
        var update = new InvitationUpdateDTO(Set.of("SUPER_ADMIN"), null, null);
        mvc.perform(put("/api/tree-node/{treeNodeId}/invitations/{invitationId}",
                        testNode.getTreeNode().getId(), invitation.getId())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isBadRequest());
        assertEquals(Set.of(roleService.findByType("STUDENT")), invitation.getRoles());
    }

    @Test
    public void testAcceptInvitation_Success_Public() throws Exception {
        loginUser(owner);
        TreeNodeInvitation inv = createInvite(InvitationType.PUBLIC, null, null);

        loginUser(student1);

        mvc.perform(post("/api/invitations/accept/{code}", inv.getCode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("Ви успішно приєдналися!")));

        assertTrue(memberService.isMemberOfNode(student1, testNode.getTreeNode()));
    }

    @Test
    public void testAcceptInvitation_Fail_AlreadyMember() throws Exception {
        loginUser(owner);
        TreeNodeInvitation inv = createInvite(InvitationType.PUBLIC, null, null);

        loginUser(student2); // student2 вже в групі

        mvc.perform(post("/api/invitations/accept/{code}", inv.getCode()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Ви вже приєдналися сюди")));
    }

    @Test
    public void testAcceptInvitation_Fail_Expired() throws Exception {
        loginUser(owner);
        TreeNodeInvitation inv = createInvite(InvitationType.PUBLIC, null, null);
        inv.setExpiresAt(LocalDateTime.now().minusDays(1));
        invitationRepository.save(inv);

        loginUser(student1);

        mvc.perform(post("/api/invitations/accept/{code}", inv.getCode()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Запрошення не активне")));
    }

    @Test
    public void testAcceptInvitation_Fail_LimitedList_UserNotInList() throws Exception {
        loginUser(owner);
        TreeNodeInvitation inv = createInvite(InvitationType.LIMITED_LIST, Set.of(student2), null); // Лише для student2

        loginUser(student1);

        mvc.perform(post("/api/invitations/accept/{code}", inv.getCode()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("Вам не дозволено приєднуватися")));
    }

    @Test
    public void testAcceptInvitation_Success_SingleUse_And_Fail_SecondUse() throws Exception {
        loginUser(owner);
        TreeNodeInvitation inv = createInvite(InvitationType.SINGLE_USE, Set.of(student1), null); // Лише для student1

        loginUser(student1);

        mvc.perform(post("/api/invitations/accept/{code}", inv.getCode()))
                .andExpect(status().isOk());

        assertFalse(invitationRepository.findByCode(inv.getCode()) != null);

        // Другий користувач (або той самий) намагається скористатися
        loginUser(student2);
        mvc.perform(post("/api/invitations/accept/{code}", inv.getCode()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", containsString("Не знайдено такого запрошення")));
    }

    @Test
    public void testAcceptInvitation_Success_NodeBased() throws Exception {
        loginUser(owner);
        // Запрошення для тих, хто в otherNode
        TreeNodeInvitation inv = createInvite(InvitationType.NODE_BASED, null, otherNode.getTreeNode());

        // otherNodeUser є учасником otherNode
        loginUser(otherNodeUser);

        mvc.perform(post("/api/invitations/accept/{code}", inv.getCode()))
                .andExpect(status().isOk());

        assertTrue(memberService.isMemberOfNode(otherNodeUser, testNode.getTreeNode()));
    }

    @Test
    public void testAcceptInvitation_Fail_NodeBased_NotMember() throws Exception {
        loginUser(owner);
        // Запрошення для тих, хто в otherNode
        TreeNodeInvitation inv = createInvite(InvitationType.NODE_BASED, null, otherNode.getTreeNode());

        // student1 не є учасником otherNode
        loginUser(student1);

        mvc.perform(post("/api/invitations/accept/{code}", inv.getCode()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("Вам не дозволено приєднуватися")));
    }

    @Test
    public void testGetInvitations_Success_Sorting() throws Exception {
        loginUser(owner);
        TreeNodeInvitation inv1 = createInvite(InvitationType.PUBLIC, null, null); // id 1 (старий)
        TreeNodeInvitation inv2 = createInvite(InvitationType.PUBLIC, null, null); // id 2 (новий)

        mvc.perform(get("/api/tree-node/{treeNodeId}/invitations", testNode.getTreeNode().getId())
                        .param("page", "1")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitations", hasSize(2)))
                .andExpect(jsonPath("$.invitations[0].id", is(inv1.getId().intValue())))
                .andExpect(jsonPath("$.invitations[1].id", is(inv2.getId().intValue())));
    }

    @Test
    public void testDeleteInvitation_Success_Owner() throws Exception {
        loginUser(owner);
        TreeNodeInvitation inv = createInvite(InvitationType.PUBLIC, null, null);

        assertTrue(invitationRepository.findById(inv.getId()).isPresent());

        mvc.perform(delete("/api/tree-node/{treeNodeId}/invitations/{invitationId}",
                        testNode.getTreeNode().getId(), inv.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("Запрошення успішно видалено")));

        assertFalse(invitationRepository.findById(inv.getId()).isPresent());
    }

    @Test
    public void testDeleteInvitation_Fail_NotOwner() throws Exception {
        loginUser(owner);
        TreeNodeInvitation inv = createInvite(InvitationType.PUBLIC, null, null);

        loginUser(student2);

        mvc.perform(delete("/api/tree-node/{treeNodeId}/invitations/{invitationId}",
                        testNode.getTreeNode().getId(), inv.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("У вас немає прав для видалення запрошень")));
    }

    @Test
    public void testUpdateInvitation_Success_Deactivate() throws Exception {
        loginUser(owner);
        TreeNodeInvitation inv = createInvite(InvitationType.PUBLIC, null, null);
        assertTrue(inv.getActive());

        InvitationUpdateDTO dto = new InvitationUpdateDTO(null, null, false);

        mvc.perform(put("/api/tree-node/{treeNodeId}/invitations/{invitationId}",
                        testNode.getTreeNode().getId(), inv.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active", is(false)));

        assertFalse(invitationRepository.findById(inv.getId()).get().getActive());
    }


    @Test
    public void testUpdateInvitation_Fail_ReactivateRolePriority() throws Exception {
        loginUser(owner);
        TreeNodeInvitation invitation = createInvite(InvitationType.PUBLIC, null, null);
        invitation.setRoles(new HashSet<>(Set.of(roleService.findByType("SUPER_ADMIN"))));
        invitation.setActive(false);
        invitationRepository.saveAndFlush(invitation);

        mvc.perform(put("/api/tree-node/{treeNodeId}/invitations/{invitationId}",
                        testNode.getTreeNode().getId(), invitation.getId())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("пріоритет вище")));

        entityManager.clear();
        assertFalse(invitationRepository.findById(invitation.getId()).orElseThrow().getActive());
    }

    @Test
    public void testUpdateInvitation_Fail_RenewExpiredRolePriority() throws Exception {
        loginUser(owner);
        TreeNodeInvitation invitation = createInvite(InvitationType.PUBLIC, null, null);
        invitation.setRoles(new HashSet<>(Set.of(roleService.findByType("SUPER_ADMIN"))));
        invitation.setExpiresAt(LocalDateTime.now().minusDays(1));
        invitationRepository.saveAndFlush(invitation);

        var renewal = new InvitationUpdateDTO(null, LocalDateTime.now().plusDays(1), null);
        mvc.perform(put("/api/tree-node/{treeNodeId}/invitations/{invitationId}",
                        testNode.getTreeNode().getId(), invitation.getId())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(renewal)))
                .andExpect(status().isBadRequest());

        entityManager.clear();
        assertTrue(invitationRepository.findById(invitation.getId()).orElseThrow().isExpired());
    }

    private TreeNodeInvitation createInvite(InvitationType type, Set<User> users, TreeNode allowedNode) {
        return invitationRepository.save(new TreeNodeInvitation(
                testNode.getTreeNode(),
                UUID.randomUUID().toString(),
                users,
                Set.of(roleService.findByType("STUDENT")),
                null,
                type,
                allowedNode
        ));
    }
}
