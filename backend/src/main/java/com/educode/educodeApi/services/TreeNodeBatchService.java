package com.educode.educodeApi.services;

import com.educode.educodeApi.models.*;
import com.educode.educodeApi.repositories.TreeNodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Сервис для пакетных операций с TreeNode
 */
@Service
public class TreeNodeBatchService {
    private final TreeNodeRepository treeNodeRepository;
    private final TreeNodeMemberService memberService;
    private final TreeNodeResourceService resourceService;

    public TreeNodeBatchService(TreeNodeRepository treeNodeRepository,
                                TreeNodeMemberService memberService,
                                TreeNodeResourceService resourceService) {
        this.treeNodeRepository = treeNodeRepository;
        this.memberService = memberService;
        this.resourceService = resourceService;
    }

    /**
     * Пакетное добавление участников к узлу
     */
    @Transactional
    public List<TreeNodeMember> addMembersBatch(TreeNode treeNode,
                                                Set<User> users,
                                                Set<Role> roles,
                                                boolean canLeave) {
        List<TreeNodeMember> members = new ArrayList<>();

        for (User user : users) {
            if (!memberService.isMemberOfNode(user, treeNode)) {
                TreeNodeMember member = memberService.addMember(user, treeNode, roles, canLeave);
                members.add(member);
            }
        }

        return members;
    }

    /**
     * Пакетное назначение Puzzle нескольким узлам
     */
    @Transactional
    public void assignPuzzleToMultipleNodes(Puzzle puzzle, Set<TreeNode> treeNodes) {
        for (TreeNode treeNode : treeNodes) {
            resourceService.addPuzzleToTreeNode(puzzle, treeNode);
        }
    }

    /**
     * Пакетное назначение нескольких Puzzle одному узлу
     */
    @Transactional
    public void assignMultiplePuzzlesToNode(Set<Puzzle> puzzles, TreeNode treeNode) {
        TreeNode loaded = treeNodeRepository.findById(treeNode.getId()).orElse(null);
        if (loaded != null) {
            for (Puzzle puzzle : puzzles) {
                loaded.addPuzzle(puzzle);
            }
            treeNodeRepository.save(loaded);
        }
    }

    /**
     * Массовое обновление ролей участников
     */
    @Transactional
    public void updateMemberRolesBatch(Map<TreeNodeMember, Set<Role>> memberRolesMap) {
        for (Map.Entry<TreeNodeMember, Set<Role>> entry : memberRolesMap.entrySet()) {
            memberService.updateMemberRoles(entry.getKey(), entry.getValue());
        }
    }

    /**
     * Копирование всех участников из одного узла в другой
     */
    @Transactional
    public void copyMembersFromNode(TreeNode source, TreeNode target) {
        TreeNode loadedSource = treeNodeRepository.findById(source.getId()).orElse(null);
        if (loadedSource == null) return;

        for (TreeNodeMember sourceMember : loadedSource.getMembers()) {
            if (!memberService.isMemberOfNode(sourceMember.getUser(), target)) {
                memberService.addMember(
                        sourceMember.getUser(),
                        target,
                        sourceMember.getRoles(),
                        sourceMember.isCanLeave()
                );
            }
        }
    }
}
