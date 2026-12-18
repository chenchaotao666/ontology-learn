# 读懂 metadata：从三笔订单到一份零售本体

**张三买了什么？哪种商品的订单金额最高？** 人可以直接看表，程序却得先知道客户在哪张表、订单怎样关联商品、金额应该怎样汇总。仓库里的 `metadata` 模块把这些知识从 SQL 中整理出来，形成一份机器可读的业务说明书。

先打开 [输入 sample.sql](../../metadata/sample.sql) 和 [实际输出 retail.yaml](retail.yaml)。下文按一次 [AUTO 提取](../../metadata/src/test/java/RecoveryCheck.java#L10) 的执行顺序讲解。源码来自视频的近似还原，规则和数字以[当前仓库](../../metadata/README.md)为准。

## 1. 从一行数据理解元数据

看[订单 9002](../../metadata/sample.sql#L54)。为方便阅读，这里只列出部分列。

| order_sk | cust_sk | prod_sk | order_amt | order_qty | order_status |
| ---: | ---: | ---: | ---: | ---: | ---: |
| 9002 | 1002 | 2002 | 179.00 | 2 | 2 |

最后两个数字都是 2。为什么一个读作“两件”，另一个读作“已发货”？答案在[建表语句的字段注释](../../metadata/sample.sql#L25)里。**元数据（metadata）就是描述数据的数据**，它告诉我们一个值放在哪里、代表什么、如何使用。

| 层次 | 本例 | 能回答的问题 |
| --- | --- | --- |
| 业务数据 | 订单 9002 的金额为 179.00 | 这一单多少钱？ |
| 结构元数据 | `order_amt DECIMAL(16,2) NOT NULL` | 如何存储？能否为空？ |
| 业务元数据 | 注释“订单金额”，状态码 2 表示已发货 | 这些值怎么读？ |
| 统计元数据 | 3 笔订单中有 2 种金额，平均 259 | 这批样本呈现什么特征？ |
| 本体模型 | 订单引用商品，订单金额可按商品汇总 | 哪些业务概念有关联？怎样组合使用？ |

这里的**本体**可以理解成一组业务概念和它们之间的关系。比如 `product` 是一种对象，“无线鼠标”是这种对象的一个实例。再插入一百种商品，通常只会增加实例，依然只需一个商品对象定义。导出的模型也会保留部分样本值。

## 2. 先看全貌：两类输入如何汇合

`CREATE TABLE` 提供表结构（DDL），`INSERT INTO` 提供样本。程序读取 SQL 文本即可完成提取，无须先建数据库。

```mermaid
flowchart TD
    A["sample.sql"] --> B["DdlParser 读取建表语句"]
    A --> C["InsertParser 读取样本"]
    B --> D["RawTable 表、列、主外键"]
    C --> E["TableSamples 按表和列收集值"]
    D --> F["BaselineExtractor 过滤表、匹配样本、建立模型"]
    E --> F
    F --> G{"启用优化？"}
    G -->|是| H["Optimizer 补充类型、关系和指标信息"]
    H --> I["统计质量并返回 OntologyResult"]
    G -->|否| I
    I --> J["buildFullYaml 导出模型"]
```

从 [BaselineExtractor.extract](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L36) 进入，先读两个解析器，再看它们怎样对齐。

- [DdlParser.parse](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/DdlParser.java#L15) 把建表语句拆成 [RawTable](../../metadata/src/main/java/com/dteontometadataservice/ontology/model/RawTable.java)、[RawColumn](../../metadata/src/main/java/com/dteontometadataservice/ontology/model/RawColumn.java) 和 [RawForeignKey](../../metadata/src/main/java/com/dteontometadataservice/ontology/model/RawForeignKey.java)。例如 `DECIMAL(16,2)` 内部有逗号，分列时要看括号层级，否则一个类型会被切成两列。
- [InsertParser.parse](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/InsertParser.java#L24) 按表名收集 [TableSamples](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/InsertParser.java#L9)。同样，字符串 `'a,b'` 中的逗号属于值本身。[测试](../../metadata/src/test/java/RecoveryCheck.java#L17)还覆盖了转义引号和 NULL。
- 有列名时按列名匹配。遇到 `INSERT INTO t VALUES (7,'上海')`，解析器先记为 `__pos_1`、`__pos_2`。如果 DDL 定义了 `t(id, city)`，[位置对齐](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L182)才知道 7 对应 id。没有 DDL 又省略列名时，程序缺少恢复业务列名的依据。

### 同一份文件，换个模式会怎样？

用 [sample.sql](../../metadata/sample.sql) 实测，三次均开启优化。最后一列是报告根据解析结果填的 `inputType`。

| 请求模式 | 读取内容 | 对象 | 字段 | 关系 | 指标 | 样本行 | 报告类型 |
| --- | --- | ---: | ---: | ---: | ---: | ---: | --- |
| AUTO | 结构和样本 | 4 | 24 | 2 | 5 | 8 | MIXED |
| DDL | 仅结构 | 4 | 24 | 2 | 5 | 0 | DDL |
| DATA | 仅样本 | 3 | 19 | 2 | 1 | 8 | DATA |

为什么 DATA 只剩一个指标？[仅有数据时的处理](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L49)会用 INSERT 中的列名拼出表。区域码表没有 INSERT，另外三张表只写了 5、5、9 列。程序仍能从名称猜出主键和两条关系，但字段类型为 `UNKNOWN`，金额和数量过不了数值类型筛选，只留下订单主键的去重计数。

**调试提示**：[只传名称和 SQL 的重载](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L24)默认走 DDL。要看到样本统计，像测试一样显式传入 `"AUTO"`。

## 3. 为什么五张表只生成四个对象？

[过滤规则](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L146)先排除系统库、临时表和备份表。[名称规范化](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/NameNormalizer.java#L51)再去掉常见分层前缀，[类型增强](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/Optimizer.java#L35)根据原表名和码表特征分类。点击表名看输入，点击对象名看输出。

| 原表 | 对象 | 类型与含义 | 字段数 | 样本行 |
| --- | --- | --- | ---: | ---: |
| [dim_customer](../../metadata/sample.sql#L2) | [customer](retail.yaml#L5) | ENTITY，客户实体 | 7 | 3 |
| [dim_product](../../metadata/sample.sql#L12) | [product](retail.yaml#L187) | ENTITY，商品实体 | 5 | 2 |
| [fact_sales_order](../../metadata/sample.sql#L20) | [sales_order](retail.yaml#L333) | TRANSACTION，一笔交易 | 10 | 3 |
| [dim_region_code](../../metadata/sample.sql#L35) | [region_code](retail.yaml#L644) | REFERENCE，编码和名称对照 | 2 | 0 |
| [tmp_stage_load](../../metadata/sample.sql#L40) | 排除 | 命中 `tmp_` 前缀 | — | — |

**主键**用来唯一识别一条记录。订单表明确声明了 `order_sk`，直接采用。区域表只写了 `region_cd` 和 `region_name`，程序怎样选？

按[主键评分](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L153)，`region_cd` 的后缀得 40 分，首个候选再加 10 分，合计 50 分。另一列得 0 分。于是模型选中 `region_cd`，在属性里记录 `primary_key_source: NAME_RULE`。这张表连样本都没有，实际使用前仍需检查编码是否唯一且非空。代码中的 0.85 是规则赋值，不能据此说有 85% 的统计概率正确。

**读源码时注意两套名字。** [订单的 cust_sk](retail.yaml#L382) 在字段列表中叫 `cust`，原名保存在 `properties.raw_column`。主键列表、连接条件和指标表达式仍使用物理列名。要回查数据库，沿着 [ObjectModel](../../metadata/src/main/java/com/dteontometadataservice/ontology/model/ObjectModel.java) 的 `raw_table` 和 [FieldModel](../../metadata/src/main/java/com/dteontometadataservice/ontology/model/FieldModel.java) 的 `raw_column` 找。

## 4. 跟踪一个字段：订单金额如何得到平均值 259？

[原始定义](../../metadata/sample.sql#L24)是 `order_amt DECIMAL(16,2) NOT NULL COMMENT '订单金额'`。从[三行订单](../../metadata/sample.sql#L53)抽出这一列，观察程序如何保留两种不同的信息。

```mermaid
flowchart LR
    A["299.00、179.00、299.00"] --> B["columnValues 去重"]
    A --> C["columnRawValues 保留重复"]
    B --> D["展示 299.00、179.00<br/>不同值有 2 个"]
    C --> E["共 3 个非空值<br/>总和 777，均值 259"]
```

如果误用去重后的值求平均，会得到 `(299 + 179) ÷ 2 = 239`，第三笔订单就被漏掉了。下面几步可以在[生成的字段详情](retail.yaml#L443)里逐项核对。

| 输出 | 这一步做了什么 | 代码 |
| --- | --- | --- |
| `physical_type: DECIMAL(16,2)`、`data_type: DOUBLE` | 保留原类型，同时映射到统一的数值类别 | [类型映射](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L219) |
| `is_nullable: false`、`NOT_NULL` | 从表定义读取约束 | [构建字段](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L192)、[增强字段](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/Optimizer.java#L61) |
| `measure`、`unit: currency` | 数值列被标成度量，后缀 `_amt` 提示货币金额，具体币种未知 | [字段画像](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/FieldProfiler.java#L15) |
| `null_rate: 0.0`、`fill_rate: 1.0` | 看到 3 个值，其中 0 个 NULL，故填充率为 3/3 | [样本统计](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/FieldProfiler.java#L55) |
| `numeric_median: 299.0`、`most_frequent: '299.00'` | 排序后中间值为 299，出现最多的也是 299 | [统计实现](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/FieldProfiler.java#L66) |

**样本能说明什么？** 看[订单状态](retail.yaml#L535)更直观。注释列出 0、1、2、3 四种编码，样本却只有 1、2、1。所以 `enum_values` 有四项，`range_constraint` 却只有 1 到 2。凭这个范围拒绝“草稿”或“已取消”就会出错。

[样本容量](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/InsertParser.java#L19)也有限制。每列最多保留 200 个不同值、1,000 个非空原始值，字段只展示前 10 个不同值。增强阶段用展示值推范围，画像阶段用保留的原始值计算数值统计。大样本中两处最小值和最大值可能不同。偶数个数值时，当前中位数实现取排序后靠右的中间值。

## 5. 两条关系怎样回答“张三买了什么”？

**外键**是指向另一张表记录的列。沿着 [订单表声明的两个外键](../../metadata/sample.sql#L31)，可以把客户、订单、商品拼起来。

```mermaid
flowchart LR
    A["张三 1001"] ---|cust_sk| X["订单 9001 · 299"]
    B["李四 1002"] ---|cust_sk| Y["订单 9002 · 179"]
    C["王五 1003"] ---|cust_sk| Z["订单 9003 · 299"]
    X -->|prod_sk| P["2001 机械键盘"]
    Y -->|prod_sk| Q["2002 无线鼠标"]
    Z -->|prod_sk| P
```

从[客户样本](../../metadata/sample.sql#L45)查到张三的键是 1001，找到订单 9001，取出商品键 2001，再去[商品样本](../../metadata/sample.sql#L48)查到**机械键盘**。订单 9003 也指向同一款键盘，这就是从订单看商品的多对一（N:1）。

上图展示具体记录。模型只需保存下面两条可复用的连接规则。

| 模型方向 | 物理连接条件 |
| --- | --- |
| [sales_order → customer](retail.yaml#L689) | `fact_sales_order.cust_sk = dim_customer.cust_sk` |
| [sales_order → product](retail.yaml#L709) | `fact_sales_order.prod_sk = dim_product.prod_sk` |

[解析显式关系](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L107)会记录来源 `PHYSICAL_FOREIGN_KEY`。如果删去外键声明，开启优化后，[隐式关系规则](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/Optimizer.java#L102)仍可能通过同名主键推断出连接，标为 `IMPLICIT_RULE_NAME_FK`。后者需要用数据验证，例如检查每个商品键能否在商品表中恰好找到一行。当前实现统一填入 N:1，未逐行验证基数。

为什么区域表没有连线？客户表的 `region` 存“华东”，区域码表的主键候选是 `region_cd`。两者缺乏明确映射，且 `region` 不符合隐式外键后缀规则。要关联，先确认区域名称与编码的对应关系。

## 6. 指标如何从一列变成一个业务问题？

字段记录每笔金额，指标描述多笔金额怎么算。先看[实际金额指标](retail.yaml#L745)的节选。

```yaml
name: sales_order_order_amt
expression: SUM(order_amt)
filter: is_del_flg = 0
time_grain: DAY
dimensions:
- customer
- product
```

读成一句话就是“对未删除的订单求金额总和，可以按天观察，也可以按客户或商品分组”。[生成指标](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L233)负责选择聚合函数，[增强指标](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/Optimizer.java#L147)沿订单的出边收集维度，根据删除标记和时间列补充过滤条件与粒度。先增强关系再增强指标，推断出的关系也就能贡献维度。

**试算一次。** 下面是根据定义手写的查询，选择 `order_date` 作为日期，汇总整个样本期间。模块本身只生成定义，未执行这条查询。

```sql
SELECT p.prod_sk, p.prod_name, SUM(o.order_amt) AS total_amount
FROM fact_sales_order o
JOIN dim_product p ON o.prod_sk = p.prod_sk
WHERE o.is_del_flg = 0
  AND o.order_date BETWEEN '2026-09-01' AND '2026-09-03'
GROUP BY p.prod_sk, p.prod_name
ORDER BY total_amount DESC;
```

| 商品 | 参与计算的订单 | 金额 |
| --- | --- | ---: |
| 机械键盘 | 9001、9003 | 299 + 299 = 598 |
| 无线鼠标 | 9002 | 179 |
| 合计 | 全部三笔 | 777 |

无线鼠标一件 89.50，两件已经是 179。再把订单金额乘以数量会重复计算。若要按天展示，把 `o.order_date` 同时加入 SELECT 和 GROUP BY 即可。

### 五个候选指标，哪些值得用？

| 点击看输出 | 规则 | 按样本手算 |
| --- | --- | ---: |
| [订单数](retail.yaml#L730) | 主键 → `COUNT(DISTINCT order_sk)` | 3 |
| [订单金额](retail.yaml#L745) | 金额 → `SUM(order_amt)` | 777 |
| [件数](retail.yaml#L760) | 数量 → `SUM(order_qty)` | 4 |
| [优惠金额](retail.yaml#L775) | 优惠 → `SUM(discount_amt)` | 30 |
| [删除标记之和](retail.yaml#L790) | 数字标记未被排除 → `SUM(is_del_flg)` | 0 |

最后一项暴露了规则的局限。过滤条件已经限定 `is_del_flg = 0`，留下的每一行对总和都贡献 0。这条指标无法回答“删除了多少单”。要统计删除量，应先确认 1 代表删除，再单独筛选删除记录计数。

同样，订单 9003 有 30 的优惠。**777 是按原字段相加的订单金额。** 只有确认金额为优惠前金额、且没有其他调整时，才可以用 777 − 30 = 747 表示优惠后金额。当前过滤条件也没有排除草稿和取消单。要定义实收收入，还需要核对支付、退款和状态口径。

## 7. 如何检查结果，再决定是否导入？

[OntologyResult](../../metadata/src/main/java/com/dteontometadataservice/ontology/model/OntologyResult.java) 把本体信息、对象、关系、指标和[质量报告](../../metadata/src/main/java/com/dteontometadataservice/ontology/model/QualityReport.java)放在一起。[质量统计](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/Optimizer.java#L172)即使关闭优化也会执行。对这份样例，可以用三道题检查结果。

| 检查项 | 样例结果 | 如何理解 |
| --- | --- | --- |
| 有没有漏表？ | 5 张输入，1 张排除，4 个对象 | 核对排除原因。没有样本的区域表仍保留 |
| 有多少列缺少解释？ | 字段注释覆盖率 22/24 ≈ 91.67% | 区域码表有表注释，但两列都没有字段注释 |
| 哪些对象没有连接？ | `orphanTables = [region_code]` | 检查缺失的区域映射。`orphanFieldCount` 只统计未参加连接的字段，金额等普通字段也会计入 |

### 输出之后的几条路径

- **本地学习**用 [buildFullYaml](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/OntologyImportService.java#L124) 生成 [retail.yaml](retail.yaml)。它按导入格式挑选字段，质量报告和模型的 confidence 没有一起导出。要排查告警，请在序列化前查看 `r.qualityReport`。
- **接口提取**从 [extract](../../metadata/src/main/java/com/dteontometadataservice/ontology/impl/SemanticExtractionServiceDelegateImpl.java#L25) 进入，生成结果并放入内存 [TaskStore](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/TaskStore.java#L27)，返回任务 ID 和结果。重启后不能依赖内存任务恢复历史。[LLM 选项](../../metadata/src/main/java/com/dteontometadataservice/ontology/impl/SemanticExtractionServiceDelegateImpl.java#L84)当前仍走规则。
- **批量文件**从 [startBatch](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BatchImportService.java#L37) 和 [文件读取](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/FileIngestService.java#L21) 看起。[SpiderCsvReader](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/SpiderCsvReader.java#L8)负责从 CSV 中取出建表语句。CSV 中的 DDL 和普通业务明细要区分开。
- **提交管理平台**时，[importToManager](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/OntologyImportService.java#L31)先读取已有模型，按名称[合并](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/OntologyImportService.java#L87)，再上传完整 YAML。已有同名对象会被整项替换，手工补充的字段可能丢失。读取返回 404 时按新建处理，其他读取异常会停止提交。另有 [OpenSearch 索引代码](../../metadata/src/main/java/com/dteontometadataservice/ontology/dao/index/OpenSearchIndexDaoRouter.java)，本地提取测试不经过该路径。

分享前检查 YAML 中的 `sample_values` 和 `most_frequent`。[敏感字段识别](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/FieldProfiler.java#L47)会打标签，样本值仍可能保留原文。实际项目宜先用脱敏样本。

## 8. 在本地复现，跟着断点读代码

在仓库根目录用 PowerShell 运行[验证脚本](../../metadata/verify.ps1)。需要 JDK 17 和 [README 列出的本机 Maven 缓存](../../metadata/README.md)。脚本在临时目录编译，只在内存里生成 YAML，不覆盖本文附件。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File metadata/verify.ps1
```

本次运行输出如下。

```text
Parsed and checked paths: 61
Compiled source files: 39
objects=4 fields=24 relations=2 metrics=5 samples=8
```

在 IDE 中调试 [RecoveryCheck.main](../../metadata/src/test/java/RecoveryCheck.java#L7) 时，把工作目录设为 [metadata](../../metadata/)，启用 JVM 参数 `-ea` 以执行断言。按下面的顺序观察变量。

1. [解析后](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L46)看 `tables` 与 `samples`。前者有五张表，后者只有三张表。
2. [构建字段](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L192)时停在订单表，比较 `ts.columnValues` 与 `ts.columnRawValues` 中的 `order_amt`。
3. [进入增强阶段](../../metadata/src/main/java/com/dteontometadataservice/ontology/service/BaselineExtractor.java#L129)前后对比 `result.metrics`。先找到 `SUM(order_amt)`，再观察维度、过滤条件和时间粒度怎样补齐。
4. [回到测试](../../metadata/src/test/java/RecoveryCheck.java#L11)，查看 `q`。最后比较[序列化结果](../../metadata/src/test/java/RecoveryCheck.java#L21)与[完整输出](retail.yaml)。

**自测**：假设只把订单 9003 的删除标记改为 1，重新提取。字段均值会从 259 变成 239 吗？

**答案**：仍是 259。字段画像读取全部三条样本，不执行指标中的过滤条件。按指标定义查询时才会排除 9003，此时订单总金额为 478，剩余两笔的平均金额才是 239。理解这一区别，就能分清样本统计、指标定义和实际查询结果。
