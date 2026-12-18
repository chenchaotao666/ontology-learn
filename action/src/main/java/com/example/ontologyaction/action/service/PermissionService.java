package com.example.ontologyaction.action.service;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.auth.service.CurrentUserService;
import com.example.ontologyaction.common.api.*;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class PermissionService {
    private final CurrentUserService currentUserService;

    public void check(ActionDefinition def) {
        JsonNode auth = def.getAuthRequirement();
        if (auth == null || auth.isNull() || auth.isMissingNode()) return;
        var user = currentUserService.requireCurrent();
        for (var u : auth.path("allowedUsers")) if (u.asText().equals(user.getUsername())) return;
        String role = auth.path("requiredRole").asText("");
        if (!role.isBlank() && user.getRoles().stream().noneMatch(role::equalsIgnoreCase))
            throw new BizException(ResultCode.PERMISSION_DENIED, "需要角色 " + role);
        String permission = auth.path("permissionCode").asText("");
        if (!permission.isBlank()
                && user.getPermissions().stream().noneMatch(permission::equalsIgnoreCase))
            throw new BizException(ResultCode.PERMISSION_DENIED, "需要权限 " + permission);
    }
}
