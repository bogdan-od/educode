package com.educode.educodeApi.services;

import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.enums.RoleScope;
import com.educode.educodeApi.exceptions.ServerError;
import com.educode.educodeApi.models.Role;
import com.educode.educodeApi.repositories.RoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
public class RoleService {

    private static final Logger log = LoggerFactory.getLogger(RoleService.class);
    private final RoleRepository roleRepository;

    public RoleService(RoleRepository roleRepository, LazyInitializerService lazyInitializerService) {
        this.roleRepository = roleRepository;
    }

    private Role createRoleIfNotExists(String roleName, String description, Set<PermissionType> permissions, RoleScope roleScope, Long rank) {
        Role existingRole = roleRepository.findByName(roleName).orElse(null);
        if (existingRole == null) {
            Role role = new Role(roleName, description, permissions, rank, roleScope);
            role.setDescription(description);
            return roleRepository.save(role);
        } else {
            // Обновляем permissions если роль уже существует
            existingRole.setPermissions(permissions);
            existingRole.setDescription(description);
            existingRole.setPriority(rank);
            existingRole.setScope(roleScope);
            return roleRepository.save(existingRole);
        }
    }

    private Role createRoleIfNotExists(String roleName, String description, Set<PermissionType> permissions, RoleScope roleScope, Long lowRank, Long upperRank) {
        if (lowRank == null)
            lowRank = 0L;
        if (upperRank == null)
            upperRank = Long.MAX_VALUE;

        if (lowRank >= upperRank) {
            log.error("Запит на створення ролі, однак lowRank={}, upperRank={}", lowRank, upperRank);
            throw new ServerError("Не можливо створити роль, low вище за upper");
        }

        Long rank = lowRank + (upperRank - lowRank) / 2;
        if (rank.equals(lowRank) || rank.equals(upperRank)) {
            log.error("Запит на створення ролі \"{}\" ({}), однак lowRank={}, upperRank={}, rank={}",
                    roleName, description, lowRank, upperRank, rank);
            throw new ServerError("Сервер ще не вміє прозводити стабілізацію рівнів ролей");
        }

        return createRoleIfNotExists(roleName, description, permissions, roleScope, rank);
    }

    private Role createRoleIfNotExists(String roleName, String description, Set<PermissionType> permissions, RoleScope roleScope, Role lowRole, Role upperRole) {
        return createRoleIfNotExists(roleName, description, permissions, roleScope,
                lowRole != null ? lowRole.getPriority() : null, upperRole != null ? upperRole.getPriority() : null);
    }

    /**
     * Инициализирует базовые роли в системе
     */
    @Transactional
    public void initializeDefaultRoles() {
        Role simpleUser = createRoleIfNotExists("USER",
                "Користувач",
                Set.of(PermissionType.CREATE_PUZZLES), RoleScope.GLOBAL, 0L);

        // SUPER_ADMIN - все права
        Role superAdmin = createRoleIfNotExists("SUPER_ADMIN",
                "Суперадміністратор з повним доступом",
                Set.of(PermissionType.values()), RoleScope.GLOBAL, Long.MAX_VALUE);

        // ADMIN - административные права
        Role admin = createRoleIfNotExists("ADMIN",
                "Адміністратор платформи",
                Set.of(
                        PermissionType.CREATE_NODES,
                        PermissionType.EDIT_NODES,
                        PermissionType.DELETE_NODES,
                        PermissionType.MOVE_NODES,
                        PermissionType.VIEW_NODE_MEMBERS,
                        PermissionType.VIEW_NODE_PUZZLES,
                        PermissionType.CREATE_GROUPS,
                        PermissionType.EDIT_GROUPS,
                        PermissionType.DELETE_GROUPS,
                        PermissionType.MOVE_GROUPS,
                        PermissionType.INVITE_USERS,
                        PermissionType.REMOVE_USERS,
                        PermissionType.ASSIGN_ROLES,
                        PermissionType.MAKE_PUZZLE_INVISIBLE,
                        PermissionType.MAKE_PUZZLE_VISIBLE,
                        PermissionType.VIEW_ALL_PUZZLES
                ), RoleScope.GLOBAL, simpleUser, superAdmin);

        // TEACHER - права преподавателя
        Role teacher = createRoleIfNotExists("TEACHER",
                "Викладач",
                Set.of(
                        PermissionType.CREATE_GROUPS,
                        PermissionType.EDIT_GROUPS,
                        PermissionType.INVITE_USERS,
                        PermissionType.CREATE_HOMEWORKS,
                        PermissionType.EDIT_HOMEWORKS,
                        PermissionType.DELETE_HOMEWORKS,
                        PermissionType.VIEW_ALL_HOMEWORKS,
                        PermissionType.VIEW_HOMEWORK_SUBMISSIONS,
                        PermissionType.CREATE_PUZZLES,
                        PermissionType.VIEW_HOMEWORK_DECISIONS_CODE
                ), RoleScope.GROUP, simpleUser, admin);

        // MEMBER - базовый участник
        Role member = createRoleIfNotExists("MEMBER",
                "Учасник",
                Set.of(), RoleScope.NODE_AND_GROUP, 0L);

        // STUDENT - права студента
        Role student = createRoleIfNotExists("STUDENT",
                "Студент",
                Set.of(
                        PermissionType.SUBMIT_DECISIONS
                ), RoleScope.NODE_AND_GROUP, member, teacher);

        createRoleIfNotExists("NODE_OWNER",
                "Володар вузла",
                Set.of(
                        PermissionType.CREATE_HOMEWORKS,
                        PermissionType.CREATE_PUZZLES,
                        PermissionType.CREATE_NODES,
                        PermissionType.CREATE_GROUPS,

                        PermissionType.EDIT_GROUPS,
                        PermissionType.EDIT_HOMEWORKS,
                        PermissionType.EDIT_NODES,

                        PermissionType.DELETE_GROUPS,
                        PermissionType.DELETE_HOMEWORKS,
                        PermissionType.DELETE_NODES,
                        PermissionType.DELETE_PUZZLE_FROM_NODE,
                        PermissionType.ASSIGN_PUZZLE_TO_NODE,

                        PermissionType.INVITE_USERS,
                        PermissionType.REMOVE_USERS,
                        PermissionType.MOVE_NODES,
                        PermissionType.MOVE_GROUPS,
                        PermissionType.VIEW_NODE_MEMBERS,
                        PermissionType.ASSIGN_ROLES
                ), RoleScope.NODE, teacher, admin);

        createRoleIfNotExists("GROUP_OWNER",
                "Володар групи",
                Set.of(
                        PermissionType.CREATE_HOMEWORKS,
                        PermissionType.CREATE_PUZZLES,

                        PermissionType.EDIT_GROUPS,
                        PermissionType.EDIT_HOMEWORKS,

                        PermissionType.DELETE_GROUPS,
                        PermissionType.DELETE_HOMEWORKS,

                        PermissionType.INVITE_USERS,
                        PermissionType.REMOVE_USERS,
                        PermissionType.VIEW_ALL_HOMEWORKS,
                        PermissionType.VIEW_HOMEWORK_SUBMISSIONS,
                        PermissionType.ASSIGN_ROLES
                ), RoleScope.GROUP, teacher, admin);

        createRoleIfNotExists("NODE_CREATOR", "Створювач вузлів", Set.of(
                PermissionType.CREATE_NODES,
                PermissionType.MOVE_NODES
        ), RoleScope.GLOBAL_AND_NODE, teacher, admin);

        createRoleIfNotExists("GROUP_CREATOR", "Створювач груп", Set.of(
                PermissionType.CREATE_GROUPS,
                PermissionType.MOVE_GROUPS
        ), RoleScope.GLOBAL_AND_NODE, teacher, admin);

        createRoleIfNotExists("PUZZLE_CREATOR",
                "Створювач задач",
                Set.of(
                        PermissionType.CREATE_PUZZLES,
                        PermissionType.PUBLISH_PUZZLE
                ), RoleScope.GLOBAL, 0L);
    }

    /**
     * Находит роль по типу
     * @param roleType тип роли
     * @return найденная роль или null
     */
    @Transactional(readOnly = true)
    public Role findByType(String roleType) {
        if (roleType == null) return null;
        return roleRepository.findByName(roleType).orElse(null);
    }

    /**
     * Находит роли по типам
     * @param roleTypes набор типов ролей
     * @return набор найденных ролей
     */
    @Transactional(readOnly = true)
    public Set<Role> findRolesByTypes(Set<String> roleTypes) {
        if (roleTypes == null || roleTypes.isEmpty()) return Set.of();

        return roleTypes.stream()
                .map(this::findByType)
                .filter(role -> role != null)
                .collect(Collectors.toSet());
    }
}
