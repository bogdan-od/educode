package com.educode.educodeApi.repositories;

import com.educode.educodeApi.models.Decision;
import com.educode.educodeApi.models.Homework;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.models.Puzzle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DecisionRepository extends JpaRepository<Decision, Long> {

    @Query("SELECT d FROM Decision d WHERE d.user = :user AND d.puzzle = :puzzle")
    List<Decision> findAllByUserAndPuzzle(@Param("user") User user, @Param("puzzle") Puzzle puzzle);

    @Query("""
            select max(d.score) from Decision d
            where d.user.id = :userId and d.puzzle.id = :puzzleId and d.isFinished = true
            """)
    Float bestFinishedScore(@Param("userId") Long userId, @Param("puzzleId") Long puzzleId);

    Page<Decision> findAllByHomework(Homework homework, Pageable pageable);
}
