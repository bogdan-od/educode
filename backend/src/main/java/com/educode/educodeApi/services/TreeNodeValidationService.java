package com.educode.educodeApi.services;

import com.educode.educodeApi.models.TreeNode;
import com.educode.educodeApi.models.User;
import jakarta.validation.ValidationException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Сервис для валидации операций с TreeNode
 */
@Service
public class TreeNodeValidationService {
    private final TreeNodeHierarchyService hierarchyService;
    private final TreeNodeService treeNodeService;

    public TreeNodeValidationService(TreeNodeHierarchyService hierarchyService,
                                     TreeNodeService treeNodeService) {
        this.hierarchyService = hierarchyService;
        this.treeNodeService = treeNodeService;
    }

    /**
     * Валидирует перемещение узла
     */
    public ValidationResult validateMove(TreeNode nodeToMove, TreeNode newParent) {
        List<String> errors = new ArrayList<>();

        if (nodeToMove == null) {
            errors.add("Вузол для переміщення не може бути null");
        }

        if (newParent != null) {
            // Проверка что новый родитель может иметь детей
            if (!newParent.getCanHaveChildren()) {
                errors.add("Цільовий вузол не може мати дочірніх елементів");
            }

            // Проверка на циклы
            if (nodeToMove != null && hierarchyService.isDescendantOf(nodeToMove, newParent)) {
                errors.add("Неможливо перемістити вузол у свого нащадка");
            }

            // Проверка что не перемещаем в самого себя
            if (nodeToMove != null && nodeToMove.getId().equals(newParent.getId())) {
                errors.add("Неможливо перемістити вузол у самого себе");
            }
        }

        return new ValidationResult(errors.isEmpty(), errors);
    }

    /**
     * Валидирует удаление узла
     */
    public ValidationResult validateDelete(TreeNode treeNode) {
        List<String> errors = new ArrayList<>();

        if (treeNode == null) {
            errors.add("Вузол не може бути null");
            return new ValidationResult(false, errors);
        }

        // Проверяем наличие дочерних элементов
        if (treeNodeService.hasChildren(treeNode)) {
            errors.add("Неможливо видалити вузол з дочірніми елементами. Спочатку видаліть або перемістіть дочірні елементи");
        }

        return new ValidationResult(errors.isEmpty(), errors);
    }

    /**
     * Валидирует добавление участника
     */
    public ValidationResult validateAddMember(TreeNode treeNode, User user) {
        List<String> errors = new ArrayList<>();

        if (treeNode == null) {
            errors.add("Вузол не може бути null");
        }

        if (user == null) {
            errors.add("Користувач не може бути null");
        }

        return new ValidationResult(errors.isEmpty(), errors);
    }

    /**
     * Класс результата валидации
     */
    public static class ValidationResult {
        private final boolean valid;
        private final List<String> errors;

        public ValidationResult(boolean valid, List<String> errors) {
            this.valid = valid;
            this.errors = errors;
        }

        public boolean isValid() { return valid; }
        public List<String> getErrors() { return errors; }

        public void throwIfInvalid() {
            if (!valid) {
                throw new ValidationException(String.join("; ", errors));
            }
        }
    }
}
