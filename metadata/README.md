# metadata 视频还原版

来源为 [metadata.mp4](../docs/视频/metadata.mp4) 中滚动展示的 metadata-source.md。按片头清单重建了 [61 个 Java 文件](src/main/java/com/dteontometadataservice/ontology/)。画面存在重影、遮挡和快速翻页，这是可编辑的近似还原版。注释、日志、异常包装、变量名、常量、方法拆分和部分规则均有改写。不要直接部署到生产环境。

## 本地验证

在项目根目录用 PowerShell 运行 `powershell.exe -NoProfile -ExecutionPolicy Bypass -File metadata/verify.ps1`。脚本使用 JDK 17 和本机 Maven 缓存，不下载依赖，不启动服务，不写入 OpenSearch 或管理平台。编译结果在系统临时目录下的 metadata-check-* 中。

- [ParseCheck](src/test/java/ParseCheck.java) 用 javac 解析全部 61 个文件，核对包路径、顶层类型和文件名。此步骤不解析依赖。
- 编译了 39 个主源码文件，包括 config、constants、dao/entity、model、service 全部类以及 OpenSearchUtils、OpenSearchConnectionInfo、SemanticDelegateHelper。本机使用 Spring 6.2.14、Jackson 3.0.2、Jackson Annotations 2.20、Lombok 1.18.30、SnakeYAML 2.5。版本来自本机缓存，原工程版本未知。
- [RecoveryCheck](src/test/java/RecoveryCheck.java) 对 [零售示例](sample.sql) 使用 AUTO 模式。5 张表中排除 tmp_stage_load，得到 4 个对象、24 个字段、2 条关系、5 个指标和 8 行样本。另检查引号及逗号、含 NULL 的多行 INSERT、跨行 CSV 和 YAML 序列化。测试和脚本为本次新增，数字来自还原版，视频没有给出对照输出。

## 按视频定位

| 位置 | 对应源码 | 还原情况 |
| --- | --- | --- |
| 00:00–00:08 | 文件清单 | 按 1–61 顺序核对 |
| 00:08–00:31 | config、constants、dao/entity | 保留公开字段和混合命名。部分 Bean 名、错误码、大小写需复核 |
| 00:31–00:44 | dao/index | 6 类文档、批量重试、版本索引、别名切换和旧版本清理。重试延时、错误处理与原文可能有差异 |
| 00:44–00:52 | dao | 客户端、JSON、SSL、索引命名。内部包名、节点发现路径和 SDK 方法签名为推断 |
| 00:52–01:04 | healthcheck、impl | 探针、服务委托、任务、上传和样例。部分参数默认值与响应文案为推断。LLM 选项沿用规则提取 |
| 01:04–01:10 | model | 输入表列、字段、关系、指标和质量报告模型 |
| 01:10–01:22 | service/BaselineExtractor、BatchImportService | 主键评分、桥接表、过滤、码表识别和校验做了简化。分层合并调用在视频中已注释，保留未启用状态 |
| 01:22–01:37 | DdlParser、FieldProfiler、FileIngestService、InsertParser、NameNormalizer | 共用括号与引号扫描。正则、类型识别、敏感字段和格式规则未能逐条辨清。路径限制保留 /opt/technical，并增加真实路径检查 |
| 01:37–01:43 | OntologyImportService | 按名称合并、输出 YAML、全量导入。视频中读取失败返回空值，还原版只在 HTTP 404 时按新建处理，其他异常停止写入 |
| 01:43–01:56 | Optimizer | 语义增强、隐式关系、指标和质量统计按可见逻辑重写。层级优先级、关系方向、置信度、枚举、标签和报告细节没有完整复原 |
| 01:56–02:00 | SpiderCsvReader、TaskStore、utils/RestClientUtil | CSV、内存任务和 HTTP 工具。内部 HTTP 类依赖原环境 |

## 仍需原工程验证

其余 22 个文件仅通过语法和路径检查。视频未提供构建文件、Spring 启动配置、华为 BSP、ODAE、Suava 等内部库、生成的 Delegate 接口和 InjectResult、OpenSearch 客户端依赖及 6 份 opensearch/ontology_*_mapping.json。没有为这些缺失项编造实现。涉及 SDK 签名、索引创建与删除、HTTP 上传及全量替换的代码均未联调。导入可能覆盖同名对象，清理函数会删除旧版本索引，使用前须在隔离环境确认。
