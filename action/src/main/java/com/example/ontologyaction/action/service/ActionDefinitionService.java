package com.example.ontologyaction.action.service;

import com.example.ontologyaction.action.dto.*;
import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.auth.service.CurrentUserService;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.example.ontologyaction.remote.RemoteOntologyClient;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ActionDefinitionService {
    private final ActionDefinitionRepository repository;
    private final CurrentUserService currentUserService;
    private final ValidationService validationService;
    private final RemoteOntologyClient remoteOntologyClient;

    public List<OntologyView> listRemoteOntologies(String keyword) {
        return remoteOntologyClient.listOntologies().stream()
                .map(this::toOntologyView)
                .filter(
                        v ->
                                keyword == null
                                        || keyword.isBlank()
                                        || contains(v.getName(), keyword)
                                        || contains(v.getDisplayName(), keyword)
                                        || contains(v.getDescription(), keyword))
                .toList();
    }

    private boolean contains(String text, String q) {
        return text != null
                && text.toLowerCase(Locale.ROOT).contains(q.trim().toLowerCase(Locale.ROOT));
    }

    public JsonNode getRemoteOntologyDetail(String id) {
        return require(remoteOntologyClient.getOntology(id));
    }

    public JsonNode getRemoteActionDetail(String id) {
        return require(remoteOntologyClient.getAction(id));
    }

    private JsonNode require(JsonNode n) {
        if (n == null || n.isNull() || n.isMissingNode())
            throw new BizException(ResultCode.ACTION_NOT_FOUND);
        return n;
    }

    public List<ActionView> listOntologyActions(String ontologyId) {
        return remoteOntologyClient.listOntologyActions(ontologyId).stream()
                .map(this::toActionView)
                .toList();
    }

    public ActionDefinition loadExecutable(String ontologyId, String name) {
        JsonNode a =
                ontologyId == null || ontologyId.isBlank()
                        ? remoteOntologyClient.findActionByName(name)
                        : remoteOntologyClient.findActionByKey(ontologyId, name);
        var def = a == null ? getByName(name) : toExecutableDefinition(a);
        checkExecutable(def);
        return def;
    }

    private OntologyView toOntologyView(JsonNode o) {
        String id = o.path("id").asText();
        int count = 0;
        try {
            count = remoteOntologyClient.listOntologyActions(id).size();
        } catch (BizException ignored) {
        }
        return OntologyView.builder()
                .id(id)
                .actionCount(count)
                .status("ENABLED")
                .operation("READ")
                .executor(
                        JsonUtils.toNode(
                                Map.of(
                                        "type",
                                        "REMOTE_HTTP",
                                        "method",
                                        "GET",
                                        "url",
                                        remoteOntologyClient.baseUrl()
                                                + "/api/v1/ontologies/"
                                                + id)))
                .name(o.path("name").asText(null))
                .displayName(o.path("displayName").asText(null))
                .description(o.path("description").asText(null))
                .version(o.path("version").asText(null))
                .launchStage(o.path("launchStage").asText(null))
                .owner(o.path("owner").asText(null))
                .createdAt(o.path("createdAt").asText(null))
                .updatedAt(o.path("updatedAt").asText(null))
                .tags(o.get("tags"))
                .build();
    }

    private ActionView toActionView(JsonNode a) {
        return ActionView.builder()
                .id(a.path("id").asText(null))
                .name(a.path("name").asText(null))
                .displayName(a.path("displayName").asText(null))
                .description(a.path("description").asText(null))
                .version(a.path("version").asText(null))
                .ontologyId(a.path("ontologyId").asText(null))
                .category(a.path("category").asText(null))
                .targetObject(a.path("targetObject").asText(null))
                .operation(a.path("operation").asText(null))
                .createdAt(a.path("createdAt").asText(null))
                .updatedAt(a.path("updatedAt").asText(null))
                .status(a.path("status").asText("ENABLED"))
                .executor(a.get("executor"))
                .inputSchema(a.get("inputSchema"))
                .sampleParams(a.get("sampleParams"))
                .approvalPolicy(a.get("approvalPolicy"))
                .sideEffects(a.path("sideEffects").asText(null))
                .timeoutMs(a.path("timeoutMs").isNumber() ? a.get("timeoutMs").asInt() : null)
                .idempotent(a.path("idempotent").asBoolean(false))
                .auditEnabled(a.path("auditEnabled").asBoolean(true))
                .tags(a.get("tags"))
                .build();
    }

    private ActionDefinition toExecutableDefinition(JsonNode a) {
        var def = new ActionDefinition();
        var view = toActionView(a);
        BeanUtils.copyProperties(view, def, "id", "status", "timeoutMs", "createdAt", "updatedAt");
        def.setStatus(ActionStatus.of(view.getStatus()));
        def.setTimeoutMs(view.getTimeoutMs() == null ? 30000 : view.getTimeoutMs());
        def.setOutputSchema(
                a.hasNonNull("outputSchema") ? a.get("outputSchema") : a.get("output_schema"));
        def.setPrecondition(a.get("precondition"));
        def.setRetryPolicy(a.get("retryPolicy"));
        def.setAuthRequirement(a.get("authRequirement"));
        def.setIdempotencyConfig(a.get("idempotencyConfig"));
        return def;
    }

    public ActionDefinition getById(Long id) {
        return repository
                .findById(id)
                .orElseThrow(() -> new BizException(ResultCode.ACTION_NOT_FOUND));
    }

    public ActionDefinition getByName(String name) {
        return repository
                .findByName(name)
                .orElseThrow(() -> new BizException(ResultCode.ACTION_NOT_FOUND));
    }

    public void checkExecutable(ActionDefinition def) {
        if (def.getStatus() != ActionStatus.ENABLED)
            throw new BizException(ResultCode.ACTION_NOT_ENABLED);
    }

    @Transactional
    public ActionDefinition create(ActionDefinitionDto dto) {
        if (repository.existsByName(dto.getName()))
            throw new BizException(ResultCode.ACTION_ALREADY_EXISTS);
        var def = new ActionDefinition();
        copyToEntity(dto, def);
        def.setCreatedBy(currentUserService.currentUsername());
        return repository.save(def);
    }

    @Transactional
    public ActionDefinition update(Long id, ActionDefinitionDto dto) {
        var def = getById(id);
        if (!def.getName().equals(dto.getName()) && repository.existsByName(dto.getName()))
            throw new BizException(ResultCode.ACTION_ALREADY_EXISTS);
        copyToEntity(dto, def);
        return repository.save(def);
    }

    @Transactional
    public ActionDefinition changeStatus(Long id, String status) {
        var def = getById(id);
        def.setStatus(ActionStatus.of(status));
        return repository.save(def);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(getById(id));
    }

    private void copyToEntity(ActionDefinitionDto dto, ActionDefinition def) {
        ActionCategoryOperationValidator.validate(dto.getCategory(), dto.getOperation());
        if (dto.getInputSchema() != null)
            validationService.validateSchemaText(dto.getInputSchema().toString());
        JsonNode cfg = dto.getExecutor();
        ExecutorType type;
        try {
            type = ExecutorType.of(cfg.path("type").asText());
        } catch (Exception e) {
            throw new BizException(ResultCode.VALIDATION_ERROR, "执行器类型不合法");
        }
        if (type == ExecutorType.SCRIPT
                && cfg.path("scriptBody").asText("").isBlank()
                && cfg.path("ScriptBody").asText("").isBlank())
            throw new BizException(ResultCode.VALIDATION_ERROR, "缺少脚本内容");
        if (type == ExecutorType.REMOTE_HTTP && cfg.path("url").asText("").isBlank())
            throw new BizException(ResultCode.VALIDATION_ERROR, "缺少 URL");
        BeanUtils.copyProperties(dto, def, "id", "createdBy");
        if (def.getVersion() == null || def.getVersion().isBlank()) def.setVersion("1.0.0");
    }
}
