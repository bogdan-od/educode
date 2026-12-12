package com.educode.educodeApi.DTO.group;

public record GroupViewDTO(
        Long id,
        String title,
        String description,
        Long parentId,
        Long treeNodeId
) {}
