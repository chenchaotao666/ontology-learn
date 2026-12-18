package com.example.ontologyaction.auth.security;

import com.example.ontologyaction.auth.entity.User;
import com.example.ontologyaction.auth.repository.UserRepository;
import com.example.ontologyaction.common.api.*;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder;

    public String login(String username, String password) {
        User user =
                userRepository
                        .findByUsername(username)
                        .orElseThrow(() -> new BizException(ResultCode.UNAUTHORIZED, "用户名或密码错误"));
        if (!checkPassword(user, password))
            throw new BizException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        if (!"ACTIVE".equals(user.getStatus()))
            throw new BizException(ResultCode.UNAUTHORIZED, "用户已禁用");
        return jwtUtil.createToken(user);
    }

    public boolean checkPassword(User user, String rawPassword) {
        return passwordEncoder.matches(rawPassword, user.getPassword());
    }
}
