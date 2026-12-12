package com.educode.educodeApi.repositories;

import com.educode.educodeApi.models.Puzzle;
import com.educode.educodeApi.models.TreeNode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TreeNodeRepository extends JpaRepository<TreeNode, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TreeNode t where t.id = :id")
    Optional<TreeNode> lockById(@Param("id") Long id);

    List<TreeNode> findAllByParentIsNull();

    List<TreeNode> findAllByParent(TreeNode parent);

    boolean existsByParent(TreeNode parent);

    @Query("""
        select distinct t from TreeNode t
        left join fetch t.members m
        left join fetch m.user u
        left join fetch m.roles r
        left join fetch t.puzzles p
        where t.id = :id
        """)
    Optional<TreeNode> findByIdWithMembersAndPuzzles(@Param("id") Long id);

    @Query("select t from TreeNode t left join fetch t.children where t.id = :id")
    Optional<TreeNode> findByIdWithChildren(@Param("id") Long id);

    @Query(value = """
            WITH RECURSIVE Ancestors(id, parent_id) AS (
                -- 1. Початковий вузол
                SELECT id, parent_id FROM tree_nodes WHERE id = :startNodeId
                UNION ALL
                -- 2. Рекурсивний крок: приєднуємо батька
                SELECT tn.id, tn.parent_id
                FROM Ancestors a 
                JOIN tree_nodes tn ON a.parent_id = tn.id
            )
            -- 3. Перевіряємо наявність учасника в будь-якому з предків
            SELECT CASE WHEN EXISTS (
                SELECT 1
                FROM tree_node_members tnm
                WHERE tnm.user_id = :userId
                AND tnm.tree_node_id IN (SELECT id FROM Ancestors)
            ) THEN 1 ELSE 0 END
            """, nativeQuery = true)
    Integer isMemberOfNodeOrAncestors(@Param("startNodeId") Long startNodeId, @Param("userId") Long userId);

    @Query(value = """
            WITH RECURSIVE Ancestors(id, parent_id) AS (
                -- 1. Початковий вузол
                SELECT id, parent_id FROM tree_nodes WHERE id = :startNodeId
                UNION ALL
                -- 2. Рекурсивний крок: приєднуємо батька
                SELECT tn.id, tn.parent_id
                FROM Ancestors a
                JOIN tree_nodes tn ON a.parent_id = tn.id
            )
            -- 3. Перевіряємо наявність права
            SELECT CASE WHEN EXISTS (
                SELECT 1
                FROM tree_node_members tnm
                JOIN tree_node_member_roles tnmr ON tnm.id = tnmr.member_id
                JOIN role_permissions rp ON tnmr.role_id = rp.role_id
                WHERE tnm.user_id = :userId
                AND rp.permission_type = :permissionCode -- Примітка: порівнюємо за кодом Integer
                AND tnm.tree_node_id IN (SELECT id FROM Ancestors)
            ) THEN 1 ELSE 0 END
            """, nativeQuery = true)
    Integer hasPermissionInNodeOrAncestors(@Param("startNodeId") Long startNodeId,
                                           @Param("userId") Long userId,
                                           @Param("permissionCode") int permissionCode);

    @Query(value = """
        WITH RECURSIVE Ancestors(id, parent_id) AS (
            -- 1. Початковий вузол
            SELECT id, parent_id FROM tree_nodes WHERE id = :startNodeId
            UNION ALL
            -- 2. Рекурсивний крок: приєднуємо батька
            SELECT tn.id, tn.parent_id
            FROM Ancestors a
            JOIN tree_nodes tn ON a.parent_id = tn.id
        )
        -- 3. Знаходимо максимальний priority
        SELECT COALESCE(MAX(r.priority), 0)
        FROM tree_node_members tnm
        JOIN tree_node_member_roles tnmr ON tnm.id = tnmr.member_id
        JOIN roles r ON tnmr.role_id = r.id
        WHERE tnm.user_id = :userId
        AND tnm.tree_node_id IN (SELECT id FROM Ancestors)
        """, nativeQuery = true)
    Long getMaxRolePriorityInNodeOrAncestors(@Param("startNodeId") Long startNodeId,
                                                @Param("userId") Long userId);

    @Query(value = """
            WITH RECURSIVE Ancestors(id, parent_id) AS (
                -- 1. Початковий вузол
                SELECT id, parent_id FROM tree_nodes WHERE id = :startNodeId
                UNION ALL
                -- 2. Рекурсивний крок: приєднуємо батька
                SELECT tn.id, tn.parent_id
                FROM Ancestors a
                JOIN tree_nodes tn ON a.parent_id = tn.id
            )
            -- 3. Перевіряємо наявність задачі
            SELECT CASE WHEN EXISTS (
                SELECT 1
                FROM tree_node_puzzles tnp
                WHERE tnp.puzzle_id = :puzzleId
                AND tnp.tree_node_id IN (SELECT id FROM Ancestors)
            ) THEN 1 ELSE 0 END
            """, nativeQuery = true)
    Integer hasResourceInNodeOrAncestors(@Param("startNodeId") Long startNodeId, @Param("puzzleId") Long puzzleId);

    @Query(value = """
WITH RECURSIVE Ancestors(id, parent_id) AS (
  SELECT id, parent_id FROM tree_nodes WHERE id = :startNodeId
  UNION ALL
  SELECT tn.id, tn.parent_id
  FROM Ancestors a
  JOIN tree_nodes tn ON a.parent_id = tn.id
)
SELECT p.id 
FROM puzzles p
WHERE p.id IN (
  SELECT DISTINCT tnp.puzzle_id
  FROM tree_node_puzzles tnp
  JOIN Ancestors a ON tnp.tree_node_id = a.id
)
    """,
            countQuery = """
    WITH RECURSIVE Ancestors(id, parent_id) AS (
      SELECT id, parent_id FROM tree_nodes WHERE id = :startNodeId
      UNION ALL
      SELECT tn.id, tn.parent_id
      FROM Ancestors a
      JOIN tree_nodes tn ON a.parent_id = tn.id
    )
    SELECT COUNT(DISTINCT tnp.puzzle_id)
    FROM tree_node_puzzles tnp
    JOIN Ancestors a ON tnp.tree_node_id = a.id
    """,
            nativeQuery = true)
    Page<Long> findAllAccessiblePuzzles(@Param("startNodeId") Long startNodeId, Pageable pageable);

    @Query(value = """
        WITH RECURSIVE Ancestors(id, parent_id, depth) AS (
            SELECT id, parent_id, 1 AS depth
            FROM tree_nodes 
            WHERE id = :treeNodeId
            UNION ALL
            SELECT tn.id, tn.parent_id, a.depth + 1
            FROM Ancestors a
            JOIN tree_nodes tn ON a.parent_id = tn.id
        )
        SELECT id
        FROM Ancestors
        ORDER BY depth DESC
        """, nativeQuery = true)
    List<Long> getBreadcrumbIds(@Param("treeNodeId") Long treeNodeId);

    @Query(value = """
    WITH RECURSIVE Ancestors(id, parent_id) AS (
        -- 1. Початковий вузол
        SELECT id, parent_id FROM tree_nodes WHERE id = :treeNodeId
        UNION ALL
        -- 2. Рекурсивний крок: приєднуємо батька
        SELECT tn.id, tn.parent_id
        FROM Ancestors a
        JOIN tree_nodes tn ON a.parent_id = tn.id
    )
    -- 3. Знаходимо унікальних користувачів з фільтрацією за логіном
    SELECT DISTINCT u.id
    FROM tree_node_members tnm
    JOIN users u ON tnm.user_id = u.id
    WHERE tnm.tree_node_id IN (SELECT id FROM Ancestors)
    AND LOWER(u.login) LIKE LOWER(CONCAT('%', :query, '%'))
    ORDER BY u.id
    """,
            countQuery = """
    WITH RECURSIVE Ancestors(id, parent_id) AS (
        SELECT id, parent_id FROM tree_nodes WHERE id = :treeNodeId
        UNION ALL
        SELECT tn.id, tn.parent_id
        FROM Ancestors a
        JOIN tree_nodes tn ON a.parent_id = tn.id
    )
    SELECT COUNT(DISTINCT u.id)
    FROM tree_node_members tnm
    JOIN users u ON tnm.user_id = u.id
    WHERE tnm.tree_node_id IN (SELECT id FROM Ancestors)
    AND LOWER(u.login) LIKE LOWER(CONCAT('%', :query, '%'))
    """,
            nativeQuery = true)
    Page<Long> findAccessibleUsersByLogin(@Param("treeNodeId") Long treeNodeId,
                                          @Param("query") String query,
                                          Pageable pageable);
}
