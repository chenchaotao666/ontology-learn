package com.example.ontologyaction.action.service;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.common.api.*;

import java.util.*;

public final class ActionCategoryOperationValidator {
    public static final String[] CATEGORIES = {
        "WRITE_BACK", "FUNCTION", "INTEGRATION", "NOTIFICATION"
    };
    public static final String[] OPERATIONS = {
        "CREATE", "MODIFY", "DELETE", "LINK", "UNLINK", "FUNCTION", "READ", "EXTERNAL_CALL"
    };
    private static final Map<String, Set<String>> CATEGORY_OPERATION_MAP =
            Map.of(
                    "WRITE_BACK", Set.of("CREATE", "MODIFY", "DELETE", "LINK", "UNLINK"),
                    "FUNCTION", Set.of("FUNCTION", "READ"),
                    "INTEGRATION", Set.of("EXTERNAL_CALL"),
                    "NOTIFICATION", Set.of("EXTERNAL_CALL"));

    private ActionCategoryOperationValidator() {}

    public static Set<String> allowedOperations(String category) {
        return CATEGORY_OPERATION_MAP.get(category);
    }

    public static void validate(String category, String operation) {
        var allowed = category == null ? null : allowedOperations(category.trim());
        if (allowed == null || operation == null || !allowed.contains(operation.trim()))
            throw new BizException(
                    ResultCode.VALIDATION_ERROR, "动作分类和操作类型不匹配 " + category + " / " + operation);
    }
}
