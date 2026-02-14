package com.educode.educodeApi.services;

import com.educode.educodeApi.enums.PermissionType;
import com.educode.educodeApi.models.Role;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.models.TreeNodeMember;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.repositories.TreeNodeMemberRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class TreeNodeMemberService {
    private final TreeNodeMemberRepository memberRepository;

    public TreeNodeMemberService(TreeNodeMemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    /**
     * Проверяет, является ли пользователь участником узла
     */
    @Transactional(readOnly = true)
    public boolean isMemberOfNode(User user, TreeNode treeNode) {
        if (user == null || treeNode == null) return false;
        return memberRepository.existsByUserAndTreeNode(user, treeNode);
    }

    /**
     * Находит связь пользователя с узлом
     */
    @Transactional(readOnly = true)
    public TreeNodeMember findByUserAndTreeNode(User user, TreeNode treeNode) {
        if (user == null || treeNode == null) return null;
        return memberRepository.findByUserAndTreeNode(user, treeNode);
    }

    /**
     * Получает всех участников узла
     */
    @Transactional(readOnly = true)
    public Page<TreeNodeMember> findByTreeNode(TreeNode treeNode, Pageable pageable) {
        if (treeNode == null) return Page.empty();
        return memberRepository.findByTreeNode(treeNode, pageable);
    }

    /**
     * Получает все узлы пользователя
     */
    @Transactional(readOnly = true)
    public Page<TreeNodeMember> findByUser(User user, Pageable pageable) {
        if (user == null) return Page.empty();
        return memberRepository.findByUser(user, pageable);
    }

    /**
     * Подсчитывает участников с определенной ролью
     */
    @Transactional(readOnly = true)
    public long countMembersWithRole(TreeNode treeNode, String roleType) {
        if (treeNode == null || roleType == null) return 0;
        return memberRepository.countMembersWithRole(treeNode.getId(), roleType);
    }

    /**
     * Подсчитывает участников с определенным разрешением
     */
    @Transactional(readOnly = true)
    public long countMembersWithPermission(TreeNode treeNode, PermissionType permissionType) {
        if (treeNode == null || permissionType == null) return 0;
        return memberRepository.countMembersWithPermission(treeNode.getId(), permissionType);
    }

    /**
     * Получает участников узла с определенной ролью
     */
    @Transactional(readOnly = true)
    public Page<TreeNodeMember> findByTreeNodeAndRole(TreeNode treeNode, String roleType, Pageable pageable) {
        if (treeNode == null || roleType == null) return Page.empty();
        return memberRepository.findByTreeNodeAndRole(treeNode, roleType, pageable);
    }

    /**
     * Добавляет пользователя к узлу с ролями
     */
    @Transactional
    public TreeNodeMember addMember(User user, TreeNode treeNode, Set<Role> roles, boolean canLeave) {
        if (user == null || treeNode == null) return null;

        TreeNodeMember member = new TreeNodeMember(user, treeNode, roles, canLeave);
        return memberRepository.save(member);
    }

    /**
     * Обновляет роли участника
     */
    @Transactional
    public TreeNodeMember updateMemberRoles(TreeNodeMember member, Set<Role> roles) {
        if (member == null) return null;

        member.setRoles(roles);
        return memberRepository.save(member);
    }

    /**
     * Удаляет участника из узла
     */
    @Transactional
    public void removeMember(TreeNodeMember member) {
        if (member != null) {
            memberRepository.delete(member);
        }
    }

    /**
     * Удаляет пользователя из всех узлов
     */
    @Transactional
    public void removeUserFromAllNodes(User user) {
        if (user != null) {
            memberRepository.deleteByUser(user);
        }
    }

    /**
     * Удаляет всех участников из узла
     */
    @Transactional
    public void removeAllMembersFromNode(TreeNode treeNode) {
        if (treeNode != null) {
            memberRepository.deleteByTreeNode(treeNode);
        }
    }
}
