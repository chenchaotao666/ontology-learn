package com.example.ontologyaction.action.executor.script;

import com.example.ontologyaction.action.entity.*;

import jakarta.validation.constraints.*;

import lombok.*;

import java.util.*;

@Data
@Builder
public class ScriptResult {
    private boolean success;
    private int exitCode;
    private String stdout;
    private String stderr;
    private boolean timeout;
    private String message;
    private long durationMs;
}
