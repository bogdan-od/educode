package com.educode.educodeApi.repositories;

import com.educode.educodeApi.models.PuzzleData;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PuzzleDataRepository extends JpaRepository<PuzzleData, Long> {
}
