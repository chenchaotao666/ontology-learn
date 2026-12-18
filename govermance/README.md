# 本体治理模块视频还原

依据 [govermance.mp4](../docs/视频/govermance.mp4) 的文件索引和滚动画面重建。视频目录拼作 `governance`，这里沿用仓库目录 `govermance`。源码根包为 [com.ontology](src/main/java/com/ontology)。

片头列出的 42 个 Java 文件均有对应文件。录屏有失焦、重影和跨行跳帧，文件数体现目录覆盖情况，不能据此判断逐行一致性。

| 大致时间 | 源码 | 核对情况 |
| --- | --- | --- |
| 00:00–00:03 | 文件索引 | 用于核对名称和相对位置 |
| 00:03–00:22 | bean，24 个类 | 根据可见字段、注解和调用处还原，个别泛型及 JSON 键名推断 |
| 00:22–00:40 | [DbtModelMappingService](src/main/java/com/ontology/business/storage/DbtModelMappingService.java) | 四个转换入口、资产监控示例、SQL、语义模型和指标。部分表达式解析、外键及时间维度规则补写 |
| 00:40–01:50 | [OntologyStorageService](src/main/java/com/ontology/business/storage/OntologyStorageService.java) | 本体、对象、关系、指标、动作、运维手册、图查询和 ZIP/JSON 导入导出 |
| 01:50–02:00 | [OpenSearchStorageService](src/main/java/com/ontology/business/storage/OpenSearchStorageService.java) | HTTP、认证、索引映射和查询，部分配置和异常处理补写 |
| 02:00–02:03 | common，2 个类 | 响应和分页 |
| 02:03–结束 | impl，13 个类 | DelegateHelper 及 12 个委托实现。部分签名、校验和错误消息按相邻方法推断 |

## 离线复验

在项目根目录运行

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\govermance\verify.ps1
```

使用本机 JDK 17 和 Maven 缓存中的 Spring 6.2.14、Jackson 3.0.2、Jackson Annotations 2.20、Lombok 1.18.30、SnakeYAML 2.5、Jakarta Annotation 3.0.0。版本是为本地验证选取的。视频没有提供可用的完整构建配置。

脚本在系统临时目录生成 HttpContext、ServiceException 和委托接口声明。接口由实现类签名提取，只能帮助检查 Java 类型和调用，不能证明与真实平台兼容。[RecoveryCheck](src/test/java/RecoveryCheck.java) 用内存存储验证 dbt 示例、分页、JSON 导入、图遍历、维度查询、ZIP 引用重映射、委托调用和级联删除。测试不访问真实 OpenSearch，也不执行生成的 SQL。

## 与画面可能存在的差异

- 约 01:07–01:19 的育种和运维演示数据仅保留小样例，不自动写入。动作执行按画面模拟返回，不实际调用外部系统。
- 子图使用广度优先搜索连接选定节点，用深度优先搜索枚举路径。多条等长路径、自环、指标关联、结果字段和原实现可能有差异。特殊格式的运维手册、结论扩展字段及动作参数解析只覆盖部分情况。
- 为支持去除系统字段后的往返导入，导出时把关联 ID 转成名称，导入时重新映射。跨类型重名会造成歧义。ZIP 解压总量限制为 64 MiB。批量查询多处沿用画面的 10000 条上限。
- 本地统一使用 Jackson 3 和 SnakeYAML。OpenSearch 保留默认 TLS 证书及主机名校验，客户端私钥按未加密 PKCS#8 PEM 处理。未验证真实集群、mTLS 或华为内部平台。索引重建方法会先删除对应索引，验证脚本不会调用。
- 接入实际服务前需取得内部 BSP 和生成的 Delegate 接口，核对签名、鉴权、租户隔离及配置。画面中部分按名称查询的方法会跨本体搜索，同名资源需特别核对。

