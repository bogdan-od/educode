package com.educode.educodeApi.repositories;

import com.educode.educodeApi.models.Group;
import com.educode.educodeApi.models.TreeNode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GroupRepository extends JpaRepository<Group, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from Group g where g.id = :id")
    Optional<Group> lockById(@Param("id") Long id);

    Group findByTreeNode(TreeNode treeNode);

    Group findByTreeNodeId(Long treeNodeId);

    @EntityGraph(attributePaths = "treeNode")
    List<Group> findAllByTreeNodeIdIn(Iterable<Long> treeNodeIds);
}
