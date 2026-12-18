package com.example.ontologyaction.auth.service;

import com.example.ontologyaction.auth.entity.User;
import com.example.ontologyaction.auth.repository.UserRepository;
import com.example.ontologyaction.auth.security.AuthUser;
import com.example.ontologyaction.common.api.*;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CurrentUserService {
    private final UserRepository userRepository;

    // 录像中的 ROA 适配层使用固定的系统身份。
    public Optional<AuthUser> current() {
        return Optional.of(new AuthUser(0L, "system", "system", Set.of(), Set.of()));
    }

    public String currentUsername() {
        return current().map(AuthUser::getUsername).orElse("system");
    }

    public AuthUser requireCurrent() {
        return current().orElseThrow(() -> new BizException(ResultCode.UNAUTHORIZED, "请先登录"));
    }

    public User loadCurrentUser() {
        return userRepository
                .findByUsername(requireCurrent().getUsername())
                .orElseThrow(() -> new BizException(ResultCode.UNAUTHORIZED, "用户不存在"));
    }
}
