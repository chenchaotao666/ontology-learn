# OpenSearch 入门：用三笔订单学会搜索和统计

**OpenSearch 是一个分布式搜索与分析引擎。** 给它一批 JSON 文档，它可以按词找内容、按条件筛选、按相关性排序，还能对命中的数据做统计。适合商品搜索、日志分析，以及本项目的本体资源检索。[官方概览](https://docs.opensearch.org/latest/getting-started/intro/)

先用两个问题体验区别。**华东有哪些标题含 wireless、金额至少 200 元的订单？** 这是搜索，预期命中 9003。**华东和华北分别卖了多少钱？** 这是聚合，预期为 598 元和 179 元。

- 想直接看请求，打开 [10 条控制台命令](opensearch.http)，按顺序在 OpenSearch Dashboards 的 Dev Tools 中逐条执行。文件采用控制台语法。仅在练习集群中使用，若已有同名索引，请先全局替换 `learn_orders_demo`，避免覆盖相同 ID 的文档。
- 想用 Java，打开 [OpenSearchDemo.java](OpenSearchDemo.java)。只需 JDK 17，可离线打印请求，运行方式见第 6 节。
- 想看本项目如何使用，直接读第 7 节。本文沿用[上一篇](govermance.md)的数据，练习索引与治理索引互相独立。

## 1. 先把数据组织成文档

从[订单样本](../../metadata/sample.sql#L51)出发，把客户区域、商品名称提前拼到每笔订单上。为演示分词，另外编了英文标题。金额按元换算成整数分，直接使用订单金额，未减优惠。

| 文档 ID | region | product | title | amount_cents |
| --- | --- | --- | --- | ---: |
| 9001 | 华东 | 机械键盘 | Mechanical Keyboard | 29900 |
| 9002 | 华北 | 无线鼠标 | Wireless Mouse | 17900 |
| 9003 | 华东 | 机械键盘 | Wireless Mechanical Keyboard | 29900 |

为什么提前拼好？搜索时只读订单文档就有区域和商品。代价是客户搬家后，历史订单是否跟着改，需要业务先定义。本例把区域当作下单时的快照。

| 术语 | 怎么理解 | 本例 |
| --- | --- | --- |
| 索引 index | 一组结构相关、可以一起查询的文档 | `learn_orders_demo` |
| 文档 document | 一条 JSON 记录 | 订单 9002 |
| 字段 field | 记录中的一个属性 | `region` |
| 映射 mapping | 规定字段类型和索引方式 | 金额按数字处理，标题按词搜索 |
| 文档 ID | 索引内定位一条文档的标识 | `_id = "9002"` |
| 原始内容 | 写入的 JSON，一般从响应的 `_source` 读取 | 区域、金额等业务字段 |

## 2. 全文搜索为什么能找到标题中的词？

把书末的词汇索引想成一张“词 → 页码”表。OpenSearch 的倒排索引也有类似作用。这里仅画出三个词，忽略词频、位置等细节。

```mermaid
flowchart LR
    W["wireless"] --> B["9002 · Wireless Mouse"]
    W --> C["9003 · Wireless Mechanical Keyboard"]
    K["keyboard"] --> A["9001 · Mechanical Keyboard"]
    K --> C
    M["mouse"] --> B
```

查 `wireless` 可以先找到 9002、9003。再加上华东条件，就只剩 9003。若搜索操作需要相关性，返回的 `_score` 可用于同一次查询内排序，它不是匹配百分比。

要让这张“词表”符合预期，关键在字段类型。[text 字段文档](https://docs.opensearch.org/latest/mappings/supported-field-types/text/)

| 类型 | 适合保存 | 常用操作 | 容易踩的坑 |
| --- | --- | --- | --- |
| text | 标题、描述 | match 全文搜索 | 分词后未必有完整标题这个词项 |
| keyword | 区域、编号、状态 | term 精确匹配，terms 分组 | 华东和华东区是两个不同值 |
| long | 金额分、件数 | range 范围过滤，sum 求和 | 200 元对应 20000 分 |
| date | 下单日期 | 时间范围过滤 | 日期格式要与映射兼容 |

同一个标题如果既要分词又要按原文分组，可以给 text 增加一个 keyword 子字段，例如 `title.raw`。本例为了方便观察，直接用 title 搜索、region 分组。

**分布式体现在哪？** 一个集群可以由多台节点组成。一个索引的数据可拆到多个主分片，每个副本分片保存某个主分片的复制数据。查询跨分片时由协调节点汇总结果。副本有助于容错，但需要额外空间，不能替代备份。[官方基础概念](https://docs.opensearch.org/latest/getting-started/intro/)

```mermaid
flowchart TD
    Q["查询订单"] --> H["协调节点"]
    H --> P["节点 A · 主分片 0"]
    H --> S["节点 B · 主分片 1"]
    P -.复制.-> R["节点 B · 分片 0 的副本"]
    S -.复制.-> T["节点 A · 分片 1 的副本"]
```

这张图说明两主分片、每片一个副本的布局。下面的三笔订单练习只用一个主分片、零副本，适合单机演示，没有副本容错。

## 3. 建索引、写入、读取

### 第一步，创建映射

打开[完整建索引请求](opensearch.http#L1)或[对应 Java](OpenSearchDemo.java#L38)。这里的 `dynamic: strict` 会拒绝未声明的字段，便于在练习时发现拼写错误。

```http
PUT /learn_orders_demo
{
  "settings": {"number_of_shards": 1, "number_of_replicas": 0},
  "mappings": {"dynamic": "strict", "properties": {
    "region": {"type": "keyword"},
    "product": {"type": "keyword"},
    "title": {"type": "text", "analyzer": "standard"},
    "amount_cents": {"type": "long"},
    "order_date": {"type": "date"}
  }}
}
```

### 第二步，写入三笔订单

下面只展示 9002。请执行[全部三条 PUT](opensearch.http#L13)，后面的查询依赖这三条数据。

```http
PUT /learn_orders_demo/_doc/9002?refresh=wait_for
{"region":"华北","product":"无线鼠标","title":"Wireless Mouse","amount_cents":17900,"order_date":"2026-09-02"}
```

路径最后的 9002 指定文档 ID。用同一 ID 再做完整 PUT 会替换原内容。写入成功到能被搜索命中之间可能有短暂间隔，`refresh=wait_for` 让请求等到刷新后返回，便于马上验证。大量数据应考虑 [Bulk API](https://docs.opensearch.org/latest/api-reference/document-apis/bulk/)，批量提交并逐项检查失败信息。

### 第三步，按 ID 读取

```http
GET /learn_orders_demo/_doc/9002
```

先看 `found` 和 `_source.title`，预期是 true 和 Wireless Mouse。已知 ID 时直接读取即可。只有知道关键词或条件时，用下一节的搜索请求。

## 4. 从一个关键词到组合条件

先用 [Analyze 请求](opensearch.http#L25)观察字段如何分词。预期 token 为 `wireless`、`mechanical`、`keyboard`。中文文本也可以这样检查分词结果，不能从英文例子推断中文一定按业务词汇切开。

```http
POST /learn_orders_demo/_analyze
{"field":"title","text":"Wireless Mechanical Keyboard"}
```

然后执行[组合搜索](OpenSearchDemo.java#L63)。OpenSearch 用 JSON 表达查询，这套写法称为 Query DSL。由外向内读，`bool` 组合多个条件，`must` 要求匹配并参与评分，`filter` 只决定是否保留。[官方 bool 查询](https://docs.opensearch.org/latest/query-dsl/compound/bool/)

```http
POST /learn_orders_demo/_search
{
  "query": {"bool": {
    "must": [{"match":{"title":"wireless"}}],
    "filter": [{"term":{"region":"华东"}},{"range":{"amount_cents":{"gte":20000}}}]
  }}
}
```

| 订单 | match 命中 wireless | term 等于华东 | range 至少 200 元 | 最终保留 |
| --- | --- | --- | --- | --- |
| 9001 | 否 | 是 | 是 | 否 |
| 9002 | 是 | 否 | 否 | 否 |
| 9003 | 是 | 是 | 是 | 是 |

结果里先找 `hits.total.value`，预期为 1。再看 `hits.hits[0]._id`，预期为 9003。需要排除某种状态时可以用 must_not。需要在多个字段中搜索同一个关键词时可用 multi_match。

**为什么不直接用 term 查标题？** [term](https://docs.opensearch.org/latest/query-dsl/term/term/) 查找给定的精确词项，不会像 match 那样先分析查询文本。标题写入时 Wireless 被转成小写 wireless，传入大写开头的 Wireless 做 term 查询就可能匹配不到。精确匹配整段标题要准备 keyword 字段。

## 5. 聚合、修改与删除

### 区域销售额怎么算？

[聚合请求](opensearch.http#L36)相当于先按 region 分组，再对组内的 amount_cents 求和。最外层 `size: 0` 省略明细，内层 `size: 10` 最多返回十个区域桶。此处不带上一节的 query，所以统计全部三笔。参见 [terms 分桶](https://docs.opensearch.org/latest/aggregations/bucket/terms/)和 [sum 求和](https://docs.opensearch.org/latest/aggregations/metric/sum/)。

```http
POST /learn_orders_demo/_search
{
  "size": 0,
  "aggs": {
    "by_region": {"terms":{"field":"region","size":10},
      "aggs":{"sales":{"sum":{"field":"amount_cents"}}}},
    "total": {"sum":{"field":"amount_cents"}}
  }
}
```

| 结果位置 | 预期值 | 业务含义 |
| --- | --- | --- |
| `aggregations.by_region.buckets` 中 key 为华东的桶 | doc_count 为 2，sales.value 为 59800 | 两笔订单共 598 元 |
| 同一列表中华北的桶 | doc_count 为 1，sales.value 为 17900 | 一笔订单共 179 元 |
| `aggregations.total.value` | 77700 | 总销售额 777 元 |

**动手试一试**，把上一节的 query 和这里的 aggs 放在同一层。只有 9003 满足筛选条件，聚合结果也会缩小为华东 299 元。

### 只改标题，保留金额

[局部更新](https://docs.opensearch.org/latest/api-reference/document-apis/update-document/)通过 doc 传入需要变化的字段。执行[示例末尾的更新和读取](opensearch.http#L46)，确认新标题与旧金额 17900 同时存在。

```http
POST /learn_orders_demo/_update/9002?refresh=wait_for
{"doc":{"title":"Wireless Optical Mouse"}}

GET /learn_orders_demo/_doc/9002
```

如要练习删除单条文档，完成以上练习后可单独执行 `DELETE /learn_orders_demo/_doc/9002?refresh=wait_for`。它会删除练习订单 9002，再做全量聚合时只剩 598 元。示例程序不会自动执行删除。

## 6. 用 Java 17 运行

[完整源码](OpenSearchDemo.java)使用 JDK 自带的 HttpClient，无需 Maven。先在仓库根目录运行离线模式，空地址只打印请求。

```powershell
$env:OS_URL = ''
java "-Dfile.encoding=UTF-8" docs/my-learn/OpenSearchDemo.java
```

若有自己的测试集群，把下面的地址改成实际地址。示例支持无认证的隔离环境，或通过环境变量提供 Basic 认证。使用 Basic 时要求 HTTPS，JDK 需要信任服务端证书。用户名和密码请用自己的环境配置，避免写入源码。

```powershell
$env:OS_URL = 'https://localhost:9200'
# 如需 Basic 认证，先在当前环境配置 OS_USER 和 OS_PASSWORD
java "-Dfile.encoding=UTF-8" docs/my-learn/OpenSearchDemo.java
```

在线模式每次创建一个带随机 UUID 的 `learn_orders_…` 索引，运行后保留，便于继续查询。请使用输出第一行的真实索引名。完成后如需清理，核对名称后只删除自己创建的练习索引。

[请求方法](OpenSearchDemo.java#L14)负责拼接路径、可选认证、发送和检查 HTTP 状态码。遇到 400 先看错误响应里的字段类型和查询语法，401 检查认证，403 检查索引权限，404 检查索引名和文档 ID。没有命中但请求成功时，先用 GET 检查原文，再用 `GET /learn_orders_demo/_mapping` 看类型，最后用 _analyze 检查词项。

## 7. 回到 govermance：为什么有的内容能读出来却搜不到？

[治理模块](govermance.md)的订单对象保存“订单有哪些字段”。本教程的练习索引保存“订单 9002 多少钱”。在前者里搜索订单金额定义，不会自动算出三笔订单的销售总额。

| 仓库代码 | 对应的 OpenSearch 操作 |
| --- | --- |
| [拼接本体和资源 ID](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L86)、[保存资源](../../govermance/src/main/java/com/ontology/business/storage/OntologyStorageService.java#L117) | 生成文档 ID，例如 a001_b001，再选择目标索引 |
| [save / get / delete](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L111) | 用 PUT、GET、DELETE 操作单个文档 |
| [search / count](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L123) | 分页取结果或只统计命中数量 |
| [buildSearchQuery](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L134) | 按 ontologyId 精确查，按多个文本字段搜关键词，用 must_not 排除软删资源 |
| [buildIndexBody](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L166) | 指定可精确匹配的字段，关闭部分复杂对象的内部索引 |

举例说，想在某个本体查找名字或描述中包含 order 的对象，可以参考下面的只读查询。这里用 a001 代表示例本体 ID，实际使用前换成自己的 ID，并确认索引已存在及其映射。

```http
POST /ontology_object/_search
{
  "query": {"bool": {
    "must": [{"multi_match":{"query":"order","fields":["name","displayName","description"]}}],
    "filter": [{"term":{"ontologyId":"a001"}}],
    "must_not": [{"exists":{"field":"deletedAt"}}]
  }}
}
```

这条教学查询把本体限制放入 filter，仓库实现将它放入 must。名称 `sales_order` 如何分词取决于实际映射，不能把 match 当成任意子串搜索。

最容易忽略的是[映射中的 enabled: false](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L170)。当索引采用这段配置时，`fields`、`properties`、`steps` 等复杂对象会随原文保存，内部内容不会被解析建立索引。因此你可能从 _source 看见 `fields` 里有 `order_amt`，用 `fields.name` 却搜不到。[官方 enabled 说明](https://docs.opensearch.org/latest/mappings/mapping-parameters/enabled/)

如果业务需要“找出所有包含 order_amt 的对象”，一种做法是在新映射中增加可索引的 `field_names`，类型设为 keyword，写入时同步填充字段名数组，再用 term 精确搜索。旧数据也要补齐该数组。**不要用项目的 [recreateIndex](../../govermance/src/main/java/com/ontology/business/storage/OpenSearchStorageService.java#L178) 做普通查询排障，它会先删除已有索引。**

## 验证范围

本地已用 Java 17 运行离线预览，并通过临时 HTTP 模拟服务接收全部 10 个请求、解析请求体、核对三笔金额之和。未连接真实 OpenSearch，分词、命中和聚合结果均为根据样本及映射推算的预期值。
