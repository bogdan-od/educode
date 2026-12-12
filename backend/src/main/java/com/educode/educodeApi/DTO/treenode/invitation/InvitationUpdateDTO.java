package com.educode.educodeApi.DTO.treenode.invitation;

import java.time.LocalDateTime;
import java.util.Set;

public record InvitationUpdateDTO(
        Set<String> roles,
        LocalDateTime expiresAt,
        Boolean active
) {}
