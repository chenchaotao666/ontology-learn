# govermance 给 AI 助手返回什么内容？这些内容从哪里来？

假设用户问 AI 助手：

> 帮我统计一下华东地区的订单金额合计是多少？

先看整个过程。

```mermaid
sequenceDiagram
    participant U as 用户
    participant AI as AI 助手
    participant G as govermance
    participant DB as 业务数据库
    U->>AI: 华东地区的订单金额合计是多少？
    AI->>G: 订单金额怎么算？
    G-->>AI: 排除已删除订单，对 order_amt 求和
    AI->>G: 区域在哪，订单怎么连到客户？
    G-->>AI: 客户的 region 字段，两张表通过 cust_sk 关联
    AI->>DB: 关联订单和客户，筛选华东并求和
    DB-->>AI: 598
    AI-->>U: 华东两笔订单合计 598 元
```

图中为了方便理解，把 govermance 的返回结果写成了自然语言：

> 排除已删除订单，对 order_amt 求和。

实际上，**govermance 返回的是结构化 JSON 数据，这些数据来自之前存入 OpenSearch 的本体定义。AI 助手负责理解这些 JSON 数据。**

我们把整个过程拆开来看。

## 一、govermance 返回的数据从哪里来？

还记得之前 [metadata](metadata.md) 生成的 [retail.yaml](retail.yaml) 吗？

这个例子里的业务定义就来自这份文件。

```mermaid
flowchart TD
    A["sample.sql 数据库表结构和样本"] --> B["metadata 提取元数据"]
    B --> C["retail.yaml"]
    C --> D["格式适配及导入"]
    D --> E["govermance"]
    E -->|保存定义| F[("OpenSearch")]
    F --> G["ontology_object 对象定义"]
    F --> H["ontology_relation 关系定义"]
    F --> I["ontology_metric 指标定义"]
    J["AI 助手"] -->|调用查询接口| E
    F -->|读取定义| E
    E -->|返回 JSON 数据| J
    style F fill:#dae8fc,stroke:#6c8ebf
    style J fill:#fff2cc,stroke:#d6b656
    style E fill:#d5e8d4,stroke:#82b366
```

可以理解为，govermance 提前把业务知识存进 OpenSearch，等 AI 需要的时候再查询出来。

| AI 想知道什么 | govermance 查哪个索引 | 能拿到什么 |
| --- | --- | --- |
| 订单金额怎么算？ | `ontology_metric` | 求和公式、过滤条件 |
| 订单表叫什么？区域在哪一列？ | `ontology_object` | 真实表名、字段名、字段含义 |
| 订单和客户怎么关联？ | `ontology_relation` | 关联字段、连接条件 |

下面的调用参数用 JSON 展示，便于对照 Java 方法的入参。响应根据实际模型和离线接口返回值简化，省略了请求 ID、时间戳等字段。示例用内存模拟 OpenSearch，实际导入前还需要适配 YAML 结构，详见文末的实验。

## 二、第一次交互：订单金额怎么算？

```mermaid
sequenceDiagram
    participant AI as AI 助手
    participant G as govermance
    participant OS as OpenSearch
    AI->>G: 查询订单金额指标
    G->>OS: 查询 ontology_metric 索引
    OS-->>G: 返回指标定义
    G-->>AI: 返回指标 JSON
```

### 2.1 AI 助手发送什么？

假设 AI 已经通过[指标列表](../../govermance/src/main/java/com/ontology/impl/OntologyMetricServiceDelegateImpl.java#L21)找到了订单金额对应的指标名称。

```json
{
  "ontologyName": "retail",
  "metricName": "sales_order_order_amt"
}
```

对应源码：[getMetric()](../../govermance/src/main/java/com/ontology/impl/OntologyMetricServiceDelegateImpl.java#L51)。下面是其中负责查询和返回结果的代码。

```java
return found(
    storage.getMetric(
        getMetricIdByName(storage, metricName)
    ),
    "Metric"
);
```

### 2.2 govermance 去哪里查询？

先根据指标名称找到指标 ID，再从 OpenSearch 的 `ontology_metric` 索引中读取指标定义。

- [getMetricIdByName() 根据名称查 ID](../../govermance/src/main/java/com/ontology/impl/DelegateHelper.java#L54)
- [OntologyStorageService.getMetric() 读取指标](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L264)
- [OpenSearchStorageService.get() 获取文档](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L115)

### 2.3 govermance 返回什么给 AI？

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "name": "sales_order_order_amt",
    "displayName_CN": "订单金额",
    "type": "MEASURE",
    "expression": "SUM(order_amt)",
    "filter": "is_del_flg = 0",
    "time_grain": "DAY",
    "dimensions": ["customer", "product"],
    "properties": {
      "agg": "SUM",
      "object": "sales_order",
      "raw_column": "order_amt",
      "std_type": "DOUBLE"
    }
  }
}
```

`code` 和 `message` 来自[接口响应封装](../../govermance/src/main/java/com/ontology/common/ApiResponse.java)。`data` 里的这些业务字段可以直接在 [retail.yaml 第 745 行](retail.yaml#L745)找到。

### 2.4 AI 看到了什么？

| JSON 字段 | 返回值 | AI 理解的含义 |
| --- | --- | --- |
| displayName_CN | 订单金额 | 找到了需要的指标 |
| expression | `SUM(order_amt)` | 对订单金额求和 |
| filter | `is_del_flg = 0` | 排除已删除订单 |
| properties.object | sales_order | 数据来自订单对象 |
| properties.raw_column | order_amt | 原始数据库字段 |
| dimensions | customer、product | 可以按客户、商品分析 |
| time_grain | DAY | 时间粒度为天 |

于是 AI 可以先写出一部分 SQL。这里的 `???` 表示还不知道真实表名。

```sql
SELECT SUM(order_amt)
FROM ???
WHERE is_del_flg = 0
```

但是此时还有三个问题：

- 真实数据库表名是什么？
- 华东地区对应哪个字段？
- 订单怎么和客户关联？

所以需要继续查询。

## 三、第二次交互：区域在哪里？订单怎么关联客户？

这一次实际上可以拆成三个查询操作。

```mermaid
sequenceDiagram
    participant AI as AI 助手
    participant G as govermance
    participant OS as OpenSearch
    AI->>G: 查询 sales_order 对象
    G->>OS: ontology_object
    OS-->>G: 订单对象定义
    G-->>AI: 真实表名 fact_sales_order
    AI->>G: 查询 customer 对象
    G->>OS: ontology_object
    OS-->>G: 客户对象定义
    G-->>AI: 表名 dim_customer 及 region 字段
    AI->>G: 查询订单与客户的关系
    G->>OS: 读取对象和 ontology_relation 中的关系
    OS-->>G: 返回对象和关系定义
    G-->>AI: 返回路径和 JOIN 关联条件
```

### 3.1 查询订单对象

调用参数：

```json
{
  "ontologyName": "retail",
  "objectName": "sales_order"
}
```

govermance 返回（简化）：

```json
{
  "code": 200,
  "data": {
    "name": "sales_order",
    "displayName_CN": "销售订单事实表",
    "type": "TRANSACTION",
    "properties": {
      "raw_table": "fact_sales_order"
    },
    "fields": [
      {
        "name": "order_amt",
        "data_type": "DOUBLE",
        "description": "订单金额"
      }
    ]
  }
}
```

数据来源：[retail.yaml 第 333 行](retail.yaml#L333)。相关源码：[getObject()](../../govermance/src/main/java/com/ontology/impl/OntologyObjectServiceDelegateImpl.java#L46)。

AI 现在知道了，业务对象叫 `sales_order`，数据库里真正的表名是 **`fact_sales_order`**。

### 3.2 查询客户对象

调用参数：

```json
{
  "ontologyName": "retail",
  "objectName": "customer"
}
```

govermance 返回（简化）：

```json
{
  "code": 200,
  "data": {
    "name": "customer",
    "displayName_CN": "客户维度表",
    "properties": {
      "raw_table": "dim_customer"
    },
    "fields": [
      {
        "name": "region",
        "displayName_CN": "所属区域",
        "data_type": "STRING",
        "description": "所属区域",
        "properties": {
          "raw_column": "region",
          "physical_type": "VARCHAR(64)",
          "sample_values": ["华东", "华北"]
        }
      }
    ]
  }
}
```

数据来源：[customer 对象定义](retail.yaml#L5)、[region 字段定义](retail.yaml#L138)。

AI 现在知道了，客户表叫 `dim_customer`，区域字段是 `region`，样本中有“华东”和“华北”。结合用户指定的“华东”，就能生成过滤条件：

```sql
WHERE dim_customer.region = '华东'
```

### 3.3 查询订单与客户之间的关系

在 `retail` 本体内调用[路径查询接口](../../govermance/src/main/java/com/ontology/impl/OntologyFaultSubgraphServiceDelegateImpl.java#L39)，传入以下参数：

```json
{
  "sourceNode": "sales_order",
  "targetNode": "customer"
}
```

相关源码：[queryPathFind()](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L520)、[路径搜索逻辑](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L552)。

govermance 返回（简化，ID 为示意值）：

```json
{
  "code": 200,
  "data": {
    "pathCount": 1,
    "paths": [
      {
        "length": 1,
        "steps": [
          {
            "name": "sales_order_references_customer",
            "from": "102",
            "to": "101",
            "join_condition": "fact_sales_order.cust_sk = dim_customer.cust_sk",
            "from_columns": ["cust_sk"],
            "to_columns": ["cust_sk"],
            "join_type": "INNER",
            "multiplicity": "N:1"
          }
        ]
      }
    ]
  }
}
```

数据来源：[retail.yaml 第 689 行](retail.yaml#L689)。其中 `pathCount` 和 `length` 是查询时计算出来的，表示找到一条路径，沿一条关系就能从订单走到客户。

| 字段 | 含义 |
| --- | --- |
| join_condition | 两张表的关联条件 |
| from_columns | 订单表关联字段 |
| to_columns | 客户表关联字段 |
| join_type | 使用 INNER JOIN |
| multiplicity | 多对一，多笔订单可以属于同一位客户 |

于是 AI 可以生成：

```sql
FROM fact_sales_order o
INNER JOIN dim_customer c
    ON o.cust_sk = c.cust_sk
```

## 四、AI 如何将这些返回结果组合起来？

现在 AI 已经获得了所有必要的信息。

```mermaid
flowchart TD
    A[ontology_metric] --> A1["SUM(order_amt)"]
    A --> A2["is_del_flg = 0"]
    B[ontology_object] --> B1[fact_sales_order]
    B --> B2[dim_customer]
    B --> B3[region]
    C[ontology_relation] --> C1["o.cust_sk = c.cust_sk"]
    D[用户问题] --> D1["区域为华东"]
    A1 --> E[AI 生成 SQL]
    A2 --> E
    B1 --> E
    B2 --> E
    B3 --> E
    C1 --> E
    D1 --> E
    E --> F[(业务数据库)]
    F --> H[598 元]
    style E fill:#fff2cc,stroke:#6c8ebf
    style H fill:#d5e8d4,stroke:#82b366
```

最终可以生成这条 SQL：

```sql
SELECT SUM(o.order_amt) AS total_amount
FROM fact_sales_order o
INNER JOIN dim_customer c
    ON o.cust_sk = c.cust_sk
WHERE o.is_del_flg = 0
  AND c.region = '华东';
```

**可以逐行追踪 SQL 的来源。** 其中 `o` 和 `c` 是给订单表和客户表取的别名。

| SQL 内容 | 信息来源 |
| --- | --- |
| `SUM(o.order_amt)` | [指标的 expression](retail.yaml#L748) |
| `fact_sales_order` | [订单对象的 raw_table](retail.yaml#L347) |
| `dim_customer` | [客户对象的 raw_table](retail.yaml#L19) |
| `INNER JOIN` | [关系的 join_type](retail.yaml#L700) |
| `o.cust_sk = c.cust_sk` | [关系的 join_condition](retail.yaml#L693) |
| `o.is_del_flg = 0` | [指标的 filter](retail.yaml#L749) |
| `c.region` | [客户对象的字段定义](retail.yaml#L138) |
| `'华东'` | 用户问题 |

对照[客户和订单样本](../../metadata/sample.sql#L45)，两张表关联后得到以下三行。

| 订单 | 客户 | 区域 | 金额 | 是否计入 |
| --- | --- | --- | ---: | --- |
| 9001 | 张三 | 华东 | 299 | 是 |
| 9002 | 李四 | 华北 | 179 | 否，区域不符 |
| 9003 | 王五 | 华东 | 299 | 是 |

两笔华东订单都未删除，合计 **299 + 299 = 598 元**。如果明天新增一笔符合条件的 100 元订单，公式和关联规则不变，重新查询业务数据库就会得到 698 元。

## 五、这些知识最初又是从哪里来的？

继续往上追溯，就是最初的 [sample.sql](../../metadata/sample.sql)。下面节选[订单表定义](../../metadata/sample.sql#L20)，只保留本次查询用到的关键部分。

```sql
CREATE TABLE fact_sales_order (
    order_sk BIGINT PRIMARY KEY,
    cust_sk BIGINT NOT NULL,
    order_amt DECIMAL(16,2) NOT NULL COMMENT '订单金额',
    is_del_flg TINYINT DEFAULT 0 COMMENT '删除标记',
    FOREIGN KEY (cust_sk) REFERENCES dim_customer(cust_sk)
);
```

metadata 解析这些 SQL 后，通过规则提取和推断业务定义。

| 原始 SQL | metadata 提取结果 | 相关代码 |
| --- | --- | --- |
| `fact_sales_order` | sales_order 对象 | [NameNormalizer](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/NameNormalizer.java#L51) |
| `order_amt DECIMAL` | DOUBLE 数值字段 | [mapType](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L219) |
| `order_amt` | `SUM(order_amt)` | [buildMetrics](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L233) |
| `is_del_flg` | `is_del_flg = 0` | [enrichMetrics](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/Optimizer.java#L147) |
| `FOREIGN KEY` | join_condition | [BaselineExtractor](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L107) |

这里要区分两类信息。表名、字段名和外键在建表语句里有明确声明。求和方式、删除过滤条件属于规则推断，需要业务人员确认。比如订单 9003 有 30 元优惠，当前公式直接累加订单金额。如果用户问“实际收款多少”，还要先确认优惠、支付和退款口径。

## 六、最关键的一点：govermance 自己有 AI 能力吗？

从当前仓库源码来看，**上述查询过程不需要 govermance 调用大模型。** 它提供查询接口，读取模型定义，计算对象之间的路径，再把结果封装成 JSON。

```mermaid
flowchart LR
    A[AI Agent] -->|查询指标名称| B[govermance]
    B -->|查询| C[(OpenSearch)]
    C -->|JSON 文档| B
    B -->|结构化 JSON| A
    A -->|生成并提交 SQL| D[(业务数据库)]
    D -->|实际查询结果| A
    style A fill:#fff2cc,stroke:#6c8ebf
    style B fill:#d5e8d4,stroke:#82b366
```

开头图里的自然语言问答是为了方便理解。实际还需要 AI Agent 将自然语言转换为接口调用，并根据返回的 JSON 生成 SQL。当前仓库尚未验证这条 AI 端到端调用链。

| 模块 | 角色 |
| --- | --- |
| metadata | 知识提取器 |
| govermance | 知识管理和查询服务 |
| OpenSearch | 业务定义的存储库 |
| AI Agent | 知识使用者，理解问题并生成 SQL |
| 业务数据库 | 真实业务数据的来源 |

**govermance 给 AI 提供经过组织和管理的业务知识，让它生成 SQL 时有依据，减少猜测表名、字段名、关联关系和指标计算规则的情况。**

---

## 进阶阅读：源码和离线实验

以下章节独立编号。先看[输入模型](retail.yaml)，再看[离线实验](GovernanceDemo.java)，最后跟到[真正发出 OpenSearch 请求的代码](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L111)。目录名沿用仓库里的 `govermance`，英文通常写作 governance。本文依据[视频还原版](../../govermance/README.md)。

> 本例只有一份零售本体。当前委托中的[对象名称查找](../../govermance/src/main/java/com/ontology/impl/DelegateHelper.java#L40)和[指标名称查找](../../govermance/src/main/java/com/ontology/impl/DelegateHelper.java#L54)会跨本体搜索。同名资源可能导致误匹配，实际接入时应按本体 ID 限定范围并核对归属。

## 1. 先回答上一篇的问题：YAML 最后存在哪里？

治理模块有一条明确的写入路径。它解析文件，按资源类型拆开，分别向 OpenSearch 写入 JSON 文档。**本地文件不会自动上传。** 本文实验用内存替代 OpenSearch，调整输入结构后观察到了 12 份文档。真实集群没有被访问。

```mermaid
flowchart TD
    A["metadata 生成 retail.yaml"] -. "需要对齐请求和数据格式" .-> B["治理入口 importFullYaml"]
    B --> C["解析 YAML，转成 JSON"]
    D["直接导入 JSON"] --> E["importOntologyJson"]
    C --> E
    F["ZIP 解包并组合 JSON"] --> E
    E --> G["创建本体，逐类创建子资源，重写引用"]
    G --> H["统一调用 save"]
    H --> I["服务实现：HTTP PUT 到 OpenSearch"]
    H --> J["本次实验：Memory 写入 Java Map"]
```

把这张图分成三层，读源码时就知道出问题该去哪里找。

| 层 | 负责回答的问题 | 源码入口 |
| --- | --- | --- |
| 接口层 | 请求里带的是 YAML、JSON 还是 ZIP？怎样返回结果？ | [系统委托](../../govermance/src/main/java/com/ontology/impl/OntologySystemServiceDelegateImpl.java#L47)、[本体委托](../../govermance/src/main/java/com/ontology/impl/OntologyServiceDelegateImpl.java#L87) |
| 业务层 | 先创建谁？如何关联对象？如何查路径？ | [OntologyStorageService](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L18) |
| 存储层 | 写哪个索引？文档 ID 是什么？如何过滤删除记录？ | [OpenSearchStorageService](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L20)、[内存替身](../../govermance/src/test/java/RecoveryCheck.java#L9) |

还有一条独立的转换路径。[DbtModelMappingService](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L14) 读取模型并生成分析工程所需的 SQL 和配置，第 7 节会用告警数据演示。

## 2. 到底存了什么？用三笔订单数一数

先看[真实输入数据](../../metadata/sample.sql#L51)。为便于阅读，只保留四列。

| 订单键 | 客户键 | 商品键 | 金额 |
| ---: | ---: | ---: | ---: |
| 9001 | 1001 | 2001 | 299 |
| 9002 | 1002 | 2002 | 179 |
| 9003 | 1003 | 2001 | 299 |

这三笔业务记录共用一份“销售订单”定义。治理时保存一个 `sales_order` 对象，里面列出十个字段。再新增一笔订单，通常不需要新增一个订单对象定义。

### 六种资源分别去哪里？

以下索引名来自[治理模块的常量](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L23)，数量来自[示例程序的内存计数](GovernanceDemo.java#L30)。点击第一列看 Java 数据结构，点击示例看原始定义。

| 资源 | 索引 | 示例和用途 | 文档数 |
| --- | --- | --- | ---: |
| [本体 Ontology](../../govermance/src/main/java/com/ontology/bean/Ontology.java) | `ontology` | [retail](retail.yaml#L1)，组织同一业务范围的资源 | 1 |
| [对象 OntologyObject](../../govermance/src/main/java/com/ontology/bean/OntologyObject.java) | `ontology_object` | [客户](retail.yaml#L5)、[商品](retail.yaml#L187)、[订单](retail.yaml#L333)、[区域码表](retail.yaml#L644) | 4 |
| [关系 Relation](../../govermance/src/main/java/com/ontology/bean/Relation.java) | `ontology_relation` | [订单引用客户和商品](retail.yaml#L688)，保存两端及连接方式 | 2 |
| [指标 Metric](../../govermance/src/main/java/com/ontology/bean/Metric.java) | `ontology_metric` | [订单数、金额、件数、优惠及删除标记之和](retail.yaml#L729) | 5 |
| [动作 Action](../../govermance/src/main/java/com/ontology/bean/Action.java) | `ontology_action` | 可描述“检查服务器”等操作，零售文件未定义 | 0 |
| [运维手册 Runbook](../../govermance/src/main/java/com/ontology/bean/Runbook.java) | `ontology_runbook` | 可组合多个处理步骤，零售文件未定义 | 0 |

合计 **1 + 4 + 2 + 5 = 12**。为什么没加 24 个字段？[Field](../../govermance/src/main/java/com/ontology/bean/Field.java) 嵌在对象的 `fields` 列表里。同理，[Step](../../govermance/src/main/java/com/ontology/bean/Step.java) 嵌在手册中。样本值也可能跟随字段属性一起保存，例如[客户字段](retail.yaml#L24)中的 `sample_values`，分享模型时要检查这些内容。

注意区分两个模块。上一篇提到的 [metadata 索引路由](../../metadata/src/main/java/com/dteontometadataservice/ontology/dao/index/OpenSearchIndexDaoRouter.java)包括共享属性和值类型。这里的治理服务使用自己定义的六类索引，其中包括动作和运维手册。判断导入目的地要沿着本次调用的 [save](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L117) 往下读。

## 3. 第一个实验：直接导入为什么会报“缺少本体名称”？

### 3.1 先分清请求格式和文件内容

把文件交给服务，要先解决“怎么传”，再解决“里面怎么写”。当前两份还原代码有三处需要联调确认。

| 环节 | metadata 端 | govermance 端 | 影响 |
| --- | --- | --- | --- |
| 上传 | [以 multipart 表单发送 file](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/OntologyImportService.java#L38) | [读取整个请求体并解析 YAML](../../govermance/src/main/java/com/ontology/impl/OntologySystemServiceDelegateImpl.java#L47) | 若没有网关或框架预先取出文件部分，解析器还会读到表单边界 |
| 模型结构 | [名称放在 ontology.name](retail.yaml#L1) | [从顶层 name 或 model 取名称](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L806) | 即使已经拿到纯 YAML，仍可能缺少顶层名称 |
| 回读已有模型 | [期望直接拿到 ontology 或 data.ontology](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/OntologyImportService.java#L67) | [exportFullJson 返回 Base64 编码的 content](../../govermance/src/main/java/com/ontology/impl/OntologySystemServiceDelegateImpl.java#L35) | 回读时还需要解码和结构转换 |

本地实验从纯文件开始，跳过 HTTP，只验证中间一行。仓库未提供完整路由和内部平台实现，无法据此认定两个服务已经接通。

### 3.2 对照两个小片段找不同

原文件采用“本体信息单独包一层”，见[原文件](retail.yaml)。这里只展示开头。

```yaml
ontology:
  name: retail
  status: ACTIVE
objects:
  - name: customer
```

治理导入方法期望本体信息与对象数组同级。对应内容如下。

```yaml
name: retail
status: ACTIVE
objects:
  - name: customer
```

[第一次尝试](GovernanceDemo.java#L16)用 SnakeYAML 解析原文件并转为 JSON，结果是 `Original: 缺少本体名称`。这说明 YAML 语法已经解析成功，失败发生在业务校验。

[第二次尝试](GovernanceDemo.java#L24)把 `ontology` 下的属性移到顶层，保留原有对象、关系和指标列表。仅修改内存副本。下面是实际返回值的摘录，省略每次随机生成的 ID。

```json
{
  "ontologyName": "retail",
  "counts": {"objects": 4, "metrics": 5, "actions": 0, "runbooks": 0, "relations": 2},
  "errors": []
}
```

**检查导入结果时要同时看 counts 和 errors。** [导入循环](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L818)会捕获单条资源的运行时异常并继续处理其余条目。若预期 4 个对象却只生成 3 个，即使已有本体 ID，也应先检查错误列表和相关引用。方法里没有整批回滚逻辑。

## 4. 追踪一条关系：名称怎样变成 ID？

打开[订单引用客户](retail.yaml#L689)，能看到 `from: sales_order`、`to: customer`。业务人员认识这些名称，存储时程序还要标识具体是哪一份模型里的对象。

### 4.1 导入顺序为什么重要？

```mermaid
flowchart LR
    A["本体 retail"] --> B["① 对象"]
    B --> C["② 指标"]
    C --> D["③ 动作"]
    D --> E["④ 运维手册"]
    E --> F["⑤ 关系"]
```

箭头表示[创建顺序](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L818)。每创建一项，代码都把名称和可用的旧 ID 映射到新 ID。后面的资源通过[引用替换方法 remap](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L759)查表。先有对象，关系就能找到两端。先有动作和指标，手册的步骤就能引用它们。

为了便于跟踪，下面使用缩短的示意 ID。源码默认从 [UUID 取 12 个字符](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L82)。

| 资源名称 | 资源自身的 id | 本体归属 ontologyId | OpenSearch 文档 _id |
| --- | --- | --- | --- |
| retail | a001 | 顶层 | a001 |
| sales_order | b001 | a001 | a001_b001 |
| customer | b002 | a001 | a001_b002 |
| sales_order_references_customer | c001 | a001 | a001_c001 |

### 4.2 一次写入长什么样？

[createRelation](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L224) 补全默认值，[统一保存方法](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L102)设置时间、归属和[复合 ID](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L86)，最后 [OpenSearchStorageService.save](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L111) 发起 PUT。按上面的示意 ID，省略部分属性后，请求可以读成这样。

```http
PUT /ontology_relation/_doc/a001_c001?refresh=wait_for
Content-Type: application/json

{
  "id": "c001",
  "ontologyId": "a001",
  "name": "sales_order_references_customer",
  "from": "b001",
  "to": "b002",
  "join_condition": "fact_sales_order.cust_sk = dim_customer.cust_sk"
}
```

这里同时出现两种连接。**模型层**用 `b001 → b002` 说明订单对象引用客户对象。**业务数据层**用 `cust_sk` 匹配具体行，例如订单 9001 的客户键 1001 对应[张三](../../metadata/sample.sql#L46)。两层使用不同的 ID，不能用 `b002` 去客户表查张三。

[读取逻辑](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L90)先按文档 ID 查找，找不到时再按资源的 `id` 字段搜索。[列表查询](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L134)可按 `ontologyId` 限定范围，并排除带 `deletedAt` 的文档。多个本体都叫某个对象 `customer` 时，应带上本体范围。

### 4.3 更新和重新导入有什么差别？

- [更新对象](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L214)沿用原资源 ID 和创建时间，刷新更新时间。业务上修改同一份资源时，需要保留原有引用。
- [完整 JSON 导入](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L811)清空传入的本体 ID 后创建新本体，再给子项分配新 ID。不能假设同名导入会覆盖旧模型。
- [发布](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L178)在当前实现中只更新状态。虽然参数有版本号和发布说明，这段方法未保存它们，也没有创建可回滚的版本快照。

## 5. 图查询：客户和商品之间隔了几步？

治理模块能从对象和关系构建一张图。圆圈或方框叫节点，节点之间的连接叫边，走过一条边叫一跳。

```mermaid
flowchart TB
    S["sales_order 订单 · 10 个字段"] -->|cust_sk| C["customer 客户 · 7 个字段"]
    S -->|prod_sk| P["product 商品 · 5 个字段"]
    R["region_code 区域码表 · 2 个字段"]
```

[Graph 构造方法](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L439)先读出本体下的对象和关系，为对象登记名称、显示名、ID 等别名，再把每条有效关系放进两端各自的邻接表。可以把邻接表看作“每个对象有哪些直接联系人”。两端有一端找不到时，这条关系会被跳过。因此入库的关系条数与图中可遍历的边数可能不同。

| 想知道什么 | 该看哪个方法 | 零售例子 |
| --- | --- | --- |
| 订单直接连到谁？ | [直接关系](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L512) | 有两条出边，分别指向客户、商品 |
| 从客户出发，一跳能到谁？ | [邻居查询](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L524) | 双向搜索能到订单，只顺箭头走则到不了订单 |
| 客户如何连到商品？ | [路径查询](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L552) | [本次实验](GovernanceDemo.java#L43)找到 1 条路径，客户 → 订单 → 商品，共 2 跳 |
| 只想看若干对象之间的连接？ | [提取子图](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L665) | 可选客户和商品，查找中间连接对象 |
| 想同时查看指标、动作和手册？ | [综合视图](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L589) | 除对象关系外还包含归属、指标表达式、动作目标、步骤引用等边 |

### 两种找路方式

**广度优先搜索（BFS）**像按距离逐圈展开。[实现](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L464)用队列记录待访问对象。以客户为起点，双向查找时，第 0 层是客户，第 1 层是订单，第 2 层是商品。已记录的节点会跳过，因此保留第一次到达的路径。

**深度优先搜索（DFS）**会沿一条路走下去，回退后再试其他分支。[实现](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L486)用于在深度限制内找路径。客户到商品要逆着第一条边走到订单，再顺着第二条边走到商品。路径搜索允许双向通行，原始关系的方向仍然保留。

图查到了连接方式，还没有读取任何订单明细。要回答“张三买了什么”，仍需按连接条件查询[客户、订单和商品样本](../../metadata/sample.sql#L45)。

## 6. 第二个实验：明明写了两个维度，为什么查出 0 个？

[金额指标原文](retail.yaml#L745)包含以下内容。

```yaml
expression: SUM(order_amt)
dimensions:
- customer
- product
```

[读取指标](GovernanceDemo.java#L32)时确实能得到 `[customer, product]`。但调用 [queryMetricDimension](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L704) 并指定一跳，结果是 0。关键在于这个方法会**重新从表达式里寻找起点**。它用[正则表达式](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L569)提取形如 `对象名.字段名` 的引用，然后沿关系查找字段。它没有直接返回保存的 dimensions 列表。

| 本次实验 | 表达式 | 识别出的起点 | 一跳内的候选字段数 |
| --- | --- | --- | ---: |
| 原始定义 | `SUM(order_amt)` | 无 | 0 |
| [仅修改内存里的指标](GovernanceDemo.java#L36) | `SUM(sales_order.order_amt)` | sales_order | 22 |

```mermaid
flowchart LR
    M["SUM(sales_order.order_amt)"] --> S["起点 sales_order<br/>10 个字段"]
    S --> C["一跳 customer<br/>7 个字段"]
    S --> P["一跳 product<br/>5 个字段"]
    S --> N["候选总数 22"]
    C --> N
    P --> N
```

为什么不是 24？起点也计入结果，所以一共是 10 + 7 + 5。区域码表没有连接到订单，剩下的 2 个字段不可达。返回值包含主键、金额等所有可达字段，**22 表示候选字段数，业务人员仍需挑选适合分组的列**。

### 回到开篇：订单金额可以按区域分析吗？

可以。程序打印的候选路径里有 `sales_order.customer.region`。客户对象已经有区域名称，所以本次不需要接入区域码表。以下是按模型手写的业务查询，供对照，离线实验没有执行 SQL。

```sql
SELECT c.region, SUM(o.order_amt) AS amount
FROM fact_sales_order o
JOIN dim_customer c ON o.cust_sk = c.cust_sk
WHERE o.is_del_flg = 0
GROUP BY c.region;
```

| 区域 | 客户和金额 | 手算合计 |
| --- | --- | ---: |
| 华东 | 张三 299，王五 299 | 598 |
| 华北 | 李四 179 | 179 |

两组相加仍是 777。治理服务找到了分析路径，聚合值来自业务数据。这个口径未扣优惠，也没有按支付状态过滤。

## 7. dbt 转换：如何把模型交给数据分析工程？

dbt 在这里可以理解为用 SQL 和配置文件描述数据加工过程的工具。治理模块提供[整套本体](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L14)、[指定对象](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L18)、[直接输入](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L27)和[内置样例](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L40)四个转换入口，最后汇入 [doConvert](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L99)。

换用内置的资产监控模型。它有服务器 `physical_server` 和告警记录 `alarm_record`。下面三行是为了理解公式补充的演示数据。

| 告警流水号 csn | 服务器 server_id | 是否已清除 cleared |
| --- | --- | ---: |
| A01 | S01 | 0 |
| A02 | S01 | 1 |
| A03 | S02 | 0 |

[内置的两个指标](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L62)按流水号去重。告警总数是 3，活动告警总数只计 `cleared = 0`，所以是 2。若 A01 被重复上报一次，按流水号去重的总数仍是 3。

| 生成内容 | 具体例子 | 代码 |
| --- | --- | --- |
| physical_models | 主键 csn 生成非空和唯一性测试，枚举可生成允许值测试 | [字段和测试](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L109) |
| sql_files | 生成 `alarm_record.sql`，从 `{{ ref('fact_alarm_record') }}` 读取列 | [SQL 拼装](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L149) |
| semantic_models | 标记主键实体、时间维度、其他分类字段及度量 | [语义模型](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L175) |
| metrics | 把 `count_distinct(alarm_record.csn)` 拆成聚合方式和字段，再让指标引用度量 | [表达式处理](../../govermance/src/main/java/com/ontology/business/storage/DbtModelMappingService.java#L154) |

零售例子有两个值得复核的地方。第一，转换器也靠 `对象名.` 匹配指标，缺少前缀的表达式可能被跳过。第二，[订单对象](retail.yaml#L333)里主键写作 `order_sk`，规范化后的字段名是 `order`。转换器拿字段名匹配主键，并优先用字段 expression 或名称生成 SELECT。交给数据库前，应核对物理列名、别名、主键测试和来源表是否对得上。

## 8. 动作与运维手册：知道有告警之后怎么办？

零售示例没有定义动作和手册。仓库的[回归测试](../../govermance/src/test/java/RecoveryCheck.java#L49)给了一个更小的运维例子。它与上一节的 dbt 示例是两份独立输入。

```mermaid
flowchart LR
    S["server 服务器"] -->|reports| A["alarm 告警"]
    M["total 指标"] -->|"count(alarm.server_id)"| A
    C["check 检查动作"] -->|目标| S
    R["ops 手册"] -->|步骤引用 action_ref| C
    R -->|步骤引用 metric_ref| M
```

- [Metric](../../govermance/src/main/java/com/ontology/bean/Metric.java) 定义要观察的数字。这里统计 `alarm.server_id` 非空的记录数。
- [Action](../../govermance/src/main/java/com/ontology/bean/Action.java) 定义可以做什么。[ExecutorConfig](../../govermance/src/main/java/com/ontology/bean/ExecutorConfig.java) 可描述执行方式，[ApprovalPolicy](../../govermance/src/main/java/com/ontology/bean/ApprovalPolicy.java) 描述审批配置。
- [Runbook](../../govermance/src/main/java/com/ontology/bean/Runbook.java) 组织处置步骤。测试里的一个 [Step](../../govermance/src/main/java/com/ontology/bean/Step.java) 同时引用 `check` 和 `total`，将检查动作与观察指标联系起来。

这些定义能支持综合视图展示依赖关系。**当前 [executeAction](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L412) 只模拟返回结果**，会生成 jobId 和 success，试运行时还返回参数预览。即便看到 success 为 true，也不能据此判断远程服务器已经完成检查或故障已修复。

## 9. 导出、迁移与删除：怎样保持引用一致？

设想把手册复制到测试环境。原环境的动作 ID 是 111，新环境生成了 888。如果手册仍指向 111，就找不到新动作。这里用名称作中间桥梁。

```mermaid
sequenceDiagram
    participant X as 原本体
    participant Z as ZIP 文件
    participant Y as 新本体
    X->>Z: 去掉系统字段，步骤中的 111 改为 check
    Z->>Y: 创建动作 check，得到新 ID 888
    Z->>Y: 导入手册，步骤中的 check 改为 888
```

1. [buildFullData](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L742) 汇总五类子资源，删除系统字段，将特定引用由 ID 改回名称。
2. [导出 ZIP](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L770) 写出 `ontology.json`、`objects.json`、`relations.json`、`metrics.json`、`actions.json` 和 `runbooks.json`。
3. [导入 ZIP](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L784) 要求包含 `ontology.json`，对读取的目标文件设置合计 64 MiB 上限，然后复用 JSON 导入。不同资源类型共享名称映射表，同名动作和指标可能使引用发生歧义。
4. [回归测试](../../govermance/src/test/java/RecoveryCheck.java#L69) 检查复制后的服务器 ID 已改变，关系起点、步骤里的动作和指标都指向新资源。

**删除本体前要看清范围。** [deleteOntology](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L157) 先遍历五类子资源，再处理本体。软删除写入 `deletedAt`，普通查询会隐藏这些数据。硬删除直接调用 [DELETE](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L119)。[findAll](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L145) 单次最多读取 10,000 条并排除已软删记录，所以大量数据或先软删再硬删时，不能假定所有历史子文档都会被清理。测试仅在内存里执行删除。

## 10. 动手复现

在仓库根目录打开 PowerShell，使用 JDK 17 和[验证脚本所需的本机 Maven 缓存](../../govermance/README.md)。第一行开头的点和空格要保留，它们让后面的命令能使用脚本创建的类路径和临时目录。

```powershell
. ./govermance/verify.ps1
javac -encoding UTF-8 -cp "$cp;$out" -d $out docs/my-learn/GovernanceDemo.java
java "-Dfile.encoding=UTF-8" -cp "$cp;$out" GovernanceDemo
```

[verify.ps1](../../govermance/verify.ps1) 在临时目录生成缺失的平台接口声明并编译 42 个主源码文件，随后运行[仓库测试](../../govermance/src/test/java/RecoveryCheck.java#L38)。[GovernanceDemo.java](GovernanceDemo.java) 复用测试的内存存储。请按上面两步先编译再运行，确保示例和测试类能访问同一包中的辅助方法。

本次运行的关键输出如下，忽略随机 ID、映射顺序和部分字段。

```text
Original: 缺少本体名称
ontology_relation = 2
ontology_metric = 5
ontology = 1
ontology_object = 4
SUM(order_amt) dimensions = [customer, product]
Before: 0
After: 22
sales_order.customer.region
sales_order.product.prod_name
Paths: 1
```

第一行是有意保留的失败对照。看到后续计数和路径结果，说明调整后的内存实验已继续执行。想调试时，可以从以下四处下断点。

| 断点 | 观察内容 |
| --- | --- |
| [导入入口](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L806) | 对比两次调用的 root，找到 name 所在层级 |
| [创建子项](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L824) | 创建关系前看 ids，观察 from、to 从名称变成资源 ID |
| [保存前](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L117) | 看 index、parent 和 item.id，核对文档归属 |
| [指标维度查询](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L706) | 分别看 refs 和每条 path 的来源，观察 0 如何变成 22 |

最后可以试着回答三个问题。**12** 是拆分出的模型文档数，**22** 是从订单出发一跳内可达的候选字段数，**777** 是三笔订单的金额合计。能说清这三个数分别从哪里来，就能区分存储模型、查询模型和计算业务数据这三件事。
