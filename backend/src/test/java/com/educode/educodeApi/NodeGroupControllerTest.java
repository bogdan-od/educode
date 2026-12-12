package com.educode.educodeApi;

import com.educode.educodeApi.DTO.group.GroupCreateDTO;
import com.educode.educodeApi.DTO.node.NodeCreateDTO;
import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.models.Group;
import com.educode.educodeApi.models.Node;
import com.educode.educodeApi.models.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class NodeGroupControllerTest extends AbstractIntegrationTest {

    @Test
    public void testCreateNode_Success_Root() throws Exception {
        User creator = setupUser("nodeCreator", PermissionType.CREATE_NODES);
        loginUser(creator);

        NodeCreateDTO dto = new NodeCreateDTO("Root Node", "Root desc", null);

        mvc.perform(post("/api/node/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("Вузол успішно створено")))
                .andExpect(jsonPath("$.nodeId", notNullValue()));

        Node node = nodeRepository.findAll().get(0);
        assertEquals("Root Node", node.getTitle());
        assertNull(node.getTreeNode().getParent());

        assertTrue(memberRepository.existsByUserAndTreeNode(creator, node.getTreeNode()));
        assertTrue(memberRepository.findByUserAndTreeNode(creator, node.getTreeNode()).hasRole("NODE_OWNER"));
    }

    @Test
    public void testCreateNode_Success_Child() throws Exception {
        User creator = setupUser("nodeCreator");
        loginUser(creator);
        Node parent = createNode("Parent Node", null);

        setupMember(parent.getTreeNode(), creator, "NODE_OWNER"); // NODE_OWNER має CREATE_NODES

        NodeCreateDTO dto = new NodeCreateDTO("Child Node", "Child desc", parent.getId());

        mvc.perform(post("/api/node/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk());

        Node child = nodeRepository.findByTreeNode(treeNodeRepository.findAllByParent(parent.getTreeNode()).get(0));
        assertEquals("Child Node", child.getTitle());
        assertEquals(parent.getTreeNode().getId(), child.getTreeNode().getParent().getId());
    }

    @Test
    public void testCreateNode_Fail_NoPermission_Root() throws Exception {
        User user = setupUser("noPermUser"); // Без права CREATE_NODES
        loginUser(user);

        NodeCreateDTO dto = new NodeCreateDTO("Root Node", "Root desc", null);

        mvc.perform(post("/api/node/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("не дозволено створювати кореневі вузли")));
    }

    @Test
    public void testCreateNode_Fail_NoPermission_Child() throws Exception {
        User creator = setupUser("noPermUser"); // Без прав
        loginUser(creator);
        Node parent = createNode("Parent Node", null);

        NodeCreateDTO dto = new NodeCreateDTO("Child Node", "Child desc", parent.getId());

        mvc.perform(post("/api/node/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("не дозволено створювати тут вузли")));
    }

    @Test
    public void testDeleteNode_Fail_HasChildren() throws Exception {
        User owner = setupUser("owner");
        loginUser(owner);
        Node parent = createNode("Parent Node", null);
        Node child = createNode("Child Node", parent.getTreeNode());

        setupMember(parent.getTreeNode(), owner, "NODE_OWNER");

        assertTrue(treeNodeRepository.existsByParent(parent.getTreeNode()), "У батьківського вузла має бути дочірній елемент");

        mvc.perform(delete("/api/node/{id}", parent.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("містить дочірні елементи")));
    }

    @Test
    public void testDeleteNode_Success() throws Exception {
        User owner = setupUser("owner");
        loginUser(owner);
        Node child = createNode("Child Node", null); // Без дітей

        setupMember(child.getTreeNode(), owner, "NODE_OWNER");

        assertFalse(treeNodeRepository.existsByParent(child.getTreeNode()));
        entityManager.flush();
        entityManager.clear();

        mvc.perform(delete("/api/node/{id}", child.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("Вузол успішно видалено")));

        assertEquals(0, nodeRepository.count());
        assertEquals(0, treeNodeRepository.count()); // Видалено каскадно
    }

    @Test
    public void testUpdateNode_Success_KeepsParent() throws Exception {
        User editor = setupUser("nested_editor");
        Node parent = createNode("Parent Node", null);
        Node child = createNode("Child Node", parent.getTreeNode());
        var editOnly = roleRepository.save(new com.educode.educodeApi.models.Role(
                "TEST_NODE_EDITOR", "Node editor", java.util.Set.of(PermissionType.EDIT_NODES),
                1L, com.educode.educodeApi.enums.RoleScope.NODE));
        memberRepository.save(new com.educode.educodeApi.models.TreeNodeMember(
                editor, child.getTreeNode(), java.util.Set.of(editOnly)));
        loginUser(editor);

        mvc.perform(put("/api/node/{id}", child.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated node\",\"description\":\"Updated description\"}"))
                .andExpect(status().isOk());

        entityManager.flush();
        entityManager.clear();
        assertEquals("Updated node", nodeRepository.findById(child.getId()).orElseThrow().getTitle());
        assertEquals(parent.getTreeNode().getId(),
                treeNodeRepository.findById(child.getTreeNode().getId()).orElseThrow().getParentId());
    }

    @Test
    public void testUpdateNode_Fail_Cycle() throws Exception {
        User owner = setupUser("cycle_owner");
        Node parent = createNode("Parent Node", null);
        Node child = createNode("Child Node", parent.getTreeNode());
        setupMember(parent.getTreeNode(), owner, "NODE_OWNER");
        loginUser(owner);

        mvc.perform(put("/api/node/{id}", parent.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated node\",\"description\":\"\",\"parentId\":%d}".formatted(child.getId())))
                .andExpect(status().isBadRequest());

        assertNull(treeNodeRepository.findById(parent.getTreeNode().getId()).orElseThrow().getParentId());
        assertEquals("Parent Node", nodeRepository.findById(parent.getId()).orElseThrow().getTitle());
    }

    @Test
    public void testUpdateNode_Success_NullParentMovesToRoot() throws Exception {
        User owner = setupUser("move_owner");
        Node parent = createNode("Parent Node", null);
        Node child = createNode("Child Node", parent.getTreeNode());
        Group group = createGroup("Child Group", parent.getTreeNode());
        Long childTreeId = child.getTreeNode().getId();
        Long groupTreeId = group.getTreeNode().getId();
        setupMember(parent.getTreeNode(), owner, "NODE_OWNER");
        loginUser(owner);

        String update = "{\"title\":\"Updated title\",\"description\":\"\",\"parentId\":null}";
        mvc.perform(put("/api/node/{id}", child.getId()).contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk());
        mvc.perform(put("/api/group/{id}", group.getId()).contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk());

        entityManager.flush();
        entityManager.clear();
        assertNull(treeNodeRepository.findById(childTreeId).orElseThrow().getParentId());
        assertNull(treeNodeRepository.findById(groupTreeId).orElseThrow().getParentId());
    }

    @Test
    public void testUpdateGroup_Success_NoMovePermission() throws Exception {
        User editor = setupUser("group_editor");
        Node parent = createNode("Parent Node", null);
        Group group = createGroup("Child Group", parent.getTreeNode());
        setupMember(group.getTreeNode(), editor, "GROUP_OWNER");
        loginUser(editor);

        mvc.perform(put("/api/group/{id}", group.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated group\",\"description\":\"\"}"))
                .andExpect(status().isOk());

        entityManager.flush();
        entityManager.clear();
        Group updated = groupRepository.findById(group.getId()).orElseThrow();
        assertEquals("Updated group", updated.getTitle());
        assertEquals(parent.getTreeNode().getId(), updated.getTreeNode().getParentId());
    }

    @Test
    public void testCreateGroup_Success() throws Exception {
        User creator = setupUser("groupCreator");
        loginUser(creator);
        Node parent = createNode("Parent Node", null);

        setupMember(parent.getTreeNode(), creator, "NODE_OWNER"); // NODE_OWNER має CREATE_GROUPS

        GroupCreateDTO dto = new GroupCreateDTO("Test Group", "Group desc", parent.getId());

        mvc.perform(post("/api/group/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("Групу успішно створено")));

        Group group = groupRepository.findAll().get(0);
        assertEquals("Test Group", group.getTitle());
        assertEquals(parent.getTreeNode().getId(), group.getTreeNode().getParent().getId());
        assertFalse(group.getTreeNode().getCanHaveChildren());

        assertTrue(memberRepository.findByUserAndTreeNode(creator, group.getTreeNode()).hasRole("GROUP_OWNER"));
    }

    @Test
    public void testDeleteGroup_Success() throws Exception {
        User owner = setupUser("owner");
        loginUser(owner);
        Group group = createGroup("Test Group", null); // Без дітей (групи не можуть їх мати)

        setupMember(group.getTreeNode(), owner, "GROUP_OWNER");
        entityManager.flush();
        entityManager.clear();

        mvc.perform(delete("/api/group/{id}", group.getId()))
                .andExpect(status().isOk());

        assertEquals(0, groupRepository.count());
    }
}
