# Action 服务视频还原

来源为 [action.mp4](../docs/视频/action.mp4)，约 96 秒。片头列出的 64 个 Java 文件在 [com.example.ontologyaction](src/main/java/com/example/ontologyaction) 下都有对应文件。原汇总标注 5482 行，本版主源码约 3564 行。画面有滚动重影、失焦和裁切，部分逻辑按上下文重写，合并了重复方法并用 Lombok 生成部分访问器。原注释、错误消息和逐行实现没有完整保留。

## 对照视频

| 大致时间 | 源码目录 | 主要内容 |
| --- | --- | --- |
| 00:00–00:02 | 文件索引 | 文件名和包路径 |
| 00:02–00:17 | action/dto、action/entity | 6 个 DTO、7 个实体与枚举 |
| 00:17–00:41 | action/executor | 16 个文件，含 HTTP、Netmaster CLI、Mock、消息队列占位和三种脚本运行方式 |
| 00:41–00:43 | action/repository | 动作、审计和执行记录仓储 |
| 00:43–01:09 | action/service | 10 个服务与校验类，主入口为 [ExecutionOrchestrator.execute](src/main/java/com/example/ontologyaction/action/service/ExecutionOrchestrator.java) |
| 01:09–01:13 | auth | 用户、角色、认证与当前用户，共 8 个文件 |
| 01:13–01:18 | common、config | 响应码、异常、JSON 工具、线程池和 BCrypt |
| 01:18–01:32 | impl | 公共工具及 6 个 ROA 委托实现 |
| 01:32–结束 | remote | [RemoteOntologyClient](src/main/java/com/example/ontologyaction/remote/RemoteOntologyClient.java) |

## 本地复验

在仓库根目录使用 JDK 17 和 PowerShell 运行

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\action\verify.ps1
```

[验证脚本](verify.ps1) 优先使用本机 Maven 缓存，缺失的公开依赖通过 curl.exe 从 Maven Central 下载到系统临时目录。版本按本机环境及画面中的 API 选取。视频没有展示完整构建文件、数据库配置、启动入口或华为 BSP、ROA 和 codegen 依赖。脚本在临时目录生成 HttpContext、ServiceException 及由实现签名推导的 Delegate 接口。这可以检查 64 个源文件的编译和内部调用，无法证明平台接口兼容。

[RecoveryCheck](src/test/java/RecoveryCheck.java) 使用 JDK 本机回环 HTTP 服务、内存仓储替身和脚本执行替身。覆盖分类与操作匹配、JSON Schema、嵌套前置条件、JWT 签发解析、委托响应、远程动作查询、HTTP 503 重试、输出筛选、幂等回放与冲突、审批和审计。未连接真实数据库、华为平台、外部本体服务或网元，未启动 Docker、GraalPy 或宿主脚本。

## 还原边界

- 普通执行按动作名查远程本体，未命中时回退到本地定义。带临时脚本、URL 或 CLI 网元 ID 的请求按该顺序优先构造临时动作。远程地址默认改为本机 8080，可通过 `ontology.remote.base-url` 指定。HTTP 使用 Java HttpClient，保留默认 TLS 校验。CLI 路径、部分超时值和模板替换规则按画面推断。
- 调用方未传幂等键时不去重。审批通过仅更新记录为 APPROVED，视频中未见自动续跑。审批、分页和数据库事务在真实并发环境下的行为仍需联调。
- 消息队列按画面保留未接入的返回逻辑。录像未提供 `Mock_API.json` 和 `mock-observations.json` 的完整内容，Mock 匹配和兼容逻辑按可见代码补写。WORKFLOW 仅见枚举。
- JWT 密钥由 `action.security.jwt-secret` 提供，未写入录像中的示例密钥。画面中的 CurrentUserService 固定返回 system，委托使用请求头记录操作人。接入实际服务前需替换为可信身份和授权检查。
- `action.script.executor` 支持 auto、graalpy、docker 和 process。自动模式可能回退到本机进程，GraalPy 的 Shell 分支也使用本机进程。进程模式依赖 Linux 命令。脚本运行与超时清理细节为重建实现。请勿将临时脚本、任意 URL 请求或 CLI 执行入口开放给不可信用户。

