package com.example.ontologyaction.impl;

import static com.example.ontologyaction.impl.ActionDelegateHelper.*;

import com.example.ontologyaction.action.dto.*;
import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.action.service.*;
import com.example.ontologyaction.auth.repository.UserRepository;
import com.example.ontologyaction.auth.security.JwtUtil;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontoactionservice.delegate.AuthActionServiceDelegate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@Lazy
public class AuthActionServiceDelegateImpl implements AuthActionServiceDelegate {
    @Autowired private UserRepository userRepository;
    @Autowired private JwtUtil jwtUtil;
    private final org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder passwordEncoder =
            new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();

    @Override
    public String login(HttpContext context, String body) throws ServiceException {
        try {
            var m = jsonToMap(body);
            String username = getStr(m, "username"), password = getStr(m, "password");
            if (blankToNull(username) == null || blankToNull(password) == null)
                return errorJson(401, "用户名和密码不能为空");
            var user = userRepository.findByUsername(username).orElse(null);
            if (user == null || !passwordEncoder.matches(password, user.getPassword()))
                return errorJson(401, "用户名或密码错误");
            if (!"ACTIVE".equals(user.getStatus())) return errorJson(401, "用户已禁用");
            return successJson(
                    Map.of(
                            "token",
                            jwtUtil.createToken(user),
                            "username",
                            username,
                            "displayName",
                            Objects.toString(user.getDisplayName(), username),
                            "roles",
                            user.getRoles().stream().map(r -> r.getCode()).toList()));
        } catch (Exception e) {
            return errorJson(500, "login 失败 " + e.getMessage());
        }
    }

    @Override
    public String currentUser(HttpContext context) throws ServiceException {
        try {
            String name = "anonymous";
            String auth = header(context, "Authorization");
            if (auth != null && auth.startsWith("Bearer ")) {
                try {
                    name = jwtUtil.parse(auth.substring(7)).getSubject();
                } catch (Exception ignored) {
                }
            }
            return successJson(Map.of("username", name));
        } catch (Exception e) {
            return errorJson(500, "currentUser 失败 " + e.getMessage());
        }
    }

    @Override
    public String listUsers(HttpContext context) throws ServiceException {
        try {
            return successJson(
                    userRepository.findAll().stream()
                            .map(
                                    u -> {
                                        Map<String, Object> data = new LinkedHashMap<>();
                                        data.put("id", u.getId());
                                        data.put("username", u.getUsername());
                                        data.put("displayName", u.getDisplayName());
                                        data.put("status", u.getStatus());
                                        data.put(
                                                "roles",
                                                u.getRoles().stream()
                                                        .map(r -> r.getName())
                                                        .toList());
                                        return data;
                                    })
                            .toList());
        } catch (Exception e) {
            return errorJson(500, "listUsers 失败 " + e.getMessage());
        }
    }
}
