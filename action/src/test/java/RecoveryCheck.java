import com.example.ontologyaction.action.dto.*;
import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.executor.*;
import com.example.ontologyaction.action.executor.script.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.action.service.*;
import com.example.ontologyaction.auth.entity.User;
import com.example.ontologyaction.auth.security.JwtUtil;
import com.example.ontologyaction.auth.service.CurrentUserService;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.example.ontologyaction.impl.*;
import com.example.ontologyaction.remote.RemoteOntologyClient;
import com.sun.net.httpserver.HttpServer;

import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public class RecoveryCheck {
    static final Map<String, ExecutionRecord> rows = new LinkedHashMap<>();
    static final List<String> events = new ArrayList<>();

    static <T> T mock(Class<T> type) {
        return type.cast(
                Proxy.newProxyInstance(
                        type.getClassLoader(),
                        new Class<?>[] {type},
                        (p, m, args) -> {
                            return switch (m.getName()) {
                                case "save" -> {
                                    if (args[0] instanceof ExecutionRecord r) {
                                        r.prePersist();
                                        rows.put(r.getExecutionId(), r);
                                    } else events.add(((AuditLog) args[0]).getEvent());
                                    yield args[0];
                                }
                                case "findByExecutionId" -> Optional.ofNullable(rows.get(args[0]));
                                case "findFirstByIdempotencyKeyOrderByCreatedAtDesc" ->
                                        rows.values().stream()
                                                .filter(r -> args[0].equals(r.getIdempotencyKey()))
                                                .findFirst();
                                default -> throw new UnsupportedOperationException(m.getName());
                            };
                        }));
    }

    static void expect(ResultCode code, Runnable fn) {
        try {
            fn.run();
            throw new AssertionError("Expected " + code);
        } catch (BizException e) {
            assert e.getCode() == code.getCode() : e;
        }
    }

    static void set(Object o, String field, Object value) throws Exception {
        var f = o.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(o, value);
    }

    public static void main(String[] args) throws Exception {
        ActionCategoryOperationValidator.validate("FUNCTION", "READ");
        expect(
                ResultCode.VALIDATION_ERROR,
                () -> ActionCategoryOperationValidator.validate("FUNCTION", "DELETE"));
        var def = new ActionDefinition();
        var validation = new ValidationService();
        def.setInputSchema(
                JsonUtils.toNode(
                        Map.of(
                                "type",
                                "object",
                                "required",
                                List.of("port"),
                                "properties",
                                Map.of("port", Map.of("type", "integer")))));
        expect(
                ResultCode.PARAM_VALIDATION_FAILED,
                () -> validation.validate(def, Map.of("port", "80")));
        validation.validate(def, Map.of("port", 80));
        var pre = new PreconditionService();
        def.setPrecondition(
                JsonUtils.toNode(
                        List.of(
                                Map.of(
                                        "expression",
                                        Map.of(
                                                "field",
                                                "items[0].age",
                                                "operator",
                                                "GE",
                                                "value",
                                                18)))));
        pre.check(def, Map.of("items", List.of(Map.of("age", 18))));
        expect(ResultCode.PRECONDITION_FAILED, () -> pre.check(def, Map.of()));
        System.out.println("Category, JSON Schema and preconditions passed");

        var jwt = new JwtUtil();
        set(jwt, "secret", UUID.randomUUID().toString());
        set(jwt, "expireHours", 1L);
        User user = new User();
        user.setUsername("test");
        assert jwt.parse(jwt.createToken(user)).getSubject().equals("test");
        assert ActionDelegateHelper.jsonToMap(new MockActionServiceDelegateImpl().demoPing(null))
                .get("data")
                .equals("pong");
        System.out.println("JWT and delegate response passed");

        var calls = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        server.createContext(
                "/run/42",
                e -> {
                    try (e) {
                        var bytes =
                                JsonUtils.toJson(Map.of("value", 42, "extra", 99))
                                        .getBytes(StandardCharsets.UTF_8);
                        e.sendResponseHeaders(
                                calls.incrementAndGet() == 1 ? 503 : 200, bytes.length);
                        e.getResponseBody().write(bytes);
                    }
                });
        server.createContext(
                "/api/v1/external/actions/by-name/",
                e -> {
                    try (e) {
                        String action =
                                e.getRequestURI().getPath().endsWith("review") ? "review" : "query";
                        var data =
                                Map.of(
                                        "name",
                                        action,
                                        "status",
                                        "ENABLED",
                                        "executor",
                                        Map.of(
                                                "type",
                                                "REMOTE_HTTP",
                                                "url",
                                                base + "/run/{{id}}",
                                                "method",
                                                "GET"),
                                        "outputSchema",
                                        Map.of("properties", Map.of("value", Map.of())),
                                        "approvalPolicy",
                                        Map.of("required", action.equals("review")),
                                        "retryPolicy",
                                        Map.of("maxAttempts", 2, "initialBackoffMs", 1));
                        var bytes =
                                JsonUtils.toJson(Map.of("code", 200, "data", data))
                                        .getBytes(StandardCharsets.UTF_8);
                        e.sendResponseHeaders(200, bytes.length);
                        e.getResponseBody().write(bytes);
                    }
                });
        server.start();
        try {
            var repo = mock(ExecutionRecordRepository.class);
            var approval = new ApprovalService(repo);
            var ids = new IdempotencyService(repo);
            var current = new CurrentUserService(null);
            var service =
                    new ActionDefinitionService(
                            null, current, validation, new RemoteOntologyClient(base));
            var orchestrator =
                    new ExecutionOrchestrator(
                            service,
                            validation,
                            new PermissionService(current),
                            pre,
                            ids,
                            new RetryService(),
                            approval,
                            new AuditService(mock(AuditLogRepository.class)),
                            new ExecutorFactory(List.of(new HttpActionExecutor())),
                            repo,
                            null);
            var req = new ExecuteRequest();
            req.setActionCode("query");
            req.setParams(Map.of("id", 42));
            req.setIdempotencyKey("a");
            var first = orchestrator.execute(req, "test", "127.0.0.1");
            assert first.getStatus() == ExecutionStatus.SUCCESS && first.getAttempts() == 2 : first;
            var result = first.getResult();
            assert result.at("/output/value").asInt() == 42 && !result.path("output").has("extra");
            assert !result.has("success")
                    && !result.has("durationMs")
                    && !result.has("attemptCount");
            var replay = orchestrator.execute(req, "test", null);
            assert replay.isReplay()
                    && replay.getExecutionId().equals(first.getExecutionId())
                    && calls.get() == 2;
            req.setActionCode("review");
            var pending = orchestrator.execute(req, "test", null);
            assert pending.isApprovalRequired();
            expect(ResultCode.IDEMPOTENCY_CONFLICT, () -> orchestrator.execute(req, "test", null));
            assert approval.approve(pending.getExecutionId(), "reviewer").getStatus()
                    == ExecutionStatus.APPROVED;
            expect(
                    ResultCode.CONFLICT,
                    () -> approval.reject(pending.getExecutionId(), "reviewer", "late"));
            assert calls.get() == 2
                    && events.containsAll(
                            List.of("SUBMIT", "VALIDATE", "APPROVAL", "SUCCESS", "SKIP"));
            System.out.println(
                    "Local HTTP, retry, structured output, replay, approval and audit passed");
        } finally {
            server.stop(0);
        }

        var stub =
                new ProcessSandboxScriptExecutor() {
                    @Override
                    public ScriptResult execute(ScriptRequest req) {
                        assert req.getScriptType() == ScriptType.BASH && req.getTimeoutSec() == 30;
                        return ScriptResult.builder()
                                .success(true)
                                .stdout(JsonUtils.toJson(req.getParams()))
                                .build();
                    }
                };
        var manager = new ScriptSandboxManager(null, null, stub);
        set(manager, "executorMode", "process");
        def.setExecutor(JsonUtils.toNode(Map.of("ScriptBody", "echo test", "ScriptType", "SHELL")));
        def.setOutputSchema(JsonUtils.toNode(Map.of("properties", Map.of("value", Map.of()))));
        var result = new ScriptActionExecutor(manager).execute(def, Map.of("value", 1, "extra", 2));
        assert result.getOutput().size() == 1 && result.getOutput().path("value").asInt() == 1;
        System.out.println(
                "Script parameter mapping and output projection passed using a test double");
    }
}
