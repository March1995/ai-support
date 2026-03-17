# 注解驱动的远程工具注册 - 详细设计文档

## 1. 背景与问题

当前 `ai-support-core` 的 `AITool` 接口依赖 `spring-ai-model`（`ToolContext`），导致业务系统必须引入 Spring AI 全家桶。对于使用 Spring Boot 2.x / JDK 11 等老技术栈的系统，无法直接接入。

同时，Server 与业务系统共享的注册 DTO 不能继续放在 `ai-support-api` 中，否则 `server` 模块会反向依赖 `api` 模块。

## 2. 设计目标

| 目标 | 说明 |
|------|------|
| 零侵入 | 业务系统不引入 Spring AI、不升级 Spring Boot |
| 最小依赖 | `ai-support-api` 所有依赖均为 `provided`，业务系统实际新增 0 个 JAR |
| 注解驱动 | 在已有 Controller 方法上加 `@AiTool` 即可，无需 YAML 配置工具 |
| 复用 Spring AI | Server 侧用 `ToolCallback` / `ToolCallbackProvider` 替代自定义 `AIToolRegistry` |

## 3. 整体架构

```
业务系统 (Spring Boot 2.x / 3.x 均可)          AI Support Server (Spring Boot 3.5.5)
┌─────────────────────────────────┐            ┌──────────────────────────────────────┐
│                                 │            │                                      │
│  @RestController                │            │  ToolRegistrationController           │
│  ┌───────────────────────────┐  │  启动时     │  POST /api/tools/register             │
│  │ @AiTool + @AiParam        │  │──注册────►│         │                              │
│  │ @PostMapping("/analyze")  │  │            │         ▼                              │
│  └───────────────────────────┘  │            │  RemoteToolCallback                   │
│                                 │            │  (implements Spring AI ToolCallback)   │
│  AiToolAutoRegistrar            │            │         │                              │
│  (扫描注解 → POST注册)          │            │         ▼                              │
│                                 │  ◄──回调────│  ServerToolExecutionService           │
│                                 │   HTTP调用  │  (统一聚合本地+远程工具并执行)         │
└─────────────────────────────────┘            └──────────────────────────────────────┘
```

## 4. 新增模块：ai-support-api / ai-support-common

### 4.1 ai-support-common 定位

放置跨模块共享的公共模型，当前主要承载：

- `ToolRegistration`

这样 `ai-support-api` 与 `ai-support-server*` 都只依赖 `ai-support-common`，`server` 不再依赖 `api`。

### 4.2 ai-support-api 定位

面向业务系统的轻量 SDK，仅包含注解和自动注册器。

### 4.3 依赖（全部 provided）

```xml
<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-autoconfigure</artifactId>
        <scope>provided</scope>
    </dependency>
    <dependency>
        <groupId>org.springframework</groupId>
        <artifactId>spring-web</artifactId>
        <scope>provided</scope>
    </dependency>
    <dependency>
        <groupId>com.fasterxml.jackson.core</groupId>
        <artifactId>jackson-databind</artifactId>
        <scope>provided</scope>
    </dependency>
</dependencies>
```

全部 `provided`：业务系统已有这些依赖，不会引入任何新 JAR。

### 4.4 编译目标

Java 11，兼容 Spring Boot 2.4+ ~ 3.x。不使用 BOM 管理版本，避免锁定 Spring Boot 3.5.5。

### 4.5 类设计

```
com.umax.ai.support.common
└── model
    └── ToolRegistration.java    # 注册请求 DTO

com.umax.ai.support.api
├── annotation
│   ├── AiTool.java              # 方法级注解
│   └── AiParam.java             # 参数/字段级注解
├── register
│   ├── AiToolScanner.java       # 扫描 Bean 提取工具元数据
│   └── AiToolAutoRegistrar.java # 启动时自动注册到 Server
└── AiSupportAutoConfiguration.java  # Spring Boot 自动配置
```

### 4.6 注解定义

`@AiTool`（方法级）：name（工具名称，全局唯一）、description（工具描述，AI 模型据此判断何时调用）

`@AiParam`（参数级 + 字段级）：name（参数名，为空时取 Java 参数名/字段名）、description（参数描述）、required（是否必填，默认 false）

### 4.7 ToolRegistration DTO

位置：`ai-support-common`

字段：name、description、endpoint（完整回调 URL）、httpMethod（POST/GET）、params（List<ParamSchema>）

ParamSchema 字段：name、type（string/number/boolean）、required、description

### 4.8 AiToolScanner 扫描逻辑

1. 遍历 ApplicationContext 中所有 Bean
2. 遍历 Bean 的所有方法，找到带 @AiTool 的方法
3. 提取 @AiTool.name() 和 description()
4. 提取 @RequestMapping / @PostMapping → 拼接 endpoint URL
5. 提取参数的 @AiParam → 构建 ParamSchema
   - 情况A: @AiParam 直接在方法参数上 → 读参数类型+注解
   - 情况B: 方法参数有 @RequestBody → 反射其 Class 字段上的 @AiParam
6. 组装 ToolRegistration

类型映射规则：

| Java 类型 | Schema 类型 |
|-----------|------------|
| String | string |
| int, Integer, long, Long, float, Float, double, Double, BigDecimal | number |
| boolean, Boolean | boolean |
| 其它 | string (fallback) |

endpoint URL 拼接：baseUrl + classMapping.value() + methodMapping.value()

baseUrl 来源优先级：
1. `ai-support.base-url` 配置（显式指定）
2. `http://localhost:${server.port:8080}`（自动推断）

### 4.9 AiToolAutoRegistrar 注册流程

ApplicationReadyEvent 触发 → 检查 ai-support.server-url → AiToolScanner.scan() → 逐个 POST 到 Server → 成功日志/失败告警不阻断启动

当前实现使用 JDK HttpClient 发送注册请求。

### 4.10 自动配置

当前实际使用的是配置文件方式指定目标 Server：

```yaml
ai-support:
  server-url: http://localhost:8080
```

通过 `@ConditionalOnProperty(name = "ai-support.server-url")` 控制，未配置则不激活。

同时提供两套注册文件：
- `META-INF/spring.factories` → Spring Boot 2.x
- `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` → Spring Boot 3.x

### 4.11 业务系统使用示例

添加依赖 → 配置 `ai-support.server-url` → 在已有 Controller 方法上加 `@AiTool` + `@AiParam` → 启动自动注册

## 5. Server 侧改造

### 5.1 重命名

`SpringAiAlibabaMcpConfig` → `AiToolProviderConfig`

### 5.2 新增类

`RemoteToolCallback`：实现 Spring AI `ToolCallback`，getToolDefinition() 构建 ToolDefinition，call() 时 HTTP 调用远程 endpoint。

`RemoteToolCallbackRegistry`：CopyOnWriteArrayList 存储远程 ToolCallback，支持运行时动态注册。

`ToolRegistrationController`：POST /api/tools/register 接收注册请求，创建 RemoteToolCallback 存入 Registry。

`NacosToolMetadataPublisher`：`ai-support-server-nacos` 专用。在运行时新增远程工具后，将最新 toolSpec 重新发布到 Nacos。

### 5.3 Server 标准实现

`AiToolProviderConfig` 保留在 `ai-support-core`，只负责提供 `localToolCallbackProvider`，把本地 `AITool` 适配成 `ToolCallback`。

`ai-support-server` 作为 Server 标准模块，提供 `ServerToolExecutionService` 统一聚合和执行工具，不再在 Controller 层组合。

本地工具来源拆分为两类：

1. `toolSpecs`：`@McpTool` 注解扫描后生成的 `List<McpServerFeatures.SyncToolSpecification>`
2. `syncTools`：Spring AI 将 `localToolCallbackProvider` 转换后的 `List<McpServerFeatures.SyncToolSpecification>`，对应本地 `AITool`

远程动态工具由 `RemoteToolCallbackRegistry` 维护，并在注册成功后：

1. 转成 `McpServerFeatures.SyncToolSpecification`
2. 动态刷新 `McpSyncServer`
3. 触发扩展 hook，由 `ai-support-server-nacos` 中的 `NacosToolMetadataPublisher` 回写最新 tool metadata

除此之外，Server 还需要处理 Spring AI / Alibaba 的两个“启动期快照”问题：

1. `McpSyncServer` 在启动时会把本地工具快照装配进 MCP Server，运行时新增远程工具后，必须显式 `removeTool/addTool/notifyToolsListChanged`
2. `ai-support-server-nacos` 中的 `NacosMcpRegister` 只会在启动期向 Nacos 发布一次 tool metadata，因此运行时新增远程工具后，还必须调用 `NacosMcpOperationService.updateMcpServer(...)` 重新回写最新 toolSpec

### 5.4 改造 AIController

`AIController` 只保留 HTTP 入口，组合和执行全部下沉到 `ServerToolExecutionService`。

直调入口调整为：

```http
POST /api/ai/executeTool
Content-Type: application/json

{
  "toolId": "add",
  "arguments": {
    "a": 1,
    "b": 2
  }
}
```

这样可以统一支持：

- `@McpTool`
- 本地 `AITool`
- 运行时远程注册工具

### 5.5 AIToolAdapter 修复

修复硬编码 description("天气查询")，改为从 AITool 获取。AITool 接口增加 default getDescription() 方法。

### 5.6 删除的类

- `AIToolRegistry`：被 RemoteToolCallbackRegistry + Spring AI ToolCallbackProvider 替代
- `AIToolRouter`：不再需要自定义路由
- `AIService`：逻辑合并到 Controller

## 6. 调用时序

```
业务系统启动
  → AiToolAutoRegistrar 扫描 @AiTool 方法
  → POST /api/tools/register → AI Support Server
  → Server 创建 RemoteToolCallback，存入 RemoteToolCallbackRegistry

AI 模型调用工具
  → MCP Client → MCP Server (AI Support Server)
  → ServerToolExecutionService 聚合全部 SyncToolSpecification
    → `@McpTool` → 调用 callHandler()
    → 本地 AITool → Spring AI 转换后的 SyncToolSpecification 执行
    → 远程工具 → RemoteToolCallback.call() → HTTP POST → 业务系统 endpoint
  → 结果返回 AI 模型
```

## 7. 文件变更清单

| 阶段 | 文件 | 操作 | 说明 |
|------|------|------|------|
| 1 | `ai-support-api/pom.xml` | 新建 | 模块 POM，provided 依赖 |
| 1 | `ai-support-common/.../ToolRegistration.java` | 新建 | 跨模块共享注册 DTO |
| 1 | `annotation/AiTool.java` | 新建 | 方法注解 |
| 1 | `annotation/AiParam.java` | 新建 | 参数/字段注解 |
| 1 | `register/AiToolScanner.java` | 新建 | 扫描逻辑 |
| 1 | `register/AiToolAutoRegistrar.java` | 新建 | 启动注册 |
| 1 | `AiSupportAutoConfiguration.java` | 新建 | 自动配置 |
| 1 | `META-INF/spring.factories` | 新建 | Spring Boot 2.x 兼容 |
| 1 | `META-INF/spring/...imports` | 新建 | Spring Boot 3.x 兼容 |
| 1 | 根 `pom.xml` | 改 | 加 module |
| 1 | `ai-support-bom/pom.xml` | 改 | 加 dependency management |
| 2 | `AiToolProviderConfig.java` | 重命名+改 | 原 SpringAiAlibabaMcpConfig，只保留本地 ToolCallbackProvider |
| 2 | `RemoteToolCallback.java` | 新建 | 实现 Spring AI ToolCallback |
| 2 | `RemoteToolCallbackRegistry.java` | 新建 | 远程工具注册表 |
| 2 | `ExecuteToolRequest.java` | 新建 | `/api/ai/executeTool` 请求模型 |
| 2 | `ServerToolExecutionService.java` | 新建 | Server 标准实现，统一聚合和执行本地+远程工具 |
| 2 | `NacosToolMetadataPublisher.java` | 新建 | 运行时回写 Nacos tool metadata |
| 2 | `ToolRegistrationController.java` | 新建 | 注册 API 端点 |
| 2 | `AIController.java` | 改 | 委托 `ServerToolExecutionService` 执行 |
| 2 | `AIToolAdapter.java` | 改 | 修复硬编码 description |
| 2 | 根 `pom.xml` | 改 | 开启 `maven.compiler.parameters=true` |
| 2 | `AIToolRegistry.java` | 删 | 被 Spring AI 替代 |
| 2 | `AIToolRouter.java` | 删 | 不再需要 |
| 2 | `AIService.java` | 删 | 不再需要 |

## 8. 边缘案例

| 场景 | 处理方式 |
|------|---------|
| Server 未启动，业务系统先启动 | 注册失败仅日志告警，不阻断启动；可加重试机制 |
| 业务系统重启，重复注册 | Server 按 name 去重，覆盖旧注册 |
| 业务系统下线 | Server 调用远程工具失败时标记不可用；可加心跳保活（后期） |
| 同名工具冲突（本地 + 远程） | 本地优先，日志告警 |
| @AiParam 未指定 name，且未用 -parameters 编译 | 回退为 arg0、arg1，建议显式指定 name |
| Nacos 模式下 Server 启动后再注册新工具 | `RemoteToolCallbackRegistry` 刷新本地 MCP 工具，同时由 `NacosToolMetadataPublisher` 重新发布最新 toolSpec 到 Nacos |

## 9. 测试与验证

`ai-support-api/src/test` 下提供了一个 mock biz 应用：

- `MockBizApplication`
- `MockBizController`
- `src/test/resources/application.yml`

默认配置：

- mock biz 端口：`8081`
- 目标 Server：`ai-support.server-url=http://localhost:8080`

用于验证：

- `@AiTool` / `@AiParam` 扫描
- 启动时自动注册
- Server 运行时接收新工具
- Nacos 模式下的 tool metadata 动态回写
