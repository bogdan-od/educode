package com.educode.educodeApi.services;

import com.educode.educodeApi.models.Puzzle;
import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.repositories.PuzzleRepository;
import com.educode.educodeApi.services.base.BaseEntityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
public class PuzzleService implements BaseEntityService<Puzzle, Long> {
    @Autowired
    private PuzzleRepository puzzleRepository;
    @Autowired
    private LazyInitializerService lazyInitializerService;

    @Override
    public JpaRepository<Puzzle, Long> getRepository() {
        return puzzleRepository;
    }

    @Override
    public LazyInitializerService getLazyInitializerService() {
        return lazyInitializerService;
    }

    /**
     * Получает все видимые задачи
     */
    @Transactional(readOnly = true)
    public Page<Puzzle> findAllVisible(Pageable pageable) {
        return puzzleRepository.findAllByVisibleTrue(pageable);
    }

    /**
     * Получает задачи доступные в TreeNode (видимые + принадлежащие узлу)
     */
    @Transactional(readOnly = true)
    public Page<Puzzle> findAccessibleInTreeNode(TreeNode treeNode, Pageable pageable) {
        if (treeNode == null) return Page.empty();
        return puzzleRepository.findByTreeNodeOrVisibleTrue(treeNode, pageable);
    }

    /**
     * Глобальный поиск задач
     */
    @Transactional(readOnly = true)
    public Page<Puzzle> searchGlobal(String query, Long userId, Pageable pageable) {
        return puzzleRepository.searchGlobal(query.toLowerCase(), userId, pageable);
    }

    /**
     * Поиск задач в TreeNode
     */
    @Transactional(readOnly = true)
    public Page<Puzzle> searchInTreeNode(String query, Long treeNodeId, Long userId, Pageable pageable) {
        return puzzleRepository.searchInTreeNode(query.toLowerCase(), treeNodeId, userId, pageable);
    }

    /**
     * Назначает задачу узлу дерева
     */
    @Transactional
    public void assignPuzzleToTreeNode(Puzzle puzzle, TreeNode treeNode) {
        if (puzzle != null && treeNode != null) {
            treeNode.addPuzzle(puzzle);
        }
    }

    /**
     * Удаляет задачу из узла дерева
     */
    @Transactional
    public void removePuzzleFromTreeNode(Puzzle puzzle, TreeNode treeNode) {
        if (puzzle != null && treeNode != null) {
            treeNode.removePuzzle(puzzle);
        }
    }

    /**
     * Создает новую задачу
     */
    @Transactional
    public Puzzle create(Puzzle puzzle) {
        return puzzleRepository.save(puzzle);
    }

    /**
     * Обновляет задачу
     */
    @Transactional
    public Puzzle update(Puzzle puzzle) {
        return puzzleRepository.save(puzzle);
    }

    /**
     * Удаляет задачу
     */
    @Transactional
    public void delete(Puzzle puzzle) {
        if (puzzle != null) {
            puzzleRepository.delete(puzzle);
        }
    }
}
