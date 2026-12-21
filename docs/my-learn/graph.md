# 读懂 graph：告警 X 影响了哪个服务？

假设 AI 助手收到一个问题：

> 收到告警 X，帮我看看它影响了哪个服务。你是怎么查到的？

[仓库的测试数据](../../graph/src/test/java/RecoveryCheck.java#L50)里只有两个节点和一条边，已经够回答这个问题了。

```mermaid
flowchart LR
    A["告警 X · Alert<br/>节点编号 1"] -->|"affects · 影响<br/>边编号 9"| B["服务 Y · Service<br/>节点编号 2"]
```

**告警 X 影响了服务 Y。** 依据是编号 9 的 `affects` 关系，它的起点是 X，终点是 Y。仅凭这条关系还无法断定 Y 引发了告警，也无法知道 Y 当前是否健康。

`graph` 做的事可以分成三步。先把业务名称翻译成图数据库认识的标签和字段，再沿关系查找数据，最后把查到的记录整理成页面能画出来的点、线和路径。

- 想看一条请求怎样变成数据库查询，读 [第 2 节](#query)。
- 想看 X 如何一步步找到 Y，读 [第 3 节](#expand)。
- 想知道为什么两条路径只画一条线，读 [第 4 节](#path)。
- 想看图里的数据从哪里来，读 [第 6 节](#mapping)。
- 想在本机验证，直接看 [第 8 节](#debug)。

> 本文基于[视频还原版源码](../../graph/README.md)。下文的预览语句和模拟查询结果来自本地运行，JSON 有删减。测试使用内存客户端返回固定数据，未连接真实 TuGraph。另加的多跳示例会单独标明。

## 1. 一张图里究竟存了什么？

### 1.1 用两张表理解节点和边

把[测试里的三个 Java Map](../../graph/src/test/java/RecoveryCheck.java#L52)摊开看。第一张表记录「有哪些东西」。

| 图内编号 identity | 标签 label | 属性 properties | 人能读懂的意思 |
| --- | --- | --- | --- |
| 1 | Alert | `{"alert_id":"X"}` | 编号为 X 的告警 |
| 2 | Service | `{"service_id":"Y"}` | 编号为 Y 的服务 |

第二张表记录「谁和谁发生了什么关系」。

| 边编号 identity | 名称 label | 起点 src | 终点 dst | 属性 properties |
| --- | --- | --- | --- | --- |
| 9 | affects | 1 | 2 | `{"count":3}` |

手工查一次就能理解遍历。先在第一张表用 `alert_id=X` 查到节点 1。再到第二张表找 `src=1` 的行，读出 `dst=2`。最后回第一张表查节点 2，取得 `service_id=Y`。

这一路跨过 **1 条边**，所以路径长度为 1，也叫「一跳」。`count=3` 只是边的一个属性。测试没有定义它的业务单位，不能把它当作 3 条边或 3 个受影响的服务。

### 1.2 为什么同一条告警有四种写法？

| 看到的值 | 它回答哪个问题 | 在代码中出现的位置 |
| --- | --- | --- |
| `ops_alert` | 业务系统把哪类对象叫作告警？ | 请求的 `objectName` |
| `Alert` | 这类对象在图里用什么标签？ | 映射的 `tgLabel` |
| `X` | 具体是哪一条告警？ | 请求的 `instanceKey`，匹配属性 `alert_id` |
| `1` | 图数据库里这个节点的内部编号是多少？ | 查询结果的 `id`，可用作下一次请求的 `nodeId` |

这些对应关系从两处获得。[对象映射](../../graph/src/main/java/com/ontology/graph/service/ObjectMappingService.java#L27)提供 `ops_alert → Alert → alert_id`，而 `X → 1` 来自实际数据。业务编号和图内编号没有换算公式。

### 1.3 已经有 govermance，为什么还要 graph？

[govermance 的综合视图](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L589)可以展示对象类型之间的关系。`graph` 还可以用这些关系去查具体实例。把两层放在一起看就清楚了。

```mermaid
flowchart TB
    subgraph M["类型层 · 允许怎样关联"]
        A["ops_alert 告警"] -->|affects| S["ops_service 服务"]
    end
    subgraph I["实例层 · 实际关联了谁"]
        X["告警 X"] -->|affects| Y["服务 Y"]
    end
    A -.->|具体的一条告警| X
    S -.->|具体的一个服务| Y
```

| 用户的问题 | 可以从哪里开始读 |
| --- | --- |
| 告警这种对象能关联哪些对象类型？ | [本体图 ontologyGraph](../../graph/src/main/java/com/ontology/graph/service/ObjectQueryService.java#L250) |
| 告警 X 具体关联哪个服务？ | [对象实例查询 query](../../graph/src/main/java/com/ontology/graph/service/ObjectQueryService.java#L182) |
| 图中节点 1 到 2 有哪些路径？ | [路径查询 graphPath](../../graph/src/main/java/com/ontology/graph/impl/GraphQueryServiceDelegateImpl.java#L61) |
| 查完后能否执行一次健康检查？ | [action 的 check 示例](./action.md#check)。需要调用方拿到正确的服务器编号再提交动作，当前图里的 Y 是服务编号，不能直接当成服务器 42 |

上图的 `affects` 关系由[测试显式传入](../../graph/src/test/java/RecoveryCheck.java#L212)。[内置运维配置](../../graph/src/main/java/com/ontology/graph/service/ObjectMappingService.java#L62)包含告警和服务对象，却没有预置这条关系。理解这一点，才能解释为什么本地只有对象映射时不一定能展开邻居。

<a id="query"></a>

## 2. 从一份 JSON 到一条图查询语句

先看[测试里的第一次通用查询](../../graph/src/test/java/RecoveryCheck.java#L170)。它故意把范围填得很大，以便验证限制是否生效。

```json
{
  "queryType": "subgraph",
  "objectName": "ops_alert",
  "instanceKey": "X",
  "depth": 99,
  "limit": 999
}
```

`subgraph` 表示从起点向周围找一片相关数据。`depth` 控制最多跨几条边，`limit` 限制这条查询返回多少行。一次返回的行里可以含多个节点。

```mermaid
flowchart TD
    I["请求 · 从告警 X 出发"] --> P["QueryParser · 翻译名称并限制范围"]
    P --> Q["QueryPlanner · 选择查询策略"]
    Q --> A["TuGraphStorageAdapter · 生成 Cypher"]
    A --> E{"TuGraph 已启用？"}
    E -->|否| V["只返回语句和预览提示"]
    E -->|是| D["TuGraphClient · 执行查询"]
    D --> N["TgResultNormalizer · 整理节点和边"]
    N --> H["QueryService · 记录查询历史"]
    V --> H
```

### 2.1 顺着入口读三行代码

[graphQuery](../../graph/src/main/java/com/ontology/graph/impl/GraphQueryServiceDelegateImpl.java#L27) 把 JSON 转为 [GraphQueryRequest](../../graph/src/main/java/com/ontology/graph/model/dto/GraphQueryRequest.java#L11)。随后进入 [QueryService.execute](../../graph/src/main/java/com/ontology/graph/query/QueryService.java#L23)。下面摘出三行，省略了查找适配器和记录历史的代码。

```java
var ir = parser.parse(req);
var plan = planner.plan(ir);
var r = adapter.execute(req, ir, plan);
```

可以把 `req` 看成用户填写的表单，`ir` 是校对过的查询条件，`plan` 是执行策略，`r` 是最后返回的数据。测试直接调用 `service.execute(req)`，因此不经过最外层的 JSON 包装。

### 2.2 第一步，把业务名称翻译成图里的字段

[QueryParser.parse](../../graph/src/main/java/com/ontology/graph/query/QueryParser.java#L29) 找到[默认运维映射](../../graph/src/main/java/com/ontology/graph/service/ObjectMappingService.java#L57)，把这份请求翻译为下表。

| 条件 | 输入 | 解析后 | 为什么 |
| --- | --- | --- | --- |
| 图名 | 未填 | `intelligent_ops` | 命中对象配置的图 |
| 起点 | `ops_alert` 和 `X` | `Alert` 标签，`alert_id=X` | 用映射里的标签和键字段定位 |
| 最大跳数 | 99 | 5 | 通用查询限制在 1 到 5 |
| 返回行数 | 999 | 500 | 默认 100，范围 1 到 500 |
| 方向 | 未填 | `both` | 沿出边和入边都可查 |
| 节点和边属性 | 未填 | 两者都为 `true` | 请求对象的默认值 |

如果只传 `nodeId="1"`，代码会直接按图内编号查。此时[解析器不会加载对象映射](../../graph/src/main/java/com/ontology/graph/query/QueryParser.java#L52)。[图名的优先级](../../graph/src/main/java/com/ontology/graph/query/QueryParser.java#L60)依次是请求指定、对象配置、本体配置、客户端默认图。跨请求复用节点编号时，最好把图名也一起带上。

### 2.3 第二步，决定怎么查

[QueryPlanner.plan](../../graph/src/main/java/com/ontology/graph/query/QueryPlanner.java#L7) 给本次请求选择 `TUGRAPH` 和 `variable_length`，意思是查询长度可变的路径。代码还做了个粗略估算。

- 没有限制边类型，假设每一步有 10 种选择。
- 最多走 5 步，估算值为 `10 × 10 × 10 × 10 × 10 = 100000`。
- 超过 10000，`planNote` 提醒缩小范围。

这个估算没有读取数据库统计信息。即使测试图里只有两个点，也会出现同样的提示。`LIMIT 500` 仍然生效。

### 2.4 第三步，读懂生成的 Cypher

Cypher 是这里用来描述图查询的语言。[适配器拼接语句](../../graph/src/main/java/com/ontology/graph/query/TuGraphStorageAdapter.java#L70)后，本地运行得到下面的内容，已换行。

```cypher
MATCH p=(a:Alert)-[*1..5]-(b)
WHERE a.alert_id=$key
RETURN p
LIMIT 500
```

| 语句片段 | 用例子读出来 |
| --- | --- |
| `(a:Alert)` | 找一个告警节点，暂时叫它 a |
| `a.alert_id=$key` | 只要告警编号为 X 的节点。参数单独传 `{"key":"X"}` |
| `-[*1..5]-` | 向任一方向走 1 到 5 跳，边的类型不限 |
| `(b)` | 走到的终点叫 b，这里没有限定必须是服务 |
| `p=... RETURN p` | 返回整条路径，包括途中经过的点和边 |
| `LIMIT 500` | 最多取 500 行路径，整理后节点数可能不同 |

如果只想找**告警直接影响的服务**，可以把问题问得更具体。下面是按源码推演的请求，假设图里存在 `affects` 边。

```json
{
  "queryType": "neighbors",
  "objectName": "ops_alert",
  "instanceKey": "X",
  "direction": "forward",
  "edgeTypes": ["affects"],
  "nodeLabels": ["ops_service"],
  "depth": 1,
  "limit": 10
}
```

[名称翻译](../../graph/src/main/java/com/ontology/graph/query/QueryParser.java#L66)会把 `ops_service` 变成 `Service`。找不到 `affects` 的映射时保留原名。生成的查询相当于：

```cypher
MATCH p=(a:Alert)-[:affects*1..1]->(b)
WHERE a.alert_id=$key AND (b:Service)
RETURN p LIMIT 10
```

现在只沿 `affects` 出边走一步，终点还必须是服务。如果改成多跳，`nodeLabels` 限制的是终点 b，边类型约束则应用于路径中的每一跳。

### 2.5 为什么接口成功，却没有查到 Y？

先看原始 `subgraph` 请求的本地运行结果。这里只摘出关键字段。

```json
{
  "queryType": "subgraph",
  "graph": "intelligent_ops",
  "executed": false,
  "generatedCypher": "MATCH p=(a:Alert)-[*1..5]-(b) WHERE a.alert_id=$key RETURN p LIMIT 500",
  "nodes": [],
  "edges": [],
  "warnings": ["TuGraph 未启用，仅预览"]
}
```

[默认配置](../../graph/src/main/java/com/ontology/graph/config/TuGraphProperties.java#L12)关闭 TuGraph。[执行前的判断](../../graph/src/main/java/com/ontology/graph/query/TuGraphStorageAdapter.java#L118)让代码在生成语句后直接返回。这里还没有向图数据库提问，所以不能回答「X 没有影响任何服务」。

如果从[委托层](../../graph/src/main/java/com/ontology/graph/impl/GraphDelegateHelper.java#L48)调用，先看外层 `success`，再看 `data.executed`。即使前者为 `true`，后者也可能是 `false`。下一节换用测试里的内存客户端，实际走一遍结果处理逻辑。

<a id="expand"></a>

## 3. 告警 X 怎样找到服务 Y？从对象关系逐层展开

第 2 节让图数据库一次找出路径。这里看另一条入口 [ObjectQueryService.query](../../graph/src/main/java/com/ontology/graph/service/ObjectQueryService.java#L182)。它先问「告警能沿哪些关系走」，再查「X 沿这条关系能走到谁」。这份允许走的关系清单，代码里叫 `skeleton`，也就是关系骨架。

### 3.1 关系清单从哪里来？graph 怎样接入 govermance？

```mermaid
sequenceDiagram
    participant C as 调用方
    participant G as graph
    participant M as 本体服务
    participant T as TuGraph
    C->>G: ops_alert，实例 X
    G->>M: 请求告警周围的对象和关系
    M-->>G: 告警通过 affects 关联服务
    G->>T: 查 alert_id 为 X 的节点
    T-->>G: 节点 1
    G->>T: 从节点 1 沿 affects 查 Service
    T-->>G: 边 9 和节点 2
    G-->>C: 告警 X 影响服务 Y
```

这是配置齐全时的调用示意，图中省略了映射加载和第二层回查。可以沿两组代码核对接口。

| graph 想知道什么 | 客户端如何取数据 | 对照治理端 |
| --- | --- | --- |
| 有哪些本体、对象和关系？ | [listOntologies、listObjects、listRelations](../../graph/src/main/java/com/ontology/graph/service/OntologyModelClient.java#L94) 分页读取，再[生成对象和关系映射](../../graph/src/main/java/com/ontology/graph/service/ObjectMappingService.java#L103) | [govermance 学习文档](./govermance.md)中的对象和关系定义 |
| 从告警出发可以沿哪些关系走？ | [relationExplore](../../graph/src/main/java/com/ontology/graph/service/OntologyModelClient.java#L139) 调用 [graphData](../../graph/src/main/java/com/ontology/graph/service/OntologyModelClient.java#L109)，读取 `objects`、`edges` 和 `relations` | [OntologyStorageService.getGraphData](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L589) |

按[默认接口前缀](../../graph/src/main/java/com/ontology/graph/config/OntologyDemoProperties.java#L16)和[请求构造逻辑](../../graph/src/main/java/com/ontology/graph/service/OntologyModelClient.java#L57)，假设本体 ID 为 `intelligent_ops`，请求示意如下。

```http
POST /api/v1/ontologies/graph-data?ontologyName=intelligent_ops
Content-Type: application/json

{
  "nodeType": "object",
  "nodeName": "ops_alert",
  "depth": 2,
  "direction": "both",
  "filterType": "object"
}
```

注意请求里没有 `X`，因为现在查的是类型关系。客户端传入的是 [om.getOntologyId()](../../graph/src/main/java/com/ontology/graph/query/SubgraphExecutor.java#L52)，查询参数却叫 `ontologyName`。接入时需核对服务端对名称和 ID 的处理，不能只凭方法名就认定两个服务已联通。

本地验证时，[测试直接构造关系清单](../../graph/src/test/java/RecoveryCheck.java#L209)，跳过网络调用。传给 [executeWithSkeleton](../../graph/src/main/java/com/ontology/graph/query/SubgraphExecutor.java#L65) 的两份输入可以写成：

```json
{
  "objectName": "ops_alert",
  "instanceKey": "X"
}
```

```json
[
  {"from": "ops_alert", "name": "affects", "to": "ops_service"}
]
```

只有第一份输入时，`X` 告诉我们起点在哪里。第二份输入才告诉程序下一步沿什么边、找什么类型的邻居。

### 3.2 按实际运行顺序拆开三条语句

**第一条，找到起点。** [根节点查询](../../graph/src/main/java/com/ontology/graph/query/SubgraphExecutor.java#L93)使用参数 `key="X"`。

```cypher
MATCH (n:Alert) WHERE n.alert_id = $key RETURN n LIMIT 1
```

拿到节点 1。程序把它放进待处理队列，标为第 0 层。后续查邻居时用内部编号 1。

**第二条，从告警找服务。** [关系方向判断](../../graph/src/main/java/com/ontology/graph/query/SubgraphExecutor.java#L133)发现告警是 `from`，所以[拼接出边查询](../../graph/src/main/java/com/ontology/graph/query/SubgraphExecutor.java#L164)，参数 `id=1`。

```cypher
MATCH (n)-[e:affects]->(m:Service)
WHERE id(n)=$id RETURN e,m LIMIT 100
```

返回边 9 和服务节点 2。节点 2 第一次出现，把它加入队列，标为第 1 层。到这一步已经找到了答案 Y。

**第三条，从服务往回看。** 测试没有限定方向，对象查询默认最多展开两层。此时服务位于关系的 `to` 一侧，所以这次的箭头朝左，参数 `id=2`。

```cypher
MATCH (n)<-[e:affects]-(m:Alert)
WHERE id(n)=$id RETURN e,m LIMIT 100
```

在只有 X、Y 的图上，反查应回到 X。[测试替身](../../graph/src/test/java/RecoveryCheck.java#L74)对所有包含 `RETURN e,m` 的语句都固定返回边 9 和节点 2。因此它能验证生成了反向查询、重复数据没有重复画出来，无法验证真实数据库是否正确反查到 X。

| 处理时刻 | 等待处理的节点 | 已发现的节点 | 唯一边 |
| --- | --- | --- | --- |
| 查到起点 | 1 | 1 | 无 |
| 处理完 1 | 2 | 1、2 | 9 |
| 处理完 2 | 空 | 1、2 | 9 |

这种先处理离起点最近的点，再处理下一层的方式叫**广度优先搜索**。[队列和 visited 集合](../../graph/src/main/java/com/ontology/graph/query/SubgraphExecutor.java#L119)负责记录待处理和已经发现的节点。[新增节点入队](../../graph/src/main/java/com/ontology/graph/query/SubgraphExecutor.java#L183)前还要检查编号，防止绕圈。该分支有 150 个节点的保护上限，单次邻居查询还会按剩余空间缩小 `LIMIT`。

### 3.3 哪些字段才是页面画图需要的？

下面是本次对象查询的关键结果。画图时先用 `nodes` 画两个点，再用 `edges` 的 `source` 和 `target` 连线。

```json
{
  "graph": "intelligent_ops",
  "executed": true,
  "rootNodeId": "1",
  "nodes": [
    {"id":"1","label":"Alert","objectName":"ops_alert","properties":{"alert_id":"X"}},
    {"id":"2","label":"Service","objectName":"ops_service","properties":{"service_id":"Y"}}
  ],
  "edges": [
    {"id":"9","source":"1","target":"2","label":"affects","properties":{"count":3}}
  ]
}
```

这里的 `relations` 与 `edges` 很容易混淆。[关系说明](../../graph/src/main/java/com/ontology/graph/query/SubgraphExecutor.java#L148)在查邻居之前就会添加。本次运行有两条说明，一条 OUT，一条 IN，描述从两端看同一种关系。实际查出的 `edges` 只有一条。判断 Y 是否确实受影响，要看实例边和端点，不能只看类型说明。

**如果只想查一层**，在 [ObjectQueryRequest](../../graph/src/main/java/com/ontology/graph/model/dto/ObjectQueryRequest.java#L7) 里填 `maxDepth=1`，服务 Y 仍会出现在结果中，到它这一层就不再继续查。注意第 2 节通用查询的参数名是 `depth`。

<a id="path"></a>

## 4. 已经知道节点 1 和 2，怎么查它们之间的路径？

[测试的 PATH 分支](../../graph/src/test/java/RecoveryCheck.java#L192)复用第 2 节的请求对象，设置起点、终点并关闭边属性。下方保留影响本次查询的字段。

```json
{
  "queryType": "PATH",
  "sourceNodeId": "1",
  "targetNodeId": "2",
  "depth": 99,
  "limit": 999,
  "includeEdgeProps": false
}
```

本次输出的查询语句为：

```cypher
MATCH p=(a)-[*1..5]-(b)
WHERE id(a)=$start AND id(b)=$target
RETURN p ORDER BY length(p) LIMIT 500
```

参数 `start=1`、`target=2`。`ORDER BY length(p)` 把短路径放前面，结果仍可能包含多条长短不同的路径。若要查第 3 节的实际运维图，建议显式传 `"graph":"intelligent_ops"`。测试中按编号查询绕过了对象映射，落在 `default` 图，内存客户端又忽略图名，因而仍能返回相同数据。

### 4.1 为什么两条路径只画出一条线？

[MemoryClient](../../graph/src/test/java/RecoveryCheck.java#L74)故意返回两行完全相同的路径。看 [TuGraphStorageAdapter 的循环](../../graph/src/main/java/com/ontology/graph/query/TuGraphStorageAdapter.java#L126)，每一行被处理了两次。

```mermaid
flowchart TD
    R["两行相同的路径 1 → 9号边 → 2"] --> G["所有行共用一份图"]
    R --> P["每一行单独整理成路径"]
    G --> N["nodes 保留 1、2"]
    G --> E["edges 保留 9"]
    P --> P1["paths 第 1 项 · 长度 1"]
    P --> P2["paths 第 2 项 · 长度 1"]
```

[结果整理器](../../graph/src/main/java/com/ontology/graph/service/TgResultNormalizer.java#L17)递归展开列表。含 `src` 和 `dst` 的对象按边处理。节点有 ID 时按「ID + 标签」去重，边按 ID 去重。边没有 ID 时使用「起点:标签:终点」组合。路径列表则按返回行逐项追加。

| 字段 | 本次实测 | 原因 |
| --- | --- | --- |
| `nodes.size()` | 2 | 相同的告警和服务各画一次 |
| `edges.size()` | 1 | 两次出现的边 ID 都为 9 |
| `paths.size()` | 2 | 返回两行，未对路径整体去重 |
| `paths[0].nodeIds` | `["1","2"]` | 按本行节点出现顺序整理 |
| `paths[0].length` | 1 | 代码取本行整理后的边数 |
| `edges[0].properties` | `{}` | `includeEdgeProps=false` 隐藏了 `count=3`，仍保留边本身 |

因此要回答「受影响的服务有几个」，应对符合条件的服务节点去重计数。本例答案是 **1 个服务**。用 `paths.size()` 会误报为 2，用 `count` 则会误报为 3。

## 5. 换个问题，该选哪个查询入口？

下面新增两个节点做纸上推演。假设服务 Y 依赖数据库 D，团队 T 负责服务 Y。后两条边不在本地测试数据里。

```mermaid
flowchart LR
    X["告警 X"] -->|affects| Y["服务 Y"]
    Y -->|depends_on| D["数据库 D"]
    T["团队 T"] -->|owns| Y
```

从 Y 出发，`forward` 沿箭头去 D，`backward` 逆着箭头去 X 和 T，`both` 三者都能到。从 X 找团队 T 需要两跳，先顺着 `affects` 到 Y，再逆着 `owns` 到 T。仅把 `forward` 的深度从 1 提到 5 也到不了 T。

| 具体问题 | [类型与默认深度](../../graph/src/main/java/com/ontology/graph/query/QueryType.java#L6) | 入口及关键区别 |
| --- | --- | --- |
| 按本体定义，X 直接关联哪些对象？ | `direct-relations`，1 | [graphDirectRelations](../../graph/src/main/java/com/ontology/graph/impl/GraphQueryServiceDelegateImpl.java#L37)。业务键模式调用关系骨架展开，固定一层 |
| 图里与 Y 相邻的点有哪些？ | `neighbors`，1 | [graphNeighbors](../../graph/src/main/java/com/ontology/graph/impl/GraphQueryServiceDelegateImpl.java#L73)。若明确传入更大深度，普通查询分支仍使用该深度 |
| X 周围两跳内有哪些关联？ | `subgraph`，2 | [graphSubgraph](../../graph/src/main/java/com/ontology/graph/impl/GraphQueryServiceDelegateImpl.java#L49)。把多条路径汇总为节点和边 |
| 已知 X 和 T 的图内编号，怎么走过去？ | `path`，3 | [graphPath](../../graph/src/main/java/com/ontology/graph/impl/GraphQueryServiceDelegateImpl.java#L61)。需要起终点编号，额外整理 `paths` |

专用入口只在 `queryType` 为空时填默认值。另一个细节是 [direct-relations 分支](../../graph/src/main/java/com/ontology/graph/query/TuGraphStorageAdapter.java#L49)只有命中对象映射时才使用骨架。直接传 `nodeId` 时走通用语句，深度固定为 1。因此两种起点即使指向同一个节点，查询依据也可能不同。

<a id="mapping"></a>

## 6. 图里的数据从哪里来？把一行就职记录变成一条边

前文的告警图由测试直接提供。仓库还提供了另一组独立的[人员、公司和就职关系示例](../../graph/src/main/java/com/ontology/graph/service/OntologyService.java#L24)，可以用来学习如何生成写入语句。

先分清两个名字很像的服务。

| 服务 | 输入 | 输出 |
| --- | --- | --- |
| [ObjectMappingService](../../graph/src/main/java/com/ontology/graph/service/ObjectMappingService.java#L95) | 业务对象 `ops_alert` | 查询要用的图名、标签 `Alert` 和键字段 `alert_id` |
| [DataMappingService](../../graph/src/main/java/com/ontology/graph/service/DataMappingService.java#L25) | 一行源数据和一份字段定义 | 转换后的属性、参数和创建节点或边的语句 |

### 6.1 先看一个字段怎么算出来

[测试创建临时 Person 类](../../graph/src/test/java/RecoveryCheck.java#L106)，给 `age` 配了表达式 `n + 1`，类型为 INT，且必填。输入行是 `{"n":7,"s":" abc "}`。

```mermaid
flowchart LR
    A["读入 n=7"] --> B["计算 n+1 得到 8"]
    B --> C["转成 INT"]
    C --> D["mappedProperties.age = 8"]
    D --> E["生成 CREATE 语句供预览"]
```

[字段处理循环](../../graph/src/main/java/com/ontology/graph/service/DataMappingService.java#L34)逐个求值，空值尝试默认值，必填或主键仍为空时标记失败。转换成功就生成 `p0`、`p1` 等参数。某个字段失败时可以从 `fieldMappings` 和 `warnings` 找到原因。

这里用的是 [ExpressionEvaluator](../../graph/src/main/java/com/ontology/graph/service/ExpressionEvaluator.java#L23)。仓库还有一个 [FieldExpressionEvaluator](../../graph/src/main/java/com/ontology/graph/expression/FieldExpressionEvaluator.java) 处理部分 SQL 风格的单行表达式。例如 [表达式测试](../../graph/src/test/java/RecoveryCheck.java#L87) 中 `UPPER(TRIM(s))` 把带空格的字符串变成 `ABC`，`ROUND((n+1)*2/3,2)` 得到 `5.33`。这两套表达式要按调用位置区分。

### 6.2 再把两个已经存在的点连起来

假设图里已经有 Alice 和 ACME。现在录入「Alice 从 2018 年开始在 ACME 工作」。把[测试的就职数据](../../graph/src/test/java/RecoveryCheck.java#L130)写成请求如下。

```json
{
  "ontologyClassId": "seed-worksat",
  "mode": "PREVIEW",
  "sourceData": {
    "personId": "Alice",
    "companyId": "ACME",
    "sinceYear": 2018
  }
}
```

[WorksAt 定义](../../graph/src/main/java/com/ontology/graph/service/OntologyService.java#L51) 指定起点为 Person、终点为 Company，边标签为 `works_at`。[端点查找](../../graph/src/main/java/com/ontology/graph/service/DataMappingService.java#L90)读取两端各自的主键字段，碰巧都叫 `name`。

```mermaid
flowchart LR
    A["person<br/>name = Alice"] -->|"works_at<br/>since_year = 2018"| B["company<br/>name = ACME"]
```

实际生成的 [创建边语句](../../graph/src/main/java/com/ontology/graph/service/DataMappingService.java#L65) 和参数如下。

```cypher
MATCH (a:person {name: $a}), (b:company {name: $b})
CREATE (a)-[r:works_at {personId: $p0, companyId: $p1, since_year: $p2}]->(b)
RETURN r
```

```json
{"a":"Alice","b":"ACME","p0":"Alice","p1":"ACME","p2":2018}
```

为什么 Alice 出现两次？`$a` 用来找到已有的人，`$p0` 写入边的 `personId` 属性。`$p2` 则体现了字段改名，输入的 `sinceYear` 最后存为 `since_year`。

这里有三个不同层次的判断。

1. `valid=true` 表示字段映射通过，无法证明数据库里已经存在两端节点。
2. [默认 PREVIEW](../../graph/src/main/java/com/ontology/graph/model/dto/MappingTestRequest.java#L12) 只生成语句。本次运行的 `executionResult=null`，没有写库。
3. [EXECUTE 且校验通过](../../graph/src/main/java/com/ontology/graph/service/DataMappingService.java#L81)才会调用客户端。真实图里如果任一端匹配不到，`MATCH` 就找不到可连的点。生成的是 `CREATE`，重复执行前还要考虑重复建边的问题。

## 7. 读其他入口时，先看它接收什么数据

| 需求 | 代码入口 | 数据例子和注意事项 |
| --- | --- | --- |
| 同时查多个业务编号 | [batchQuery](../../graph/src/main/java/com/ontology/graph/service/ObjectQueryService.java#L186) | `objectNames=["ops_alert"]` 配 `instanceKeys=["X","X","Y"]`，去重后查两次。第二次查的是告警 Y，因为只给了一个对象名。`totalKeys=2` 不代表命中两个实例 |
| 画布上选择起点、过滤条件和展开方向 | [Render2TgService](../../graph/src/main/java/com/ontology/graph/service/Render2TgService.java#L34) 和 [TgCypherGenerator](../../graph/src/main/java/com/ontology/graph/service/TgCypherGenerator.java#L48) | [画布测试](../../graph/src/test/java/RecoveryCheck.java#L151)将 `O'Brien` 作为独立参数，`IN` 和深度 2 生成 `<-[r*1..2]`。这里允许的展开深度是 1 到 10，填 11 会报错。第 2 节通用入口则把 99 限制为 5 |
| 按故障关系查实例 | [FaultGraphService.instantiate](../../graph/src/main/java/com/ontology/graph/service/FaultGraphService.java#L107) | 先取故障图，把对象 ID 转成名称，提取关系清单，再复用第 3 节的展开器。得到关联路径后仍需其他证据判断根因 |
| 使用对象查询 V2 | [queryV2](../../graph/src/main/java/com/ontology/graph/service/ObjectQueryServiceV2.java#L92) 和 [路由配置](../../graph/src/main/java/com/ontology/graph/config/RouterProperties.java) | 普通对象走 `CYPHER` 分支。匹配 API SQL 规则的对象走 `APISQL`，调用[脚本执行器](../../graph/src/main/java/com/ontology/graph/service/ApiSqlScriptExecutor.java)，将返回实体整理为根节点 |
| 查看之前生成的语句 | [QueryHistoryService](../../graph/src/main/java/com/ontology/graph/service/QueryHistoryService.java#L19) | `history.json` 按时间倒序最多保留 200 条。通用查询记录 `PREVIEW`、`SUCCESS` 或 `ERROR`。解析发生在 [try 之前](../../graph/src/main/java/com/ontology/graph/query/QueryService.java#L25)，缺少参数等解析错误可能没有历史 |

### 配置和数据分别放在哪里？

[JsonFileStore](../../graph/src/main/java/com/ontology/graph/storage/JsonFileStore.java) 管理本地文件。要排查「改了模型为什么查询没变」，先确认修改的是哪一份配置。

| 位置 | 里面是什么 | 什么时候查看 |
| --- | --- | --- |
| [ontology.json](../../graph/src/main/java/com/ontology/graph/service/OntologyService.java#L20) | 本地类和字段定义 | 检查 Alice 就职记录如何生成写入语句 |
| [object-mapping.json](../../graph/src/main/java/com/ontology/graph/service/ObjectMappingService.java#L25) | 业务对象、图标签、键字段和关系名称的映射 | 检查 `ops_alert` 为什么查到 `Alert`。文件缺失时生成默认配置，配置远程服务后会追加远程映射，[查找时取第一个匹配项](../../graph/src/main/java/com/ontology/graph/model/mapping/ObjectMappingConfig.java#L14) |
| [tugraph-config.json](../../graph/src/main/java/com/ontology/graph/service/SystemConfigService.java#L21) | 动态连接配置 | [动态配置优先](../../graph/src/main/java/com/ontology/graph/service/TuGraphClient.java#L34)，不要把含凭据的配置提交到仓库 |
| [TuGraph 会话](../../graph/src/main/java/com/ontology/graph/service/TuGraphClient.java#L101) | 真正执行参数化查询的地方 | 核对连接、图名和实际节点数据。前三个文件不能代替实例数据 |

本体信息还有[客户端缓存](../../graph/src/main/java/com/ontology/graph/service/OntologyModelClient.java#L40)，[默认有效期](../../graph/src/main/java/com/ontology/graph/config/OntologyDemoProperties.java#L22)为 120000 毫秒。对象选择列表有[单独的 60 秒缓存和刷新入口](../../graph/src/main/java/com/ontology/graph/service/ObjectQueryService.java#L43)。上游改完定义后，先确认本地映射和缓存是否仍指向旧配置。

<a id="debug"></a>

## 8. 本地复验和排查

### 8.1 不连接图数据库，怎样看到这些结果？

在仓库根目录用 JDK 17、PowerShell 和 `curl.exe` 运行[验证脚本](../../graph/verify.ps1)。首次运行需要下载缺少的依赖。

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File graph/verify.ps1
```

本次运行通过，控制台最后显示：

```text
Compiled 82 main files with temporary platform declarations
Passed Spring wiring, expressions, CRUD, mapping, preview, history, delegates, graph traversal, batch and cache checks
```

脚本默认只打印检查结论。想逐项查看数据，可以在配好依赖和临时平台接口的 Java 调试环境里，以 `-ea` 运行 [RecoveryCheck.main](../../graph/src/test/java/RecoveryCheck.java#L83)，在下表的断点查看变量。也可以在断点处求值 `GraphDelegateHelper.toJson(result)`，按表格替换变量名。

| 断点 | 变量 | 预期看到什么 |
| --- | --- | --- |
| [映射完成](../../graph/src/test/java/RecoveryCheck.java#L133) | `edge` | `works_at` 的 CREATE 语句、5 个参数，尚未执行 |
| [解析完成](../../graph/src/test/java/RecoveryCheck.java#L178) | `ir` | `depth=5`、`limit=500` |
| [通用查询预览](../../graph/src/test/java/RecoveryCheck.java#L181) | `result` | 图名 `intelligent_ops`，`executed=false` |
| [两节点路径](../../graph/src/test/java/RecoveryCheck.java#L204) | `result` | 图名 `default`，2 个点、1 条边、2 条路径 |
| [按对象关系展开](../../graph/src/test/java/RecoveryCheck.java#L218) | `sub` | 根节点 1，服务 Y，边属性 `count=3`，三条查询语句 |

测试使用[临时数据目录](../../graph/src/test/java/RecoveryCheck.java#L84)，[结束时删除测试文件](../../graph/src/test/java/RecoveryCheck.java#L230)。它验证了本地逻辑和模拟返回的整理过程，真实平台路由、TuGraph 对语句的支持、远程本体服务、BER 和外部 Python 脚本仍需单独联调。

### 8.2 页面没有连线，先查哪个字段？

| 观察到的现象 | 下一步 |
| --- | --- |
| `success=false` | 先看 `message`。例如 [PATH 缺少终点](../../graph/src/main/java/com/ontology/graph/query/QueryParser.java#L45) 在查询前就被拒绝 |
| `success=true`，`executed=false` | 看 `warnings` 和 `generatedCypher`，确认是否只做了预览 |
| 对象查询已执行，提示「没有匹配实例」 | 看 [根节点条件](../../graph/src/main/java/com/ontology/graph/query/SubgraphExecutor.java#L109)，核对图名、标签、键字段和值 |
| 只有 X，没有边，生成的语句只有根节点查询 | 查看 [关系来源](../../graph/src/main/java/com/ontology/graph/query/SubgraphExecutor.java#L45)。未配置远程服务且未传入骨架时，关系清单为空。还需检查方向、另一端对象的映射和警告 |
| 有边查询却没有 Y | 对照边名 `affects`、箭头方向、目标标签 `Service` 和实际数据。关系说明存在并不保证命中实例 |
| 能画线，属性却是空对象 | 看 `includeEdgeProps`。第 4 节就是主动关闭了边属性 |

回到开头的问题。如果手里只有第 2 节的预览，最多能说「已经生成了查询」。拿到第 3 节那条从节点 1 指向节点 2 的 `affects` 边，结合两个节点的业务键，才有依据回答「告警 X 影响了服务 Y」。
