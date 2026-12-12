package com.educode.educodeApi.repositories;

import com.educode.educodeApi.enums.RoleScope;
import com.educode.educodeApi.models.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(String name);

    List<Role> findByNameIn(Set<String> names);

    boolean existsByName(String name);

    List<Role> findAllByScope(RoleScope scope);

    List<Role> findAllByScopeIn(Collection<RoleScope> children);
}
