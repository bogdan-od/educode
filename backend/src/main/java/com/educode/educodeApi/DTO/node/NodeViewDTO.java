package com.educode.educodeApi.DTO.node;

public record NodeViewDTO(
        Long id,
        String title,
        String description,
        Long parentId,
        Long treeNodeId
) {}
