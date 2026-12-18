package com.example.ontologyaction.action.executor.script;

public interface ScriptExecutor {
    ScriptResult execute(ScriptRequest request);

    boolean available();
}
