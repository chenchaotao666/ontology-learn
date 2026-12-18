package com.example.ontologyaction.auth.security;

import lombok.*;

import java.util.Set;

@Data
@AllArgsConstructor
public class AuthUser implements java.io.Serializable {
    private Long id;
    private String username;
    private String displayName;
    private Set<String> roles;
    private Set<String> permissions;
}
