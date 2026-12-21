# 读懂 action：一次查询，为什么调用了两次设备接口？

假设你在设备监控页点了「读取 42 号设备的数值」。页面把 `id=42` 交给 `action`，设备接口第一次返回 `503`，第二次返回 `200`。你又点了一次，页面马上显示 `42`，设备接口却没有收到第三次请求。

**`action` 负责按配置执行一个动作，并记录这次执行的经过和结果。** 它先查「读取数值」该怎么做，再决定这次请求能否执行、失败后要不要再试、重复提交时能否直接返回上次的结果。

设备是为了便于理解加上的场景。动作名、参数、返回值和调用次数都来自 [RecoveryCheck 的本地 HTTP 测试](../../action/src/test/java/RecoveryCheck.java#L113)。测试服务固定返回 `value=42`，它恰好和设备编号相同。换成 `id=43` 不会自动得到 `43`，测试只注册了 `/run/42`。

> 赶时间可以先读 [一次查询的完整过程](#query)、[重复点击](#replay) 和 [审批](#review)。想跟着调试，直接跳到 [本地复验](#debug)。本文按[当前仓库的还原版](../../action/README.md)讲解，代码链接指向对应文件和行号。

## 1. 先分清动作、执行和尝试

把它们想成「操作说明书」「一次操作的工单」「工单里实际拨了几次电话」。

| 你想知道什么 | 例子 | 去哪里看 |
| --- | --- | --- |
| 这个动作怎么做？ | `query` 用 GET 请求 `/run/{{id}}`，最多试 2 次 | [ActionDefinition 动作定义](../../action/src/main/java/com/example/ontologyaction/action/entity/ActionDefinition.java#L21) |
| 这次想查谁？ | `params = {"id":42}`，调用方给这次意图一个键 `a` | [ExecuteRequest 执行请求](../../action/src/main/java/com/example/ontologyaction/action/dto/ExecuteRequest.java#L13) |
| 这次操作进展如何？ | 执行编号记作 `E1`，最后 `SUCCESS`，共试 2 次 | [ExecutionRecord 执行记录](../../action/src/main/java/com/example/ontologyaction/action/entity/ExecutionRecord.java#L20) |
| 最后一次调用拿到了什么？ | HTTP `200`，原文含 `value` 和 `extra` | [ExecutionResult 执行器结果](../../action/src/main/java/com/example/ontologyaction/action/executor/ExecutionResult.java#L13) |
| 调用方看到了什么？ | `attempts=2`、`replay=false`、`result.output.value=42` | [ExecuteResponse 执行响应](../../action/src/main/java/com/example/ontologyaction/action/dto/ExecuteResponse.java) |

```mermaid
flowchart LR
    D["动作定义 query"] --> E["执行 E1 · 查 42 号设备"]
    E --> T1["第 1 次尝试 · 503"]
    T1 --> T2["第 2 次尝试 · 200"]
    T2 --> R["保存成功结果 value=42"]
    B["再次提交 query，键仍为 a"] -->|命中 E1| R
```

`actionCode` 用来找说明书，`executionId` 用来查工单，`idempotencyKey` 用来认出重复提交。`E1`、`E2` 是文中的简写，实际编号由 [prepare](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L92) 用去掉连字符的 UUID 生成。

想接着看 [govermance 第 8 节](./govermance.md)的服务器检查案例，可以直接跳到 [让 action 执行 check](#check)。

<a id="query"></a>

## 2. 跟着 `query` 走一遍

### 2.1 调用方只交了哪些数据？

把[测试里构造的 Java 对象](../../action/src/test/java/RecoveryCheck.java#L183)写成 JSON 如下。省略 `async` 时默认同步执行。

```json
{
  "actionCode": "query",
  "params": {"id": 42},
  "idempotencyKey": "a"
}
```

这里没有 URL，也没写失败后怎么办。调用方只需要知道动作名和参数。实际走[服务入口 executeAction](../../action/src/main/java/com/example/ontologyaction/impl/ExecutionActionServiceDelegateImpl.java#L27)时，入口还会读出操作人和 IP，再调用 [ExecutionOrchestrator.execute](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L35)。测试直接从这个方法开始，传入 `test` 和 `127.0.0.1`。

```mermaid
sequenceDiagram
    participant C as 调用方
    participant O as 执行编排器
    participant D as 动作定义接口
    participant R as 执行记录仓库
    participant H as HTTP 执行器
    participant S as 设备接口
    C->>O: query，id=42，键=a
    O->>D: 按名称查 query
    D-->>O: 返回 URL 模板和重试策略
    O->>R: 查 query:a，未找到，保存 E1 PENDING
    O->>O: 检查参数、权限、前置条件、审批策略
    O->>R: E1 改为 RUNNING
    O->>H: 第 1 次尝试
    H->>S: GET /run/42
    S-->>H: 503
    H-->>O: 失败，可重试
    O->>H: 等待 1 毫秒后第 2 次尝试
    H->>S: GET /run/42
    S-->>H: 200，value=42，extra=99
    H-->>O: 成功，提取 value
    O->>R: E1 改为 SUCCESS，记录 2 次尝试
    O-->>C: E1，value=42，replay=false
```

**图里有两个 HTTP 接口。** 第一个告诉系统「该调用哪里」，第二个才给出设备数值。测试把它们放在同一个本地服务器上。首次提交共发出 1 次定义查询和 2 次设备请求，[计数器 calls](../../action/src/test/java/RecoveryCheck.java#L117) 只统计后者。

### 2.2 从哪里拿到 URL？

[loadDefinition](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L115) 发现请求没有临时脚本、URL 或 CLI 设备标识，于是按名称查询。下面是[测试定义接口](../../action/src/test/java/RecoveryCheck.java#L128)返回的 `data`，把随机端口示意为 `18080`。

```json
{
  "name": "query",
  "status": "ENABLED",
  "executor": {
    "type": "REMOTE_HTTP",
    "method": "GET",
    "url": "http://127.0.0.1:18080/run/{{id}}"
  },
  "outputSchema": {"properties": {"value": {}}},
  "approvalPolicy": {"required": false},
  "retryPolicy": {"maxAttempts": 2, "initialBackoffMs": 1}
}
```

[远程客户端](../../action/src/main/java/com/example/ontologyaction/remote/RemoteOntologyClient.java#L62)在本例请求 `GET /api/v1/external/actions/by-name/query`。若再传 `ontologyId=retail`，它会追加 `?ontologyName=retail`。注意这两个字段名的差别，接入时要确认服务端期望的值。

[loadExecutable](../../action/src/main/java/com/example/ontologyaction/action/service/ActionDefinitionService.java#L66) 拿到远程数据后[转换成动作定义](../../action/src/main/java/com/example/ontologyaction/action/service/ActionDefinitionService.java#L137)。远程返回空数据或查询抛出[被客户端捕获的业务异常](../../action/src/main/java/com/example/ontologyaction/remote/RemoteOntologyClient.java#L74)时，才会按名称查[本地仓库](../../action/src/main/java/com/example/ontologyaction/action/service/ActionDefinitionService.java#L158)。两条路径最后都检查 `ENABLED`。远端明确返回禁用状态会直接失败。本地回退只传名称，多个本体有同名动作时要留意来源。

学过 [govermance](./govermance.md) 的话，可以对照它的 [createAction 和 getActionByName](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L290)。那里负责保存和查找定义，这里消费定义并执行。测试用本地 HTTP 模拟了两者之间的接口，尚未验证两个模块能直接联通。

### 2.3 什么时候生成工单？

[幂等判断和首次保存](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L49)把 `query` 和 `a` 拼成 `query:a`。首次找不到旧记录，于是创建 `E1`。下面按[写入顺序](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L203)展示同一条记录的变化。

| 时间点 | status | attemptCount | 此时知道什么 |
| --- | --- | ---: | --- |
| 收到请求并建档 | `PENDING` | 0 | `requestPayload` 保存 `{"id":42}`，`maxAttempts=2` |
| 检查通过，准备调用 | `RUNNING` | 0 | 重设 `startTime`，即将进入重试循环 |
| 第一次返回 503 | `RUNNING` | 0 | 循环内部已经试过一次，尚未把次数写回仓库 |
| 第二次返回 200，保存完成 | `SUCCESS` | 2 | 写入最后一次结果、耗时、结束时间 |

这里有个调试细节。`requestPayload` 只存 `params`，完整请求里的 `actionCode`、幂等键等有各自的字段。第一次失败也不会单独生成一条执行记录。

### 2.4 发请求前检查什么？

`query` 定义没有配置输入限制、权限和前置条件，审批也关闭了。为了看清每一步，假设给它加上下列字段。**这组扩展示例用于推演**，每行使用新键，避免命中已有结果。

```json
{
  "inputSchema": {
    "type": "object",
    "required": ["id"],
    "properties": {"id": {"type": "integer"}}
  },
  "authRequirement": {"allowedUsers": ["system"], "requiredRole": "reader"},
  "precondition": [
    {"field": "id", "operator": "GT", "value": 0, "failureMessage": "设备编号必须大于 0"}
  ]
}
```

| 输入或配置变化 | 第一个决定结果的步骤 | 结果 |
| --- | --- | --- |
| `{}` | [输入校验](../../action/src/main/java/com/example/ontologyaction/action/service/ValidationService.java#L22) | 缺少必填字段 `id` |
| `{"id":"42"}` | 输入校验 | 字符串无法通过整数校验 |
| `{"id":42}`，并移除 `allowedUsers` | [权限检查](../../action/src/main/java/com/example/ontologyaction/action/service/PermissionService.java#L20) | 当前用户没有 `reader` 角色，停止 |
| `{"id":0}`，保留完整配置 | [前置条件](../../action/src/main/java/com/example/ontologyaction/action/service/PreconditionService.java#L16) | 整数类型正确，但 `0 > 0` 不成立 |
| `{"id":42}`，保留完整配置 | [审批判断](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L212) | 三项通过，沿用 `required=false`，开始调用 |

为什么 `system` 能通过？[当前用户服务](../../action/src/main/java/com/example/ontologyaction/auth/service/CurrentUserService.java#L20)固定给出 `system`，角色和权限集合都为空。命中 `allowedUsers` 就提前放行，未命中才检查配置的角色和权限。因此只填 `allowedUsers` 不能保证其他人都被拒绝。记录中的操作人 `test` 与这里检查的身份是两个来源。

前置条件读取的是本次参数。比如[测试的嵌套字段](../../action/src/test/java/RecoveryCheck.java#L85)用 `items[0].age GE 18`，表示取数组第一项的年龄，18 通过，17 失败。[比较器](../../action/src/main/java/com/example/ontologyaction/action/service/PreconditionService.java#L55)优先按数字比较，无法转成数字时按文本比较。`severity=WARNING` 只记警告。若想判断设备是否在线，仅传 `id` 不够，这段代码不会自动去查设备状态。

## 3. 真正发请求的是谁？失败了谁来重试？

[编排器中最值得看的一行](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L223)把三件事放在了一起。

```java
retryService.executeWithRetry(
        def, () -> executorFactory.get(def).execute(def, validated));
```

从里面往外读。`executorFactory.get(def)` 根据 `executor.type=REMOTE_HTTP` 选出 [HttpActionExecutor](../../action/src/main/java/com/example/ontologyaction/action/executor/HttpActionExecutor.java#L21)。`execute(def, validated)` 按定义和已校验的参数发一次请求。`()` 后面的箭头把这段操作交给 [RetryService](../../action/src/main/java/com/example/ontologyaction/action/service/RetryService.java#L17)，每调用一次 `action.get()` 就再做一遍。查定义、建档和权限检查都在循环外。

### 3.1 模板如何变成请求？

| 定义中的配置 | 参数 | 实际效果 |
| --- | --- | --- |
| `GET /run/{{id}}` | `{"id":42}` | `GET /run/42`，无请求体 |
| `GET /run` | `{"id":42}` | 仍为 `GET /run`，不会自动加 `?id=42` |
| `POST /run`，无 `bodyTemplate` | `{"id":42}` | 以 JSON 发送 `{"id":42}` |
| 请求头 `X-Device: {{id}}` | `{"id":42}` | 请求头变成 `X-Device: 42` |

第一行对应测试，其余是按[请求构造代码](../../action/src/main/java/com/example/ontologyaction/action/executor/HttpActionExecutor.java#L41)推演的变体。[占位符替换](../../action/src/main/java/com/example/ontologyaction/action/executor/HttpActionExecutor.java#L73)逐个取顶层键做字符串替换，不会自动编码 URL 或转义 JSON。前置条件能读 `items[0].age`，不能据此推断 URL 模板也支持同样的嵌套路径。

### 3.2 为什么 503 会再试，404 通常不会？

```mermaid
flowchart TD
    A["调用一次，记下次数 i"] --> B{"已达到 maxAttempts？"}
    B -->|是| Z["返回最后一次结果"]
    B -->|否| C{"成功或不符合重试条件？"}
    C -->|是| Z
    C -->|否| D["等待一段时间"]
    D --> A
```

[HTTP 执行器](../../action/src/main/java/com/example/ontologyaction/action/executor/HttpActionExecutor.java#L27)默认把 `200、201、202、204` 视为成功。[重试判断](../../action/src/main/java/com/example/ontologyaction/action/service/RetryService.java#L40)默认允许 `500、502、503、504` 和没有状态码的 HTTP 失败结果重试。`successCodes` 和 `retryOnHttpStatus` 可以分别改写这两份列表。

| 假设下游依次返回 | 最大尝试次数 | 实际发出 | 最终结果 |
| --- | ---: | ---: | --- |
| 503 → 200（测试） | 2 | 2 | `SUCCESS` |
| 404 → 200 | 2 | 1 | `FAILED`，第二次没有发生 |
| 503 → 503 → 200 | 2 | 2 | `FAILED`，额度用完 |
| 503 → 200 | 未配置，默认 1 | 1 | `FAILED` |

`maxAttempts=2` 含首次调用，所以最多再试一次。[等待时间计算](../../action/src/main/java/com/example/ontologyaction/action/service/RetryService.java#L54)先算 `初始等待 × 倍率^(已尝试次数 - 1)`，取配置上限后再加不到 20% 的随机等待，向下取整，至少 1 毫秒。测试里第一次失败后计算值为 1 毫秒。若初始值 100 毫秒、倍率 2、上限 300 毫秒，前三次等待分别为 100–119、200–239、300–359 毫秒。

重试判断需要拿到失败结果。比如[缺少 URL](../../action/src/main/java/com/example/ontologyaction/action/executor/HttpActionExecutor.java#L23)会直接抛异常，外层捕获后记为 `FAILED`。如果一次动作会扣库存，第一次请求可能已在下游生效，只是响应超时。这个循环仍可能再发请求，写操作需要下游也能识别重复业务。

## 4. 页面应该读哪个字段？

[本地设备接口](../../action/src/test/java/RecoveryCheck.java#L120)两次都写出同样的响应体，只有状态码不同。这也解释了为什么不能仅凭存在 `value` 就认定成功。

```json
{"value": 42, "extra": 99}
```

[结构化输出处理](../../action/src/main/java/com/example/ontologyaction/common/util/JsonUtils.java#L27)读取 `outputSchema.properties` 的字段名，只复制原文中存在且非空的同名顶层字段。[详情转换](../../action/src/main/java/com/example/ontologyaction/action/dto/ExecutionDetailVO.java#L36)再调用[结果精简方法](../../action/src/main/java/com/example/ontologyaction/common/util/JsonUtils.java#L48)，去掉结果内部重复的 `success`、`durationMs`、`attemptCount`。把执行结果经[入口包装](../../action/src/main/java/com/example/ontologyaction/impl/ActionDelegateHelper.java#L41)后，关键字段如下，省略其余字段，编号用简写。

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "executionId": "E1",
    "actionCode": "query",
    "status": "SUCCESS",
    "attempts": 2,
    "idempotencyKey": "query:a",
    "replay": false,
    "approvalRequired": false,
    "result": {
      "type": "HTTP",
      "statusCode": 200,
      "rawOutput": "{\"value\":42,\"extra\":99}",
      "output": {"value": 42}
    }
  }
}
```

| 判断顺序 | 字段 | 怎么用 |
| --- | --- | --- |
| 1 | [外层 code](../../action/src/main/java/com/example/ontologyaction/common/api/ResultCode.java#L9) | `0` 说明入口正常返回了数据。入口捕获到异常时会构造错误包装 |
| 2 | [data.status](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L260) | `SUCCESS` 才按成功处理。`FAILED` 看 `data.message`，待审批或运行中保留编号继续跟踪 |
| 3 | `data.result.statusCode` | 下游最后一次 HTTP 调用的状态码，和外层业务码分开看 |
| 4 | `data.result.output.value` | 页面需要的数值。直接调用编排器时没有 `data` 这一层 |

**字段筛选不能用于脱敏。** `output` 里只剩 `value`，`rawOutput` 字符串里依然能看到 `extra=99`。如果下游改成 `{"data":{"value":42}}`，顶层找不到 `value`，精简后会省略 `output`，HTTP 200 仍可判为成功。这里没有用输出 Schema 做完整的类型校验。

还有两个容易看错的数。执行响应里叫 `attempts`，查询详情时叫 `attemptCount`。[写入的 durationMs](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L226)来自[最后一次 HTTP 尝试](../../action/src/main/java/com/example/ontologyaction/action/executor/HttpActionExecutor.java#L70)，前一次请求和等待耗时没有加进去。

<a id="replay"></a>

## 5. 再点一次查询，为什么设备没再收到请求？

**重试发生在一次提交内部。幂等判断发生在每次提交开始时。** 在本例中，系统用同一个键认出用户重复提交的一次意图。它直接把已保存的结果返回，这个行为叫「回放」。

```mermaid
flowchart TD
    A["加载动作定义，计算键"] --> B{"有键且查到旧记录？"}
    B -->|否| N["创建新记录"]
    B -->|是| C{"旧状态是什么？"}
    C -->|进行中或待审批| X["抛出幂等冲突"]
    C -->|成功| D{"创建时间在窗口内？"}
    D -->|是| R["返回原结果，replay=true"]
    D -->|否| U["重置旧记录，沿用执行编号"]
    C -->|其他状态| U
    N --> P["保存 PENDING 并继续检查"]
    U --> P
```

对照 [resolveKey 和 decide](../../action/src/main/java/com/example/ontologyaction/action/service/IdempotencyService.java#L43)、[窗口设置与回放](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L49)，从 `E1` 成功以后分别尝试下列请求。假设定义仍可加载，除最后一行外都在默认 300 秒内。

| 再提交的动作、参数、键 | 计算出的键 | 结果 |
| --- | --- | --- |
| `query`，42，`a` | `query:a` | 回放 `E1`，`attempts` 仍显示上次的 2，本次新增设备请求 0 次 |
| `query`，43，`a` | `query:a` | 仍回放 42 的旧结果，因为键里没有参数 |
| `query`，42，`b` | `query:b` | 查不到记录则新建，再访问设备 |
| `query`，42，不传键 | 无 | 每次新建，没有按参数自动去重 |
| `review`，42，`a` | `review:a` | 动作名不同，进入自己的审批流程 |
| `query`，42，`a`，已过窗口 | `query:a` | 复用 `E1`，清空旧结果再执行 |

这里的键也没有包含本体和操作人。实际设计时，同一次操作的网络重发应沿用同一个键，明确发起一次新查询应换新键。比如 `retail-device42-read-001` 对应一次点击，再次主动刷新用 `retail-device42-read-002`。传入的是调用方部分，服务会自动加 `query:`。

两个细节值得在源码上画线。第一，回放发生在加载定义之后、权限检查之前，仍会查定义，却不会重新做本次参数和权限检查。第二，窗口按[记录创建时间](../../action/src/main/java/com/example/ontologyaction/action/entity/ExecutionRecord.java#L83)算，复用时 [prepare](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L92) 重置开始时间并保留 `createdAt`。按当前实现，旧记录过期后再次成功也不会自动获得新的 300 秒窗口。

<a id="review"></a>

## 6. 把动作名换成 `review`，审批通过以后呢？

[测试只改了请求里的动作名](../../action/src/test/java/RecoveryCheck.java#L198)，保留 `id=42` 和键 `a`。定义接口根据名称把 `approvalPolicy.required` 改为 `true`。现在跟踪第二张工单 `E2`。

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> FAILED: 检查未通过
    PENDING --> RUNNING: 检查通过且免审批
    RUNNING --> SUCCESS: 调用成功
    RUNNING --> FAILED: 最终失败
    PENDING --> APPROVAL_WAIT: 需要审批
    APPROVAL_WAIT --> APPROVED: 批准
    APPROVAL_WAIT --> REJECTED: 拒绝
```

| 操作 | E2 的变化 | `/run/42` 累计调用次数（含 E1） |
| --- | --- | ---: |
| 提交 `review` | `APPROVAL_WAIT`，`approvalStatus=PENDING`，`attempts=0` | 2 |
| 同键再次提交 | 抛出 `IDEMPOTENCY_CONFLICT`，状态不变 | 2 |
| `reviewer` 批准 | `APPROVED`，保存审批人和时间 | 2 |
| 批准之后又拒绝 | 抛出 `CONFLICT`，仍为 `APPROVED` | 2 |

为什么停在这里？[编排器进入待审批后立即返回](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L212)，[审批入口](../../action/src/main/java/com/example/ontologyaction/impl/ApprovalActionServiceDelegateImpl.java)调用的 [decide](../../action/src/main/java/com/example/ontologyaction/action/service/ApprovalService.java#L31) 只允许处理待审批记录，更新并保存后就结束。直接拒绝还会保存拒绝原因和结束时间。**当前代码没有从 `APPROVED` 自动继续执行的步骤。** 即使同键重新提交，按现有分支也会重置审批字段，若策略不变又会进入待审批。

上图只画当前主流程实际写入的状态。[状态枚举](../../action/src/main/java/com/example/ontologyaction/action/entity/ExecutionStatus.java#L5)还有 `RETRYING`、`TIMEOUT` 和 `SKIPPED`。重试循环不逐次写 `RETRYING`，HTTP 超时最终失败会走 `FAILED`，回放记录 `SKIP` 审计事件且保留原来的 `SUCCESS`。

## 7. 换成异步，怎么知道最后做成了没有？

把请求改成下面这样，用新键 `b`，假设此前只跑过测试里的 `a`。

```json
{"actionCode":"query", "params":{"id":42}, "idempotencyKey":"b", "async":true}
```

[同步和异步的分界点](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L76)在首次保存和 `SUBMIT` 审计之后。同步会等 `orchestrate` 返回。异步将同一段逻辑交给线程池，提交成功就先返回执行编号和 `RUNNING`，此时后台可能还在检查参数。线程池拒绝提交会走失败处理。命中回放则更早就返回了。

1. 保存返回的 `executionId`，通过 [getExecution](../../action/src/main/java/com/example/ontologyaction/impl/ExecutionActionServiceDelegateImpl.java#L110) 获取详情。只有动作名时，用 [listExecutions](../../action/src/main/java/com/example/ontologyaction/impl/ExecutionActionServiceDelegateImpl.java#L81) 按动作、状态和操作人缩小范围。
2. 查 `status`。若是 `APPROVAL_WAIT`，需要人工决策。若是 `FAILED`，查看 `errorMsg` 和 `result`。若是 `SUCCESS`，读取 `result.output`。
3. 想知道执行停在哪一步时，对照 [searchAudits](../../action/src/main/java/com/example/ontologyaction/impl/AuditActionServiceDelegateImpl.java#L35) 和[审计写入方法](../../action/src/main/java/com/example/ontologyaction/action/service/AuditService.java#L30)。执行记录展示当前状态，审计记录展示经过。

按编排器调用顺序，可以预期看到下面这些事件。检查通过后才写对应事件。

| 场景 | 事件顺序 | 怎么解读 |
| --- | --- | --- |
| E1 首次查询 | `SUBMIT → VALIDATE → PERMISSION → PRECONDITION → EXECUTE → SUCCESS` | `EXECUTE` 在重试循环外，实际尝试次数看 `attemptCount` |
| E1 回放 | `SKIP` | 追加到原执行编号，没有新建执行记录 |
| E2 需要审批 | `SUBMIT → VALIDATE → PERMISSION → PRECONDITION → APPROVAL` | 尚未调用执行器 |
| 输入类型错误 | `SUBMIT → FAIL` | 没有通过输入校验，结合错误信息确认 |
| 角色不足 | `SUBMIT → VALIDATE → FAIL` | 输入已通过，随后权限检查失败 |

审计写入失败时 `AuditService` 会捕获异常并记日志，所以缺少事件时还要查执行详情。另一个区别是[加载定义失败](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L37)会直接建失败记录，而[同键执行中冲突](../../action/src/main/java/com/example/ontologyaction/action/service/IdempotencyService.java#L51)会抛异常。测试直接调用服务能捕获业务异常，走 [executeAction](../../action/src/main/java/com/example/ontologyaction/impl/ExecutionActionServiceDelegateImpl.java#L38) 时该异常会被包装为 `code=500`。普通校验异常则由[编排器捕获并返回失败响应](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L235)，外层仍可能是 `code=0`。

## 8. 除了执行 `query`，还可以做什么？

### 8.1 自带配置的临时动作

[选择定义的顺序](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L115)是第一个非空字段优先。三个临时分支都会先在内存中构造 `ActionDefinition`，再走同一套编排逻辑。

| 优先级 | 触发字段 | 构造出的配置 |
| ---: | --- | --- |
| 1 | `scriptBody` | [临时脚本](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L162)，名称默认 `temp_script`，语言默认 `PYTHON3` |
| 2 | `url` | [临时 HTTP](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L175)，名称默认 `temp_http`，方法默认 POST |
| 3 | `cliNeResId` | [临时 CLI](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L194)，读取设备标识和命令 |
| 4 | `actionCode` | 查询已登记定义，如上文的 `query` |

例如，在原请求上额外填入 `url`，会选中临时 HTTP 分支。即使还写着 `actionCode=query`，也不会继承 `query` 的 GET、重试或审批策略。[临时定义构造方法](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L128)还会校验 `category` 和 `operation` 的组合，超时默认 30000 毫秒。可对照[分类测试](../../action/src/test/java/RecoveryCheck.java#L65)，`FUNCTION + READ` 通过，`FUNCTION + DELETE` 被拒绝。

### 8.2 同一个编排器如何支持多种动作？

执行器都实现 [ActionExecutor](../../action/src/main/java/com/example/ontologyaction/action/executor/ActionExecutor.java)。[ExecutorFactory](../../action/src/main/java/com/example/ontologyaction/action/executor/ExecutorFactory.java#L14)把注入的实现按类型登记，再根据[定义的 executor.type](../../action/src/main/java/com/example/ontologyaction/action/entity/ActionDefinition.java#L127)查找。`category` 和 `operation` 描述动作的业务类型，具体由谁执行取决于 `executor.type`。

| 类型 | 用数据理解它在做什么 |
| --- | --- |
| [REMOTE_HTTP](../../action/src/main/java/com/example/ontologyaction/action/executor/HttpActionExecutor.java#L21) | `id=42` 替换模板，发 GET，按 HTTP 状态码判断成功 |
| [SCRIPT](../../action/src/main/java/com/example/ontologyaction/action/executor/ScriptActionExecutor.java#L19) | `SHELL` 转为 `BASH`，`30000 ms` 转为 `30 s`。从标准输出提取字段，另保留标准错误和退出码 |
| [NETMASTER_CLI](../../action/src/main/java/com/example/ontologyaction/action/executor/NetmasterCliExecutor.java#L24) | 把 `neResId`、`commands` 封装成 POST 请求，要求 HTTP 200 且 `isSuccess=true`，提取 `queryResult` |
| [MOCK](../../action/src/main/java/com/example/ontologyaction/action/executor/MockActionExecutor.java#L86) | 根据案例、动作和目标引用查找预先准备的观测数据 |
| [MESSAGE_QUEUE](../../action/src/main/java/com/example/ontologyaction/action/executor/MessageQueueExecutor.java#L13) | 读取队列名并返回失败，尚未接入真实队列 |
| [WORKFLOW](../../action/src/main/java/com/example/ontologyaction/action/entity/ExecutorType.java#L8) | 枚举已有这个值，[工厂](../../action/src/main/java/com/example/ontologyaction/action/executor/ExecutorFactory.java#L27)未注册对应实现，选择时会报错 |

脚本还有第二次选择。[ScriptSandboxManager](../../action/src/main/java/com/example/ontologyaction/action/executor/script/ScriptSandboxManager.java#L21) 的 `auto` 模式依次检查 GraalPy、Docker，最后可回退到本机进程。因此不能假设脚本一定运行在容器里。仓库的[脚本测试](../../action/src/test/java/RecoveryCheck.java#L216)使用替身把参数转成标准输出，验证 `{"value":1,"extra":2}` 只提取出 `{"value":1}`，没有执行真实脚本。

<a id="check"></a>

### 8.3 让 action 执行 govermance 里的 check

#### 一、两个模块是如何关联的？

假设 AI 助手收到用户的问题：

> 帮我检查一下 42 号服务器是否健康。

整个调用过程如下。

```mermaid
sequenceDiagram
    participant AI as AI助手
    participant A as action 执行服务
    participant G as govermance 治理服务
    participant OS as OpenSearch
    participant S as 服务器监控系统

    AI->>A: 执行 check，服务器ID=42
    A->>G: 查询 check 动作定义
    G->>OS: 查询 ontology_action 索引
    OS-->>G: 返回动作配置
    G-->>A: 返回执行器、URL、参数规则
    A->>A: 参数校验、权限校验
    A->>S: GET /servers/42/health
    S-->>A: healthy=false，cpu=93
    A->>A: 保存执行记录
    A-->>AI: 返回检查结果
```

这里最关键的一点是，**action 会主动通过 HTTP 请求向 govermance 获取动作定义。**

#### 二、第一步，在 govermance 中定义动作

还记得之前 [govermance 的测试代码](../../govermance/src/test/java/RecoveryCheck.java#L49) 吗？

里面定义了一个动作。

```json
{
  "name": "check",
  "targetObject": "server"
}
```

目前这个定义只说明了要检查服务器，还缺少具体怎么检查的配置。

假设我们将其补充完整。

```json
{
  "name": "check",
  "targetObject": "server",
  "status": "ENABLED",
  "inputSchema": {
    "type": "object",
    "required": ["id"],
    "properties": {
      "id": {
        "type": "integer"
      }
    }
  },
  "executor": {
    "type": "REMOTE_HTTP",
    "method": "GET",
    "url": "http://127.0.0.1:9000/servers/{{id}}/health"
  },
  "output_schema": {
    "properties": {
      "healthy": {}
    }
  }
}
```

这些字段分别表示什么？

| 字段 | 含义 |
|---|---|
| `name` | 动作名称 |
| `targetObject` | 操作的对象类型 |
| `inputSchema` | 执行时需要传入整数类型的服务器 ID |
| `executor.type` | 通过 HTTP 执行 |
| `executor.url` | 实际调用的监控系统地址 |
| `output_schema` | 从返回结果中提取健康状态 |

通过 [createAction](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L290) 保存到 OpenSearch 的 `ontology_action` 索引中。

相关实体代码：

- [Action.java](../../govermance/src/main/java/com/ontology/bean/Action.java)
- [ExecutorConfig.java](../../govermance/src/main/java/com/ontology/bean/ExecutorConfig.java)
- [RetryPolicy.java](../../govermance/src/main/java/com/ontology/bean/RetryPolicy.java)
- [ApprovalPolicy.java](../../govermance/src/main/java/com/ontology/bean/ApprovalPolicy.java)

#### 三、第二步，action 获取 govermance 的动作定义

这是两个模块真正连接起来的地方。

假设 AI 助手向 `action` 提交以下请求。

```json
{
  "ontologyId": "test",
  "actionCode": "check",
  "params": {
    "id": 42
  }
}
```

##### ① action 发起远程查询

查看 [ActionDefinitionService.java 第 66 行](../../action/src/main/java/com/example/ontologyaction/action/service/ActionDefinitionService.java#L66)。

```java
public ActionDefinition loadExecutable(
        String ontologyId, String name) {

    JsonNode a =
            ontologyId == null || ontologyId.isBlank()
                    ? remoteOntologyClient.findActionByName(name)
                    : remoteOntologyClient.findActionByKey(ontologyId, name);

    var def = a == null
            ? getByName(name)
            : toExecutableDefinition(a);

    checkExecutable(def);
    return def;
}
```

代入我们的数据，相当于调用：

```java
remoteOntologyClient.findActionByKey("test", "check");
```

继续看 [RemoteOntologyClient.java 第 62 行](../../action/src/main/java/com/example/ontologyaction/remote/RemoteOntologyClient.java#L62)。

```java
public JsonNode findActionByKey(
        String ontologyId, String actionName) {

    return tryGetJsonData(
            "/api/v1/external/actions/by-name/"
                    + encode(actionName)
                    + "?ontologyName="
                    + encode(ontologyId));
}
```

最终发出的 HTTP 请求就是：

```http
GET http://127.0.0.1:8080/api/v1/external/actions/by-name/check?ontologyName=test
```

治理服务地址通过 [ontology.remote.base-url](../../action/src/main/java/com/example/ontologyaction/remote/RemoteOntologyClient.java#L21) 配置。

##### ② govermance 接收查询

对应的服务端方法在 [OntologyExternalActionServiceDelegateImpl.java 第 42 行](../../govermance/src/main/java/com/ontology/impl/OntologyExternalActionServiceDelegateImpl.java#L42)。

```java
public String getActionByNameForService(
        HttpContext context,
        String name,
        String ontologyName) throws ServiceException {

    try {
        return found(
            storage.getActionByName(
                name,
                getOntologyIdByName(storage, ontologyName)
            ),
            "Action"
        );
    } catch (Exception e) {
        return errorJson(
            500, "getActionByNameForService 调用失败 " + e.getMessage()
        );
    }
}
```

代入数据后，相当于：

```java
// 根据本体名称查找本体 ID
String ontologyId = getOntologyIdByName(storage, "test");

// 查询动作
Action action = storage.getActionByName("check", ontologyId);
```

假设查询到的本体 ID 为 `10001`，那么查询过程如下。

```mermaid
flowchart TD
    A["ontologyName = test"] --> B["查询本体"]
    B --> C["获得 ontologyId = 10001"]
    C --> D["查询 ontology_action"]
    E["name = check"] --> D
    D --> F["获得 Action 定义"]
    F --> G["返回给 action 服务"]
```

对应代码：

- [根据本体名称查询 ID](../../govermance/src/main/java/com/ontology/impl/DelegateHelper.java#L33)
- [根据动作名称查询 Action](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L301)

#### 四、第三步，转换成 action 自己的对象

两个模块分别有自己的 Java 实体。

| govermance 中的对象 | action 中的对象 |
|---|---|
| [Action.java](../../govermance/src/main/java/com/ontology/bean/Action.java) | [ActionDefinition.java](../../action/src/main/java/com/example/ontologyaction/action/entity/ActionDefinition.java) |

它们之间通过 JSON 传递数据。

```mermaid
flowchart LR
    subgraph G["govermance"]
        A["Action.java"]
    end

    subgraph T["HTTP 网络传输"]
        B["JSON 数据"]
    end

    subgraph S["action"]
        C["JsonNode"]
        D["ActionDefinition.java"]
        E["执行器"]
    end

    A -->|序列化| B
    B -->|解析| C
    C -->|字段转换| D
    D --> E
```

具体转换逻辑在 [toExecutableDefinition 方法](../../action/src/main/java/com/example/ontologyaction/action/service/ActionDefinitionService.java#L137)。

| govermance 返回字段 | action 接收字段 |
|---|---|
| `name` | `name` |
| `executor` | `executor` |
| `inputSchema` | `inputSchema` |
| `output_schema` | `outputSchema` |
| `retryPolicy` | `retryPolicy` |
| `approvalPolicy` | `approvalPolicy` |
| `timeoutMs` | `timeoutMs` |

#### 五、第四步，真正执行动作

现在 `action` 已经拿到了全部执行配置。

配置中的 URL 为：

```text
http://127.0.0.1:9000/servers/{{id}}/health
```

用户传入的参数为：

```json
{
  "id": 42
}
```

经过 [HttpActionExecutor 的参数替换](../../action/src/main/java/com/example/ontologyaction/action/executor/HttpActionExecutor.java#L73)，最终发送：

```http
GET http://127.0.0.1:9000/servers/42/health
```

假设监控系统返回：

```json
{
  "healthy": false,
  "cpu": 93
}
```

经过输出字段筛选，执行服务返回的关键数据为：

```json
{
  "code": 0,
  "data": {
    "actionCode": "check",
    "status": "SUCCESS",
    "result": {
      "output": {
        "healthy": false
      }
    }
  }
}
```

注意这里的 `SUCCESS` 和 `healthy=false` 可以同时成立。

**检查动作执行成功，但服务器检查结果是不健康。**

#### 六、目前仓库中的代码已经完全打通了吗？

我核对了两个模块的源码，目前情况如下。

| 功能 | 当前情况 |
|---|---|
| govermance 保存动作定义 | ✅ 已实现 |
| govermance 根据名称查询动作 | ✅ 已实现 |
| action 远程获取动作定义 | ✅ 已实现 |
| JSON 转换为执行定义 | ✅ 已实现 |
| HTTP 执行器 | ✅ 已实现 |
| 两个服务间的实际 HTTP 路由注册 | ⚠️ 未找到完整配置 |
| 两个模块真实联调 | ⚠️ 尚未验证 |
| Runbook 自动触发 action | ⚠️ 尚未打通 |
| 前置条件数据结构 | ⚠️ 治理侧是单个对象，执行侧要求数组，需要适配 |

另外，[govermance 自己的 executeAction 方法](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L412) 目前只是模拟执行结果，没有真正调用 `action` 服务。

---

总结一下，你可以这样理解整个架构。

| 模块 | 职责 | 通俗理解 |
|---|---|---|
| metadata | 描述数据结构 | 有哪些数据 |
| govermance | 管理本体、对象、关系、指标和动作定义 | 知道可以做什么 |
| action | 获取动作定义并执行 | 真正去做这件事 |
| 外部业务系统 | 提供实际业务能力 | 完成具体操作 |

完整案例已经补充到 [docs/my-learn/action.md 第 8.3 节](#check)，包含调用时序图、请求数据和两端的源码链接。本次仅补充文档，未修改业务代码。

<a id="debug"></a>

## 9. 本地复验和断点路线

在仓库根目录使用 JDK 17 和 PowerShell 运行[验证脚本](../../action/verify.ps1)。首次运行需要下载依赖。

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\action\verify.ps1
```

本次运行编译了 64 个主源码文件，四组检查均通过。脚本使用临时平台接口声明、[内存仓库替身](../../action/src/test/java/RecoveryCheck.java#L26)和本地回环 HTTP 服务。随机端口在测试结束时关闭。上面的 JSON 用于理解数据流，仓库尚未提供可直接启动的完整平台服务，也没有通过这个脚本验证真实数据库、外部本体服务或异步线程池。

如果只跟一次调试，建议在能加载验证依赖和临时接口的 Java 调试环境中以 `-ea` 运行 [RecoveryCheck.main](../../action/src/test/java/RecoveryCheck.java#L65)，按以下顺序观察。

| 断点 | 看哪个值 | 可以验证什么 |
| --- | --- | --- |
| [首次提交](../../action/src/test/java/RecoveryCheck.java#L187) | `req` | 只有动作名、参数和调用方键，URL 尚未加载 |
| [决定是否回放](../../action/src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java#L54) | `key`、`decision` | 首次为 `query:a` 且无旧记录，第二次提交会命中 `replay` |
| [设备接口返回状态](../../action/src/test/java/RecoveryCheck.java#L123) | `calls` | 执行 `incrementAndGet()` 后依次为 1、2 |
| [判断是否继续重试](../../action/src/main/java/com/example/ontologyaction/action/service/RetryService.java#L24) | `i`、`result.statusCode` | 依次为 `(1,503)`、`(2,200)` |
| [检查返回字段](../../action/src/test/java/RecoveryCheck.java#L189) | `first.result` | `output` 仅有 `value`，原文仍在 `rawOutput` |
| [重复请求断言](../../action/src/test/java/RecoveryCheck.java#L194) | `replay.executionId`、`calls` | 编号相同，设备调用次数仍是 2 |
| [审批后断言](../../action/src/test/java/RecoveryCheck.java#L202) | `pending.executionId`、`calls` | 记录已批准，设备调用次数仍是 2 |

最后试着回答一个问题。**页面显示 `attempts=2`，能证明刚才这次点击访问了两次设备吗？** 还要看 `replay`。第一次点击确实发了两次，第二次回放沿用了同一张工单上的数字。把执行编号、尝试次数和本次是否回放放在一起看，才能解释设备端的请求数量。
