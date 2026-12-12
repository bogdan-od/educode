package com.educode.educodeApi;

import com.educode.educodeApi.enums.TreeNodeType;
import com.educode.educodeApi.models.*;
import com.educode.educodeApi.repositories.*;
import com.educode.educodeApi.services.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected jakarta.persistence.EntityManager entityManager;

    @Autowired
    protected ObjectMapper objectMapper;

    @SpyBean
    protected UserService userService;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected RoleRepository roleRepository;

    @Autowired
    protected RoleService roleService; // Потрібен для ініціалізації ролей

    @Autowired
    protected TreeNodeRepository treeNodeRepository;

    @Autowired
    protected NodeRepository nodeRepository;

    @Autowired
    protected GroupRepository groupRepository;

    @Autowired
    protected PuzzleRepository puzzleRepository;

    @Autowired
    protected CheckerRepository checkerRepository;

    @Autowired
    protected TreeNodeMemberRepository memberRepository;

    @Autowired
    protected TreeNodeMemberService memberService;

    @Autowired
    protected HomeworkRepository homeworkRepository;

    @Autowired
    protected TreeNodeService treeNodeService;

    @Autowired
    protected TreeNodeResourceService resourceService;

    private boolean rolesInitialized = false;

    @BeforeEach
    public void setup() {
        if (!rolesInitialized) {
            roleService.initializeDefaultRoles();
            rolesInitialized = true;
        }

        when(userService.getAuthUser()).thenReturn(null);
        when(userService.getAuthUser(anySet())).thenReturn(null);
        doThrow(new com.educode.educodeApi.exceptions.UnauthorizedError("Ви не авторизовані")).when(userService).getAuthUserElseThrow();
        doThrow(new com.educode.educodeApi.exceptions.UnauthorizedError("Ви не авторизовані")).when(userService).getAuthUserElseThrow(anySet());
        doThrow(new com.educode.educodeApi.exceptions.UnauthorizedError("Ви не авторизовані")).when(userService).getAuthUserElseThrow(anySet(), anySet());
    }

    protected User setupUser(String login, com.educode.educodeApi.enums.PermissionType... globalPermissions) {
        User user = userRepository.findByLogin(login).orElseGet(() -> {
            User newUser = new User();
            newUser.setLogin(login);
            newUser.setEmail(login + "@test.com");
            newUser.setPassword("password"); // У тестах не важливий
            newUser.setName("Test User " + login);
            return userRepository.save(newUser);
        });

        Set<Role> globalRoles = new HashSet<>();
        if (globalPermissions.length > 0) {
            Role testRole = new Role(
                    "TEST_ROLE_" + login.toUpperCase(),
                    "Test role",
                    Stream.of(globalPermissions).collect(Collectors.toSet()),
                    999L,
                    com.educode.educodeApi.enums.RoleScope.GLOBAL
            );
            globalRoles.add(roleRepository.save(testRole));
        }

        roleRepository.findByName("USER").ifPresent(globalRoles::add);
        user.setRoles(globalRoles);
        user = userRepository.save(user);

        // Мокаємо findById, щоб сервіси (контролери) могли знаходити цього користувача
        User finalUser = user;
        when(userService.findById(user.getId())).thenReturn(finalUser);

        return user;
    }

    protected void loginUser(User user) {
        if (user == null) {
            when(userService.getAuthUser()).thenReturn(null);
            when(userService.getAuthUser(anySet())).thenReturn(null);
            doThrow(new com.educode.educodeApi.exceptions.UnauthorizedError("Ви не авторизовані")).when(userService).getAuthUserElseThrow();
            doThrow(new com.educode.educodeApi.exceptions.UnauthorizedError("Ви не авторизовані")).when(userService).getAuthUserElseThrow(anySet());
            doThrow(new com.educode.educodeApi.exceptions.UnauthorizedError("Ви не авторизовані")).when(userService).getAuthUserElseThrow(anySet(), anySet());
        } else {
            when(userService.getAuthUser()).thenReturn(user);
            doReturn(user).when(userService).getAuthUserElseThrow();
            doReturn(user).when(userService).getAuthUser(anySet());
            doReturn(user).when(userService).getAuthUserElseThrow(anySet());
            doReturn(user).when(userService).getAuthUserElseThrow(anySet(), anySet());
        }
    }

    protected TreeNodeMember setupMember(TreeNode treeNode, User user, String... roleNames) {
        Set<Role> roles = Stream.of(roleNames)
                .map(roleService::findByType)
                .collect(Collectors.toSet());

        if (roles.isEmpty() && roleNames.length > 0) {
            throw new IllegalArgumentException("Не вдалося знайти ролі: " + String.join(",", roleNames));
        } else if (roles.isEmpty()) {
            Role memberRole = roleService.findByType("MEMBER");
            if (memberRole != null) {
                roles.add(memberRole);
            } else {
                throw new IllegalStateException("Базова роль 'MEMBER' не знайдена. Переконайтеся, що RoleService ініціалізовано.");
            }
        }

        TreeNodeMember member = new TreeNodeMember(user, treeNode, roles);
        return memberRepository.save(member);
    }

    protected Node createNode(String title, TreeNode parent) {
        TreeNode treeNode = treeNodeService.createTreeNode(parent, TreeNodeType.NODE, true);
        Node node = new Node(title, "Description for " + title, treeNode);
        return nodeRepository.save(node);
    }

    protected Group createGroup(String title, TreeNode parent) {
        TreeNode treeNode = treeNodeService.createTreeNode(parent, TreeNodeType.GROUP, false); // Групи не можуть мати дітей
        Group group = new Group(title, "Description for " + title, treeNode);
        return groupRepository.save(group);
    }

    protected Puzzle createPuzzle(String title, User author, boolean isVisible) {
        Puzzle puzzle = new Puzzle();
        puzzle.setTitle(title);
        puzzle.setDescription("Description");
        puzzle.setContent("Content longer than 20 chars");
        puzzle.setUser(author);
        puzzle.setTimeLimit(1.0f);
        puzzle.setScore(0f);
        puzzle.setVisible(isVisible);
        puzzle.setEnabled(true);
        puzzle.setTaskType(com.educode.educodeApi.enums.TaskType.NON_INTERACTIVE);
        puzzle.setChecker(getTestChecker(author));
        return puzzleRepository.save(puzzle);
    }

    /**
     * щоб уникнути конфлікту "Checker належить іншому користувачеві".
     */
    protected Checker getTestChecker(User author) {
        // Не шукаємо findById(1L)
        Checker checker = new Checker();
        checker.setUser(author);
        checker.setName("Test Checker for " + author.getLogin());
        checker.setSizeBytes(200);
        checker.setFilename("checker.cpp");
        checker.setLanguageId("python:3.11");
        return checkerRepository.save(checker);
    }
}
