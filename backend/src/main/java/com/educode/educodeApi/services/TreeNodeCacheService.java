package com.educode.educodeApi.services;

import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.models.User;
import com.educode.educodeApi.enums.PermissionType;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * Сервис для кэширования часто используемых данных TreeNode
 */
@Service
public class TreeNodeCacheService {
    private final TreeNodeService treeNodeService;
    private final TreeNodeHierarchyService hierarchyService;

    public TreeNodeCacheService(TreeNodeService treeNodeService,
                                TreeNodeHierarchyService hierarchyService) {
        this.treeNodeService = treeNodeService;
        this.hierarchyService = hierarchyService;
    }

    /**
     * Кэшированная проверка разрешений
     */
    @Cacheable(value = "permissions", key = "#treeNodeId + '-' + #userId + '-' + #permission")
    public boolean hasPermissionCached(Long treeNodeId, Long userId, PermissionType permission) {
        TreeNode treeNode = treeNodeService.findById(treeNodeId);
        User user = new User(); // Загрузить из UserService
        user.setId(userId);
        return treeNodeService.hasPermission(treeNode, user, permission);
    }

    /**
     * Кэшированный путь от корня
     */
    @Cacheable(value = "treePaths", key = "#treeNodeId")
    public List<TreeNode> getPathFromRootCached(Long treeNodeId) {
        TreeNode treeNode = treeNodeService.findById(treeNodeId);
        return hierarchyService.getPathFromRoot(treeNode);
    }

    /**
     * Кэшированный список потомков
     */
    @Cacheable(value = "descendants", key = "#treeNodeId")
    public List<TreeNode> getAllDescendantsCached(Long treeNodeId) {
        TreeNode treeNode = treeNodeService.findById(treeNodeId);
        return hierarchyService.getAllDescendants(treeNode);
    }

    /**
     * Сброс кэша при изменении структуры
     */
    @CacheEvict(value = {"permissions", "treePaths", "descendants"}, allEntries = true)
    public void invalidateCache() {
        // Сбрасывает весь кэш при структурных изменениях
    }

    /**
     * Сброс кэша для конкретного узла
     */
    @CacheEvict(value = {"permissions", "treePaths", "descendants"}, key = "#treeNodeId")
    public void invalidateCacheForNode(Long treeNodeId) {
        // Сбрасывает кэш только для конкретного узла
    }
}
