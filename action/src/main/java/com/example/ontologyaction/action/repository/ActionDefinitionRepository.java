package com.example.ontologyaction.action.repository;

import com.example.ontologyaction.action.entity.*;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

import java.util.*;

public interface ActionDefinitionRepository extends JpaRepository<ActionDefinition, Long> {
    Optional<ActionDefinition> findByName(String name);

    boolean existsByName(String name);

    List<ActionDefinition> findByStatus(ActionStatus status);

    List<ActionDefinition> findByNameContainingOrDisplayNameContaining(
            String name, String displayName);
}
