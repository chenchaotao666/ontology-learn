package com.example.ontologyaction.auth.entity;

import jakarta.persistence.*;

import lombok.*;

import java.util.*;

@Data
@Entity
@Table(name = "t_role", indexes = @Index(name = "uk_role_code", columnList = "code", unique = true))
public class Role implements java.io.Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String code;

    @Column(nullable = false, length = 64)
    private String name;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "t_role_permission", joinColumns = @JoinColumn(name = "role_id"))
    @Column(name = "permission_code", length = 128)
    private Set<String> permissions = new HashSet<>();
}
