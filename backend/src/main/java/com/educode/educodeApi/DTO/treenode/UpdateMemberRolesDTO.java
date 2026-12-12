package com.educode.educodeApi.DTO.treenode;

import com.educode.educodeApi.models.Role;
import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record UpdateMemberRolesDTO(
        @NotEmpty(message = "Список ролей не може бути порожнім")
        Set<String> roles
) {}
