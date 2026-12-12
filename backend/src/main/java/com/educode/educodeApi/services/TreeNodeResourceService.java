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

    @Transactional
    public void addPuzzleToTreeNode(Puzzle puzzle, TreeNode treeNode) {
        if (puzzle == null || treeNode == null) return;

        TreeNode loaded = treeNodeRepository.findById(treeNode.getId()).orElse(null);
        if (loaded != null) {
            loaded.addPuzzle(puzzle);
            treeNodeRepository.save(loaded);
        }
    }

    @Transactional
    public void removePuzzleFromTreeNode(Puzzle puzzle, TreeNode treeNode) {
        if (puzzle == null || treeNode == null) return;

        TreeNode loaded = treeNodeRepository.findById(treeNode.getId()).orElse(null);
        if (loaded != null) {
            loaded.removePuzzle(puzzle);
            treeNodeRepository.save(loaded);
        }
    }

    @Transactional(readOnly = true)
    public Page<Puzzle> getAllAccessiblePuzzles(TreeNode treeNode, Pageable pageable) {
        Page<Long> ids = treeNodeService.getAllAccessiblePuzzlesIds(treeNode, pageable);
        return new PageImpl<>(puzzleRepository.findAllById(ids), pageable, ids.getTotalElements());
    }

    @Transactional(readOnly = true)
    public boolean isPuzzleAccessible(TreeNode treeNode, Puzzle puzzle) {
        return treeNodeService.hasResource(treeNode, puzzle);
    }

    @Transactional(readOnly = true)
    public Page<Puzzle> getDirectPuzzles(TreeNode treeNode, Pageable pageable) {
        if (treeNode == null) return Page.empty();
        return puzzleRepository.findDirectPuzzlesByTreeNode(treeNode.getId(), pageable);
    }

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
