import { reactive, computed } from 'vue';
import apiClient from '@/axios';
import store from '@/store';

// Ключ: 'node-12-user-bob'
const permissionCache = reactive({});

/**
 * @returns {Promise<Set<String>>} - Набір імен дозволів (напр. "CREATE_NODES")
 */
const getPermissions = async (treeNodeId) => {
    const userId = computed(() => store.getters.getCurrentUserId).value;
    if (!userId || !treeNodeId) return new Set();

    const cacheKey = `node-${treeNodeId}-user-${userId}`;
    if (permissionCache[cacheKey]) {
        return permissionCache[cacheKey];
    }

    try {
        // Цей ендпоінт отримує дозволи поточного користувача (з токена) для вузла
        const response = await apiClient.get(`/tree-node/${treeNodeId}/members/${userId}/permissions`);
        const permissions = new Set(response.data);
        permissionCache[cacheKey] = permissions;
        return permissions;
    } catch (error) {
        console.error(`Failed to fetch permissions for ${cacheKey}:`, error);
        return new Set();
    }
};

/**
 * @param {string} requiredPermission - Назва дозволу (напр. "EDIT_NODES")
 * @returns {Promise<boolean>}
 */
export const hasPermission = async (treeNodeId, requiredPermission) => {
    if (!treeNodeId || !requiredPermission) return false;
    const userPermissions = await getPermissions(treeNodeId);
    return userPermissions.has(requiredPermission);
};

/**
 * @returns {Set<String>}
 */
export const getGlobalPermissions = () => {
    const perms = computed(() => store.getters.getUserPermissions).value;
    return new Set(perms || []);
};

/**
 * @returns {boolean}
 */
export const hasGlobalPermission = (permission) => {
    return getGlobalPermissions().has(permission);
};

/**
 * @param {number} [treeNodeId] - (необов'язково) Очистити кеш лише для цього вузла.
 */
export const clearPermissionCache = (treeNodeId = null) => {
    const userId = computed(() => store.getters.getCurrentUserId).value;
    if (treeNodeId && userId) {
        const cacheKey = `node-${treeNodeId}-user-${userId}`;
        delete permissionCache[cacheKey];
    } else {
        Object.keys(permissionCache).forEach(key => delete permissionCache[key]);
    }
};
