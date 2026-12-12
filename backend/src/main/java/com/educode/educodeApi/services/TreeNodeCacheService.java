package com.educode.educodeApi.services;

import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.enums.PermissionType;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class TreeNodeCacheService {
    private final TreeNodeService treeNodeService;
    private final TreeNodeHierarchyService hierarchyService;

    public TreeNodeCacheService(TreeNodeService treeNodeService,
                                TreeNodeHierarchyService hierarchyService) {
        this.treeNodeService = treeNodeService;
        this.hierarchyService = hierarchyService;
    }

    @Cacheable(value = "permissions", key = "#treeNodeId + '-' + #userId + '-' + #permission")
    public boolean hasPermissionCached(Long treeNodeId, Long userId, PermissionType permission) {
        TreeNode treeNode = treeNodeService.findById(treeNodeId);
        User user = new User();
        user.setId(userId);
        return treeNodeService.hasPermission(treeNode, user, permission);
    }

    @Cacheable(value = "treePaths", key = "#treeNodeId")
    public List<TreeNode> getPathFromRootCached(Long treeNodeId) {
        TreeNode treeNode = treeNodeService.findById(treeNodeId);
        return hierarchyService.getPathFromRoot(treeNode);
    }

    @Cacheable(value = "descendants", key = "#treeNodeId")
    public List<TreeNode> getAllDescendantsCached(Long treeNodeId) {
        TreeNode treeNode = treeNodeService.findById(treeNodeId);
        return hierarchyService.getAllDescendants(treeNode);
    }

    @CacheEvict(value = {"permissions", "treePaths", "descendants"}, allEntries = true)
    public void invalidateCache() {
    }

    @CacheEvict(value = {"permissions", "treePaths", "descendants"}, key = "#treeNodeId")
    public void invalidateCacheForNode(Long treeNodeId) {
    }
}
