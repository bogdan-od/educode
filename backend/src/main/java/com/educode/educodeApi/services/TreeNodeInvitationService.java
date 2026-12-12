package com.educode.educodeApi.services;

import com.educode.educodeApi.DTO.treenode.invitation.InvitationCreateDTO;
import com.educode.educodeApi.DTO.treenode.invitation.InvitationUpdateDTO;
import com.educode.educodeApi.enums.InvitationType;
import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.exceptions.BadRequestError;
import com.educode.educodeApi.exceptions.ForbiddenError;
import com.educode.educodeApi.exceptions.NotFoundError;
import com.educode.educodeApi.models.*;
import com.educode.educodeApi.repositories.TreeNodeInvitationRepository;
import com.educode.educodeApi.repositories.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
public class TreeNodeInvitationService {
    private final TreeNodeInvitationRepository invitationRepository;
    private final TreeNodeMemberService memberService;
    private final TreeNodeService treeNodeService;
    private final RoleService roleService;
    private final UserRepository userRepository;

    public TreeNodeInvitationService(TreeNodeInvitationRepository invitationRepository,
                                     TreeNodeMemberService memberService,
                                     TreeNodeService treeNodeService,
                                     RoleService roleService,
                                     UserRepository userRepository) {
        this.invitationRepository = invitationRepository;
        this.memberService = memberService;
        this.treeNodeService = treeNodeService;
        this.roleService = roleService;
        this.userRepository = userRepository;
    }

    @Transactional
    public TreeNodeInvitation createInvitation(User creator, TreeNode treeNode, InvitationCreateDTO dto) {
        if (treeNode == null) {
            throw new BadRequestError("TreeNode не може бути null");
        }

        if (!treeNodeService.hasPermission(treeNode, creator, PermissionType.INVITE_USERS)) {
            throw new ForbiddenError("У вас немає прав для створення запрошень");
        }

        if (dto.expiresAt() != null && dto.expiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestError("Час дії запрошення має бути в майбутньому");
        }

        Set<User> users = new HashSet<>();
        if (dto.userIds() != null && !dto.userIds().isEmpty()) {
            users = new HashSet<>(userRepository.findAllById(dto.userIds()));
            if (users.size() != dto.userIds().size()) {
                throw new BadRequestError("Деякі ID користувачів не знайдено");
            }
        }

        TreeNode allowedTreeNode = null;
        if (dto.invitationType() == InvitationType.NODE_BASED) {
            if (dto.allowedTreeNodeId() == null) {
                throw new BadRequestError("Для типу NODE_BASED 'allowedTreeNodeId' є обов'язковим");
            }
            allowedTreeNode = treeNodeService.findById(dto.allowedTreeNodeId());
            if (allowedTreeNode == null) {
                throw new BadRequestError("Вузол 'allowedTreeNodeId' не знайдено");
            }
        }

        validateInvitationTypeLogic(dto.invitationType(), users, allowedTreeNode);

        Set<Role> roles = roleService.findRolesByTypes(dto.roles());
        if (roles.isEmpty()) {
            throw new BadRequestError("Потрібно вказати хоча б одну роль");
        }

        treeNodeService.checkAssignableRoles(treeNode, creator, roles);

        String code = UUID.randomUUID().toString();
        boolean canLeave = dto.canLeave() == null || dto.canLeave();
        TreeNodeInvitation invitation = new TreeNodeInvitation(
                treeNode,
                code,
                users,
                roles,
                dto.expiresAt(),
                dto.invitationType(),
                allowedTreeNode,
                canLeave
        );

        return invitationRepository.save(invitation);
    }

    @Transactional
    public TreeNodeInvitation updateInvitation(User updater, Long treeNodeId, Long invitationId, InvitationUpdateDTO dto) {
        TreeNodeInvitation invitation = invitationRepository.findByIdAndTreeNode_Id(invitationId, treeNodeId)
                .orElseThrow(() -> new NotFoundError("Запрошення не знайдено"));

        if (!treeNodeService.hasPermission(invitation.getTreeNode(), updater, PermissionType.INVITE_USERS)) {
            throw new ForbiddenError("У вас немає прав для редагування запрошень");
        }

        if (dto.expiresAt() != null && dto.expiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestError("Час дії запрошення має бути в майбутньому");
        }

        if (dto.roles() != null) {
            Set<Role> roles = roleService.findRolesByTypes(dto.roles());
            if (roles.isEmpty()) {
                throw new BadRequestError("Потрібно вказати хоча б одну роль");
            }
            treeNodeService.checkAssignableRoles(invitation.getTreeNode(), updater, roles);
            invitation.setRoles(roles);
        } else if (Boolean.TRUE.equals(dto.active())
                || (dto.expiresAt() != null && dto.active() == null && invitation.getActive())) {
            treeNodeService.checkAssignableRoles(invitation.getTreeNode(), updater, invitation.getRoles());
        }

        if (dto.expiresAt() != null) {
            invitation.setExpiresAt(dto.expiresAt());
        }
        if (dto.active() != null) {
            invitation.setActive(dto.active());
        }
        invitation = invitationRepository.save(invitation);
        invitation.getUsers();
        invitation.getRoles();
        return invitation;
    }

    private void validateInvitationTypeLogic(InvitationType type, Set<User> users, TreeNode allowedNode) {
        switch (type) {
            case PUBLIC:
                if (!users.isEmpty()) {
                    throw new BadRequestError("Для типу PUBLIC список користувачів має бути порожнім");
                }
                if (allowedNode != null) {
                    throw new BadRequestError("Для типу PUBLIC 'allowedTreeNodeId' має бути null");
                }
                break;
            case NODE_BASED:
                if (!users.isEmpty()) {
                    throw new BadRequestError("Для типу NODE_BASED список користувачів має бути порожнім");
                }
                if (allowedNode == null) {
                    throw new BadRequestError("Для типу NODE_BASED 'allowedTreeNodeId' є обов'язковим");
                }
                break;
            case SINGLE_USE:
                if (users.size() != 1) {
                    throw new BadRequestError("Для типу SINGLE_USE потрібен рівно 1 користувач");
                }
                if (allowedNode != null) {
                    throw new BadRequestError("Для типу SINGLE_USE 'allowedTreeNodeId' має бути null");
                }
                break;
            case LIMITED_LIST:
                if (users.isEmpty()) {
                    throw new BadRequestError("Для типу LIMITED_LIST потрібен хоча б 1 користувач");
                }
                if (allowedNode != null) {
                    throw new BadRequestError("Для типу LIMITED_LIST 'allowedTreeNodeId' має бути null");
                }
                break;
        }
    }

    @Transactional(readOnly = true)
    public TreeNodeInvitation findByCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new BadRequestError("Код запрошення не може бути порожнім");
        }
        return invitationRepository.findByCode(code);
    }

    @Transactional(readOnly = true)
    public Page<TreeNodeInvitation> findByTreeNode(TreeNode treeNode, Pageable pageable) {
        if (treeNode == null) return Page.empty();
        return invitationRepository.findByTreeNode(treeNode, pageable);
    }

    @Transactional(readOnly = true)
    public TreeNodeInvitation validateInvitation(User user, String code) {
        if (user == null) {
            throw new BadRequestError("Користувач не авторизований");
        }

        TreeNodeInvitation invitation = findByCode(code);
        if (invitation == null) {
            throw new NotFoundError("Не знайдено такого запрошення");
        }

        if (!invitation.isActive()) {
            throw new BadRequestError("Запрошення не активне або вичерпало свій час дії");
        }

        if (memberService.isMemberOfNode(user, invitation.getTreeNode())) {
            throw new BadRequestError("Ви вже приєдналися сюди");
        }

        boolean allowed = false;
        switch (invitation.getInvitationType()) {
            case PUBLIC:
                allowed = true;
                break;
            case NODE_BASED:
                allowed = treeNodeService.isMember(invitation.getAllowedTreeNode(), user);
                break;
            case LIMITED_LIST:
            case SINGLE_USE:
                allowed = invitation.getUsers().stream().anyMatch(u -> u.getId().equals(user.getId()));
                break;
        }

        if (!allowed) {
            throw new ForbiddenError("Вам не дозволено приєднуватися за цим запрошенням");
        }

        return invitation;
    }

    @Transactional
    public TreeNodeMember acceptInvitation(User user, String code) {
        TreeNodeInvitation invitation = validateInvitation(user, code);

        TreeNodeMember member = memberService.addMember(
                user,
                invitation.getTreeNode(),
                new HashSet<>(invitation.getRoles()),
                invitation.isCanLeaveOnJoin()
        );

        if (invitation.getInvitationType() == InvitationType.SINGLE_USE) {
            invitationRepository.delete(invitation);
        }

        return member;
    }

    @Transactional
    public void deactivateInvitation(User user, Long invitationId) {
        TreeNodeInvitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new NotFoundError("Запрошення не знайдено"));

        if (!treeNodeService.hasPermission(invitation.getTreeNode(), user, PermissionType.INVITE_USERS)) {
            throw new ForbiddenError("У вас немає прав для деактивації запрошень");
        }

        invitation.setActive(false);
        invitationRepository.save(invitation);
    }

    @Transactional
    public void deleteInvitation(User user, Long treeNodeId, Long invitationId) {
        TreeNodeInvitation invitation = invitationRepository.findByIdAndTreeNode_Id(invitationId, treeNodeId)
                .orElseThrow(() -> new NotFoundError("Запрошення не знайдено"));

        if (!treeNodeService.hasPermission(invitation.getTreeNode(), user, PermissionType.INVITE_USERS)) {
            throw new ForbiddenError("У вас немає прав для видалення запрошень");
        }

        invitationRepository.delete(invitation);
    }

    @Transactional
    public void deleteAllInvitationsForTreeNode(TreeNode treeNode) {
        if (treeNode != null) {
            invitationRepository.deleteAllByTreeNode(treeNode);
        }
    }
}
