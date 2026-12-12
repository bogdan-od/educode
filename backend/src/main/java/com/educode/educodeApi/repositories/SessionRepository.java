package com.educode.educodeApi.repositories;

import com.educode.educodeApi.models.Session;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionRepository extends JpaRepository<Session, Long> {
}
