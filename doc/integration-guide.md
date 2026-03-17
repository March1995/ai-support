# AI Support 接入文档

本文档面向**业务系统开发者**，指引如何将业务系统的 AI 工具接入 AI Support 中台。

---

## 目录

- [前提条件](#前提条件)
- [接入方式概览](#接入方式概览)
- [方式一：实现 AITool 接口](#方式一实现-aitool-接口)
- [方式二：使用 @McpTool 注解](#方式二使用-mcptool-注解)
- [方式三：使用 ai-support-api 注解驱动远程注册](#方式三使用-ai-support-api-注解驱动远程注册)
- [部署模式](#部署模式)
- [客户端调用](#客户端调用)
- [核心类参考](#核心类参考)
- [开发规范](#开发规范)
- [常见问题](#常见问题)

---

## 前提条件

- JDK 21+
- Maven 3.x
- Spring Boot 3.5.5
- (可选) NACOS 3.x（使用 NACOS 模式时需要）

补充说明：

- 如果使用 `ai-support-api` 注解驱动远程注册，业务系统可使用 JDK 11+ / Spring Boot 2.4+ ~ 3.x
- 共享注册 DTO 已下沉到 `ai-support-common`，Server 不再依赖 `ai-support-api`

---

## 接入方式概览

AI Support 当前提供三种接入方式：

| 方式 | 适用场景 | 特点 |
|------|---------|------|
| 实现 `AITool` 接口 | 需要自定义输入输出 Schema | 灵活可控，支持完整的 Schema 定义 |
| 使用 `@McpTool` 注解 | 简单工具，快速开发 | 注解驱动，代码更简洁 |
| 使用 `ai-support-api` | 业务系统不希望直接引入 Spring AI | 在现有 Controller 方法上加 `@AiTool` 即可自动注册为远程工具 |

三种方式可以按场景组合使用。

---

## 方式一：实现 AITool 接口

### 第一步：添加依赖

在业务系统的 `pom.xml` 中添加依赖：

**使用 BOM 方式（推荐）：**

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>com.umax.ai.support</groupId>
            <artifactId>ai-support-bom</artifactId>
            <version>1.0.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <dependency>
        <groupId>com.umax.ai.support</groupId>
        <artifactId>ai-support-core</artifactId>
    </dependency>
</dependencies>
```

**直接引用：**

```xml
<dependency>
    <groupId>com.umax.ai.support</groupId>
    <artifactId>ai-support-core</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 第二步：实现 AITool 接口

```java
import com.umax.ai.support.core.AITool;
import com.umax.ai.support.core.model.AIRequest;
import com.umax.ai.support.core.model.AIResponse;
import com.umax.ai.support.core.model.ToolSchema;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Service;

@Service("order_analysis")  // Bean 名称即为工具 ID
public class OrderAnalysisTool implements AITool {

    @Override
    public String getToolId() {
        return "order_analysis";
    }

    @Override
    public String getToolName() {
        return "order_analysis";
    }

    @Override
    public Class<?> getClazz() {
        return OrderAnalysisTool.class;
    }

    @Override
    public Object getInstance() {
        return this;
    }

    // 定义输入参数
    @Override
    public ToolSchema getInputSchema() {
        ToolSchema schema = new ToolSchema();
        schema.addField("order_id", "string", true, "订单ID");
        schema.addField("user_id", "string", false, "用户ID");
        return schema;
    }

    // 定义输出参数
    @Override
    public ToolSchema getOutputSchema() {
        ToolSchema schema = new ToolSchema();
        schema.addField("fraud_score", "number", true, "欺诈评分(0-1)");
        schema.addField("recommendation", "string", true, "建议操作");
        return schema;
    }

    // 简单调用（单参数）
    @Override
    public AIResponse execute(String param) {
        AIResponse response = new AIResponse();
        response.add("fraud_score", calculateFraudScore(param));
        response.add("recommendation", "审核订单");
        return response;
    }

    // 带上下文调用（AIRequest + ToolContext）
    @Override
    public AIResponse execute(AIRequest request, ToolContext context) {
        String orderId = request.get("order_id").toString();
        double score = calculateFraudScore(orderId);

        AIResponse response = new AIResponse();
        response.add("fraud_score", score);
        response.add("recommendation", score > 0.7 ? "拒绝订单" : "审核订单");
        return response;
    }

    // MCP 工具调用入口（String + ToolContext）
    // 需要添加 @Tool 注解以被 AIToolAdapter 适配
    @Override
    @org.springframework.ai.tool.annotation.Tool(description = "分析订单欺诈风险")
    public AIResponse execute(String orderId, ToolContext context) {
        // 可从 context 获取租户等信息
        // context.getContext().get("tenantId");
        double score = calculateFraudScore(orderId);

        AIResponse response = new AIResponse();
        response.add("fraud_score", score);
        response.add("recommendation", score > 0.7 ? "拒绝订单" : "审核订单");
        return response;
    }

    private double calculateFraudScore(String orderId) {
        // 替换为实际业务逻辑
        return Math.random();
    }
}
```

### AITool 接口方法说明

| 方法 | 说明 |
|------|------|
| `getToolId()` | 工具唯一标识，与 `@Service` 的 Bean 名称保持一致 |
| `getToolName()` | 工具名称，用于 MCP 工具定义中的 `name` 字段 |
| `getClazz()` | 返回工具实现类的 Class 对象，供反射使用 |
| `getInstance()` | 返回工具实例（通常返回 `this`），供反射调用使用 |
| `getInputSchema()` | 定义工具的输入参数 Schema |
| `getOutputSchema()` | 定义工具的输出参数 Schema |
| `execute(String)` | 简单执行入口 |
| `execute(AIRequest, ToolContext)` | 完整执行入口，带请求参数和上下文 |
| `execute(String, ToolContext)` | MCP 适配入口，`AIToolAdapter` 通过反射调用此方法 |

### ToolSchema 字段类型

| 类型 | 说明 |
|------|------|
| `string` | 字符串类型 |
| `number` | 数字类型（整数或浮点数） |
| `boolean` | 布尔类型 |

---

## 方式二：使用 @McpTool 注解

适用于不需要自定义 Schema 的简单工具，使用注解即可声明。

### 添加依赖

除了 `ai-support-core`，还需要 MCP 注解依赖（已由 `ai-support-server` 模块传递引入）：

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-mcp-annotations</artifactId>
</dependency>
```

### 实现工具

```java
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springaicommunity.mcp.context.McpSyncRequestContext;
import org.springframework.stereotype.Component;

@Component
public class CalculatorTool {

    @McpTool(name = "add", description = "两数相加")
    public int add(
            @McpToolParam(description = "第一个数", required = true) int a,
            @McpToolParam(description = "第二个数", required = true) int b) {
        return a + b;
    }

    @McpTool(name = "calculate-area",
            description = "计算矩形面积",
            annotations = @McpTool.McpAnnotations(
                    title = "矩形面积计算器",
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true
            ))
    public String calculateRectangleArea(
            @McpToolParam(description = "宽度", required = true) double width,
            @McpToolParam(description = "高度", required = true) double height) {
        return width * height + " 平方单位";
    }

    // 支持请求上下文，可发送日志、进度通知
    @McpTool(name = "process-data", description = "处理数据")
    public String processData(
            McpSyncRequestContext context,
            @McpToolParam(description = "要处理的数据", required = true) String data) {

        context.info("开始处理数据: " + data);
        context.progress(p -> p.progress(0.5).total(1.0).message("处理中..."));

        return "处理完成: " + data.toUpperCase();
    }
}
```

### @McpTool 注解参数

| 参数 | 说明 |
|------|------|
| `name` | 工具名称（全局唯一） |
| `description` | 工具描述，AI 模型据此判断何时调用 |
| `annotations` | 可选的工具元信息（readOnly、destructive、idempotent 等） |

### @McpToolParam 注解参数

| 参数 | 说明 |
|------|------|
| `description` | 参数描述 |
| `required` | 是否必填，默认 `false` |

---

## 方式三：使用 ai-support-api 注解驱动远程注册

适用于已有业务系统不想直接引入 `spring-ai-model` / `AITool` 接口的场景。业务系统只需要依赖 `ai-support-api`，在现有 Controller 方法上加注解即可。

### 第一步：添加依赖

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>com.umax.ai.support</groupId>
            <artifactId>ai-support-bom</artifactId>
            <version>1.0.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <dependency>
        <groupId>com.umax.ai.support</groupId>
        <artifactId>ai-support-api</artifactId>
    </dependency>
</dependencies>
```

### 第二步：配置 Server 地址

```yaml
ai-support:
  server-url: http://localhost:8080
```

可选配置：

```yaml
ai-support:
  base-url: http://localhost:8081
```

`base-url` 用于显式指定业务系统对外可回调地址；未配置时默认推断为 `http://localhost:${server.port}`。

### 第三步：在现有 Controller 方法上加注解

```java
import com.umax.ai.support.api.annotation.AiParam;
import com.umax.ai.support.api.annotation.AiTool;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/biz")
public class OrderController {

    @AiTool(name = "order_summary", description = "汇总订单关键信息")
    @PostMapping("/order/summary")
    public String orderSummary(@RequestBody OrderSummaryRequest request) {
        return "{\"orderId\":\"" + request.getOrderId() + "\",\"status\":\"PAID\"}";
    }

    public static class OrderSummaryRequest {
        @AiParam(name = "orderId", description = "订单ID", required = true)
        private String orderId;

        public String getOrderId() {
            return orderId;
        }

        public void setOrderId(String orderId) {
            this.orderId = orderId;
        }
    }
}
```

### 第四步：启动后自动注册

应用启动后，`AiToolAutoRegistrar` 会在 `ApplicationReadyEvent` 时：

1. 扫描所有 `@AiTool` 方法
2. 组装 `ToolRegistration`
3. 自动调用 `POST /api/tools/register`
4. 将业务系统方法注册为 Server 侧远程工具

### 本地验证示例

`ai-support-api/src/test` 内置了一个 mock biz 示例应用，可直接用于验证：

- `MockBizApplication`
- `MockBizController`
- `src/test/resources/application.yml`

默认配置：

- 业务系统端口：`8081`
- 注册目标：`ai-support.server-url=http://localhost:8080`

---

## 部署模式

### 模式一：HTTP 直连

业务系统将工具实现部署在 `ai-support-server` 中，Client 通过 HTTP 直连 Server。

**Server 配置** (`application.yml`)：

```yaml
spring:
  application:
    name: ai-support-server-mcp
  ai:
    mcp:
      server:
        name: ai-support-server-mcp
        version: 1.0.0
        type: SYNC
        protocol: STREAMABLE
        request-timeout: 20s
        streamable-http:
          mcp-endpoint: /mcp
          keep-alive-interval: 30s
```

**Client 配置** (`application.yml`)：

```yaml
spring:
  ai:
    mcp:
      client:
        enabled: true
        type: SYNC
        request-timeout: 600s
        toolcallback:
          enabled: true
        streamable-http:
          connections:
            server1:
              url: http://your-server-host:8080
```

### 模式二：NACOS 注册发现

适用于微服务架构，Server 自动注册到 NACOS，Client 通过服务名发现 Server。

**Server 配置** (`application.yml`)：

```yaml
spring:
  ai:
    mcp:
      server:
        name: ai-support-server-mcp
        version: 1.0.0
        type: SYNC
        protocol: STREAMABLE
        request-timeout: 20s
        streamable-http:
          mcp-endpoint: /mcp
          keep-alive-interval: 30s
    alibaba:
      mcp:
        nacos:
          server-addr: your-nacos-host:8848
          namespace: public
          username: nacos
          password: nacos
          register:
            enabled: true
```

**Client 配置** (`application.yml`)：

```yaml
spring:
  ai:
    alibaba:
      mcp:
        nacos:
          client:
            enabled: true
            streamable:
              connections:
                server1:
                  service-name: ai-support-server-mcp
                  version: 1.0.0
            configs:
              server1:
                namespace: public
                server-addr: your-nacos-host:8848
                username: nacos
                password: nacos
    mcp:
      client:
        enabled: true
        type: SYNC
        request-timeout: 600s
        toolcallback:
          enabled: true
```

补充说明：

- `ai-support-server-nacos` 在启动后接收到新的远程工具注册时，会自动把最新 tool 列表重新发布到 Nacos
- 如果 Nacos 中残留了当前版本的旧动态工具 metadata，当前需要先手动清理，再按当前本地静态工具重新启动注册
- Client 如果使用 `spring.ai.mcp.client.type: SYNC`，工具回调 Provider 也应使用 sync 版本，不要硬编码 async Bean 名称

---

## 客户端调用

### 方式一：通过 ChatClient 调用（推荐）

AI 大模型自动选择并调用合适的工具：

```java
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;

@Service
public class MyBusinessService {

    @Autowired
    private ChatClient.Builder chatClientBuilder;

    @Autowired
    private SyncMcpToolCallbackProvider toolCallbackProvider;

    public String analyzeOrder(String orderId) {
        ChatClient chatClient = chatClientBuilder
                .defaultToolCallbacks(toolCallbackProvider.getToolCallbacks())
                .defaultToolContext(Map.of("tenantId", "your-tenant"))
                .build();

        return chatClient.prompt("分析订单 " + orderId + " 的欺诈风险")
                .call().content();
    }
}
```

### 方式二：通过 REST API 直接调用

```bash
curl -X POST http://localhost:8080/api/ai/order_analysis \
  -H "Content-Type: application/json" \
  -H "Tenant-Id: your-tenant" \
  -d '{"order_id":"ORD_001","user_id":"USR_123"}'
```

**响应示例：**

```json
{
  "results": {
    "fraud_score": 0.35,
    "recommendation": "审核订单"
  }
}
```

### REST API 参考

```
POST /api/ai/executeTool

请求头：
  - Content-Type: application/json（必须）
  - User-Id: 用户标识（可选）
  - Tenant-Id: 租户标识（可选）

请求体：
  {
    "toolId": "工具 ID（如 add、weather_query）",
    "arguments": {
      "...": "工具输入参数"
    }
  }

响应体：
  工具返回的文本或 JSON 字符串
```

---

## 核心类参考

### AITool

工具标准接口，所有通过接口方式接入的工具必须实现此接口。

```java
public interface AITool {
    String getToolId();
    String getToolName();
    Class<?> getClazz();
    Object getInstance();
    ToolSchema getInputSchema();
    ToolSchema getOutputSchema();
    AIResponse execute(String param);
    AIResponse execute(AIRequest request, ToolContext context);
    AIResponse execute(String request, ToolContext context);
}
```

### ToolSchema

定义工具的输入/输出参数格式：

```java
ToolSchema schema = new ToolSchema();
schema.addField("字段名", "类型", 是否必填, "描述");
// 示例
schema.addField("city", "string", true, "城市名称");
schema.addField("temperature", "number", true, "温度");
schema.addField("is_valid", "boolean", false, "是否有效");
```

### AIRequest

请求对象，封装工具调用参数：

```java
AIRequest request = new AIRequest();
request.add("order_id", "ORD_001");
String orderId = request.get("order_id").toString();
```

### AIResponse

响应对象，封装工具执行结果：

```java
AIResponse response = new AIResponse();
response.add("fraud_score", 0.35);
response.add("recommendation", "审核订单");
```

### AIToolContext

执行上下文，包含用户、租户等信息：

| 字段 | 类型 | 说明 |
|------|------|------|
| `userId` | String | 用户标识 |
| `tenantId` | String | 租户标识 |
| `runId` | String | 执行运行 ID |
| `auth` | Map | 认证/授权信息 |

---

## 开发规范

### 工具 ID 命名

- 使用小写字母 + 下划线，如 `order_analysis`、`weather_query`
- 全局唯一，不可重复
- `@Service` 注解的 Bean 名称需与 `getToolId()` 返回值一致

### 字段类型

仅支持三种类型：`string`、`number`、`boolean`

### 异常处理

工具实现需自行处理异常，避免将内部异常直接抛出。建议在 `AIResponse` 中返回错误信息。

### 工具描述

`@Tool` 注解的 `description` 和 `@McpTool` 注解的 `description` 要清晰准确描述工具功能，AI 大模型据此判断何时调用该工具。

---

## 常见问题

### 1. Client 启动后提示 "No tools found"

- 检查 Server 是否已启动
- 检查 Client 配置中 Server 地址是否正确
- 检查 Server 端是否有工具实现类被正确扫描（包路径需在 `com.umax.ai.support` 下）

### 2. 工具未被自动发现

- 确认工具类添加了 `@Service` 或 `@Component` 注解
- 确认工具类在 Spring 组件扫描范围内
- 实现 `AITool` 接口时，确认 `getClazz()` 和 `getInstance()` 返回正确

### 3. NACOS 模式下 Server 注册失败

- 检查 NACOS 3.x 是否已启动并支持 MCP Registry
- 检查 `server-addr`、`namespace`、`username`、`password` 配置是否正确
- 查看 Server 启动日志中的 NACOS 连接信息

### 4. 工具调用超时

- Server 端默认超时 20s，Client 端默认超时 600s
- 耗时较长的工具可在配置中调大 `request-timeout`
- 考虑将 `type` 设为 `ASYNC` 实现异步调用

### 5. 远程工具已注册，但 AI 调用时找不到

- HTTP 直连模式下，Server 会在运行时刷新本地 `McpSyncServer` 工具列表
- Nacos 模式下，Server 还会重新回写最新 tool metadata 到 Nacos
- 如果是重启后的首轮调用异常，先确认业务系统是否已经重新注册远程工具；未注册前 Nacos 中只会保留本地静态工具
- 如果仍不可见，优先检查业务系统注册日志和 Server 侧 `RemoteToolCallbackRegistry` 日志

### 6. 调用 `/api/ai/executeTool` 时工具参数未生效

- 确认请求体使用 `toolId + arguments` 结构
- `arguments` 必须是 JSON 对象，键名与工具参数名保持一致
- `@AiParam` 未显式指定 name 且业务系统未开启 `-parameters` 时，注册侧可能会回退为 `arg0/arg1`

### 7. Nacos Client 启动提示缺少 `ToolCallbackProvider`

- 检查 `spring.ai.mcp.client.type` 是 `SYNC` 还是 `ASYNC`
- Provider 注入方式必须与 `type` 对应
- `type=SYNC` 时不要写死 `distributedAsyncToolCallback`

### 8. `server-nacos` 启动提示 `Local tools list is not compatible with tools list in Nacos`

- 这是同版本 Nacos metadata 中残留了旧动态工具，而当前 Server 启动时这些工具还没重新注册
- 当前需要先手动清理这类不兼容 metadata，再按本地静态工具重新启动注册
- 如果清理后仍然报错，优先检查 Nacos 账号是否具备删除 MCP metadata 的权限
