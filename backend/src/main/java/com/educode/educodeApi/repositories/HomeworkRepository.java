package com.educode.educodeApi.repositories;

import com.educode.educodeApi.models.Decision;
import com.educode.educodeApi.models.Group;
import com.educode.educodeApi.models.Homework;
import com.educode.educodeApi.models.Puzzle;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface HomeworkRepository extends JpaRepository<Homework, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Homework h where h.id = :id")
    Optional<Homework> lockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Homework h where h.group.id = :groupId order by h.id")
    List<Homework> lockAllByGroupId(@Param("groupId") Long groupId);

    @Query("select count(d) > 0 from Decision d where d.homework.group.id = :groupId")
    boolean existsSubmissionByGroup(@Param("groupId") Long groupId);

    @EntityGraph(attributePaths = {"puzzle"})
    Page<Homework> findByGroupOrderByCreatedAtDesc(Group group, Pageable pageable);

    @EntityGraph(attributePaths = {"puzzle"})
    @Query("SELECT h FROM Homework h WHERE h.group = :group AND (h.deadline IS NULL OR h.deadline > CURRENT_TIMESTAMP) ORDER BY h.createdAt DESC")
    Page<Homework> findByGroupAndDeadlineAfterNowOrderByCreatedAtDesc(@Param("group") Group group, Pageable pageable);

    @Query("SELECT h FROM Homework h " +
            "JOIN h.group g " +
            "JOIN g.treeNode tn " +
            "JOIN tn.members member " +
            "WHERE member.user.id = :userId " +
            "ORDER BY h.createdAt DESC")
    @EntityGraph(attributePaths = {"group", "puzzle"})
    Page<Homework> findHomeworksByUserMembership(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT h FROM Homework h " +
            "JOIN h.group g " +
            "JOIN g.treeNode tn " +
            "JOIN tn.members member " +
            "WHERE member.user.id = :userId " +
            "AND (h.deadline IS NULL OR h.deadline > CURRENT_TIMESTAMP) " +
            "ORDER BY h.createdAt DESC")
    @EntityGraph(attributePaths = {"group", "puzzle"})
    Page<Homework> findActiveHomeworksByUserMembership(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT COUNT(d) > 0 FROM Decision d " +
            "WHERE d.homework.id = :homeworkId " +
            "AND d.user.id = :userId")
    boolean existsSubmissionByHomeworkAndUser(@Param("homeworkId") Long homeworkId, @Param("userId") Long userId);

    @Query("SELECT COUNT(d) FROM Decision d WHERE d.homework.id = :homeworkId")
    long countSubmissionsByHomework(@Param("homeworkId") Long homeworkId);

    @Query("SELECT h FROM Homework h " +
            "JOIN h.group g " +
            "JOIN g.treeNode tn " +
            "JOIN tn.members member " +
            "WHERE h.group = :group " +
            "AND member.user.id = :userId " +
            "ORDER BY h.createdAt DESC")
    Page<Homework> findByGroupAndUserMembership(@Param("group") Group group,
                                                @Param("userId") Long userId,
                                                Pageable pageable);

    @Query("SELECT h FROM Homework h WHERE h.puzzle.id = :puzzleId ORDER BY h.createdAt DESC")
    Page<Homework> findByPuzzleId(@Param("puzzleId") Long puzzleId, Pageable pageable);

    @EntityGraph(attributePaths = {"group"})
    @Query("SELECT h FROM Homework h WHERE h.puzzle = :puzzle AND h.deadline > CURRENT_TIMESTAMP")
    Set<Homework> findByPuzzleAndDeadlineAfterNow(@Param("puzzle") Puzzle puzzle);

    long countByPuzzle(Puzzle puzzle);
}
