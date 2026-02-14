package com.educode.educodeApi.services;

import com.educode.educodeApi.models.Puzzle;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.repositories.PuzzleRepository;
import com.educode.educodeApi.repositories.TreeNodeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Сервис для управления ресурсами (Puzzle и др.) в TreeNode
 */
@Service
public class TreeNodeResourceService {
    private final TreeNodeRepository treeNodeRepository;
    private final TreeNodeService treeNodeService;
    private final PuzzleRepository puzzleRepository;

    public TreeNodeResourceService(TreeNodeRepository treeNodeRepository,
                                   TreeNodeService treeNodeService, PuzzleRepository puzzleRepository) {
        this.treeNodeRepository = treeNodeRepository;
        this.treeNodeService = treeNodeService;
        this.puzzleRepository = puzzleRepository;
    }

    /**
     * Добавляет Puzzle к TreeNode
     */
    @Transactional
    public void addPuzzleToTreeNode(Puzzle puzzle, TreeNode treeNode) {
        if (puzzle == null || treeNode == null) return;

        TreeNode loaded = treeNodeRepository.findById(treeNode.getId()).orElse(null);
        if (loaded != null) {
            loaded.addPuzzle(puzzle);
            treeNodeRepository.save(loaded);
        }
    }

    /**
     * Удаляет Puzzle из TreeNode
     */
    @Transactional
    public void removePuzzleFromTreeNode(Puzzle puzzle, TreeNode treeNode) {
        if (puzzle == null || treeNode == null) return;

        TreeNode loaded = treeNodeRepository.findById(treeNode.getId()).orElse(null);
        if (loaded != null) {
            loaded.removePuzzle(puzzle);
            treeNodeRepository.save(loaded);
        }
    }

    /**
     * Получает все Puzzle, доступные в узле (включая унаследованные)
     */
    @Transactional(readOnly = true)
    public Page<Puzzle> getAllAccessiblePuzzles(TreeNode treeNode, Pageable pageable) {
        Page<Long> ids = treeNodeService.getAllAccessiblePuzzlesIds(treeNode, pageable);
        return new PageImpl<>(puzzleRepository.findAllById(ids), pageable, ids.getTotalElements());
    }

    /**
     * Проверяет доступность Puzzle в узле (с наследованием)
     */
    @Transactional(readOnly = true)
    public boolean isPuzzleAccessible(TreeNode treeNode, Puzzle puzzle) {
        return treeNodeService.hasResource(treeNode, puzzle);
    }

    /**
     * Получает все Puzzle, принадлежащие напрямую этому узлу (без наследования)
     */
    @Transactional(readOnly = true)
    public Page<Puzzle> getDirectPuzzles(TreeNode treeNode, Pageable pageable) {
        if (treeNode == null) return Page.empty();
        // Используем новый метод репозитория
        return puzzleRepository.findDirectPuzzlesByTreeNode(treeNode.getId(), pageable);
    }

    /**
     * Копирует все ресурсы из одного узла в другой
     */
    @Transactional
    public void copyPuzzlesFromTreeNode(TreeNode source, TreeNode target) {
        if (source == null || target == null) return;

        TreeNode loadedSource = treeNodeRepository.findById(source.getId()).orElse(null);
        TreeNode loadedTarget = treeNodeRepository.findById(target.getId()).orElse(null);

        if (loadedSource == null || loadedTarget == null) return;

        for (Puzzle puzzle : loadedSource.getPuzzles()) {
            loadedTarget.addPuzzle(puzzle);
        }

        treeNodeRepository.save(loadedTarget);
    }
}
