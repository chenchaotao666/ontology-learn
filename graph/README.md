# graph 视频还原版

来源为 [graph.mp4](../docs/视频/graph.mp4)，时长约 3 分 54 秒。依据画面中的目录、类名、方法和可读片段重建了 82 个 Java 主源码文件。原画面是快速滚动的源码汇总页，部分行存在拖影或缺帧。这里包含手工补写的逻辑，无法保证逐行一致。

## 对照视频

| 大致时间 | 包或类 | 主要内容 |
| --- | --- | --- |
| 00:00–00:08 | [config](src/main/java/com/ontology/graph/config) | 文件目录、HTTP 客户端、BER、路由和 TuGraph 配置 |
| 00:08–00:26 | [FieldExpressionEvaluator](src/main/java/com/ontology/graph/expression/FieldExpressionEvaluator.java) | 单行 SQL 风格表达式求值 |
| 00:26–00:37 | [impl](src/main/java/com/ontology/graph/impl) | 平台委托实现和 JSON 封装 |
| 00:37–01:38 | [model](src/main/java/com/ontology/graph/model) | 请求、结果、存储实体、映射和远程模型 |
| 01:38–02:13 | [query](src/main/java/com/ontology/graph/query) | 查询解析、计划、存储适配、子图展开 |
| 02:13–03:49 | [service](src/main/java/com/ontology/graph/service) | 数据映射、对象与故障查询、Python 调用、模型客户端、Cypher 与 Bolt |
| 03:49–03:54 | [storage](src/main/java/com/ontology/graph/storage) | JSON 文件和 TTL 缓存 |

## 本地验证

在仓库根目录用 PowerShell 执行以下命令。需要 JDK 17 和 curl.exe，首次运行会从 Maven Central 下载本地缓存中缺少的依赖。

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File graph/verify.ps1
```

[verify.ps1](verify.ps1) 在系统临时目录生成缺失的 HttpContext、ServiceException 和 delegate 接口声明，编译源码并运行 [RecoveryCheck](src/test/java/RecoveryCheck.java)。接口声明从实现方法提取，只能验证内部类型一致性。测试启动本地 Spring 容器，使用临时数据目录和内存模拟的图查询结果。覆盖表达式、增删改查、点边映射预览、查询限制、历史记录、路径解析、子图去重、批量查询和缓存。

## 还原范围和差异

- 用 Lombok 生成重复的访问器。部分 DTO 类型、默认值、校验、错误消息、委托签名和分支由上下文推断。单行表达式计算器只处理部分 SQL 语法，SpEL 使用受限的 SimpleEvaluationContext。
- [ObjectMappingService](src/main/java/com/ontology/graph/service/ObjectMappingService.java) 中的运维、育种映射只恢复了部分对象和关系。长 JSON 中不可读的 ID 用名称代替。初始化样例 Person、Company、WorksAt 的字段表达式也有补写。使用实际数据前请核对 object-mapping.json。
- 对象查询、故障图展开、V2 分流、BER 转发和远程 API 参数有简化。V2 的 Cypher 分支复用了子图执行器。查询使用参数化 Cypher，实际 TuGraph 版本对语法和参数的支持有待联调。
- 默认关闭 TuGraph，密码和本体服务地址留空。按环境设置 `ontology.graph.tugraph.*` 和 `ontology.graph.ontology-demo.base-url`。启用后映射的 EXECUTE 模式会写入图数据库。动态连接配置保存到本地 JSON，需保护数据目录。
- 视频未提供完整构建工程、华为平台依赖及外部 Python 脚本。验证脚本只提供本地检查所需依赖。部署还需实际平台接口、Neo4j 驱动的运行时依赖和服务配置。未连接真实 TuGraph、本体服务或 BER，也未运行外部脚本。

