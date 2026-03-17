# AI Support - 企业级 AI 能力中台

基于 Spring AI + MCP 协议构建的 AI 能力中台，实现业务系统**零配置接入 AI 功能**。

---

## 核心价值

| 传统方案 | 本方案 |
|---------|--------|
| 业务系统需手动配置 AI 服务 | 实现 `AITool` 接口即自动集成 |
| 需平台团队开发 AI 功能 | 业务系统自主实现、自主注册 |
| 接入成本高（2 周+） | 10 分钟完成接入 |

---

## 技术栈

| 组件 | 技术 | 版本 |
|------|------|------|
| 语言 | Java | 21 |
| 构建工具 | Maven | 3.x |
| 核心框架 | Spring Boot | 3.5.5 |
| AI 框架 | Spring AI | 1.1.2 |
| AI 扩展 | Spring AI Alibaba | 1.1.2.0 |
| 注册中心 | NACOS | 3.x |
| 通信协议 | MCP (Model Context Protocol) | Streamable HTTP |

---

## 项目结构

``` 
ai-support/
├── ai-support-bom/              # 依赖版本管理 (BOM)
├── ai-support-common/           # 跨模块共享 DTO / 公共模型
├── ai-support-core/             # 核心接口、模型、适配器
├── ai-support-api/              # 业务系统轻量 SDK（注解扫描 + 自动注册）
├── ai-support-server/           # MCP Server (HTTP 直连模式)
├── ai-support-server-nacos/     # MCP Server (NACOS 注册模式)
├── ai-support-client/           # MCP Client (HTTP 直连模式)
├── ai-support-client-nacos/     # MCP Client (NACOS 发现模式)
└── doc/                         # 文档
    └── integration-guide.md     # 接入文档
```

---

## 模块说明

### ai-support-bom

统一管理所有依赖版本，确保各模块间版本一致。管理 Spring Boot、Spring AI、Spring AI Alibaba 等核心依赖。

### ai-support-common

跨模块共享的公共模型模块：

- **`ToolRegistration`** - 远程工具注册 DTO
- 用于解耦 `ai-support-api` 与 `ai-support-server*`
- `server` 模块不再依赖 `api` 模块，公共代码统一沉淀到 `common`

### ai-support-core

核心模块，包含公共接口和模型类：

- **`AITool`** - AI 工具标准接口，业务系统实现此接口即可接入
- **`AIToolAdapter`** - 将 `AITool` 适配为 Spring AI `ToolCallback`，自动注册到 MCP Server
- **`AiToolProviderConfig`** - 自动配置类，只提供本地 `AITool -> ToolCallback` 适配
- **数据模型** - `AIRequest`、`AIResponse`、`ToolSchema`、`AIToolContext`

### ai-support-api

面向业务系统的轻量接入 SDK：

- 提供 `@AiTool`、`@AiParam` 注解
- 启动时扫描业务 Controller 方法并自动向 Server 注册远程工具
- 通过配置文件 `ai-support.server-url` 指定 AI Support Server 地址
- `src/test` 下提供了一个 mock biz 示例应用，默认使用 `http://localhost:8080` 注册，应用端口为 `8081`

### ai-support-server

基于 HTTP 直连的 MCP Server 实现：

- 通过 Streamable HTTP 协议暴露 MCP 端点（`/mcp`）
- 提供 REST API（`POST /api/ai/executeTool`）供直接调试调用
- 自动发现并注册所有 `AITool` 实现
- 作为 Server 标准实现，通过 `ServerToolExecutionService` 统一聚合 `@McpTool`、`AITool` 与远程动态注册工具
- 接收 `ai-support-api` 注册的远程工具，并在运行时刷新 `McpSyncServer`
- 包含示例工具：`WeatherQueryTool`、`OrderAnalysis`

### ai-support-server-nacos

在 `ai-support-server` 基础上集成 NACOS 3.x MCP Registry：

- 启动时自动将工具注册到 NACOS MCP Registry
- Server 启动后新注册的远程工具会同步刷新本地 MCP Server，并重新回写 NACOS 中的 tool metadata
- 支持通过 NACOS 进行服务发现和管理
- 适用于微服务架构下的分布式部署

### ai-support-client

基于 HTTP 直连的 MCP Client 实现：

- 连接 MCP Server 自动发现可用工具
- 集成 `ChatClient`，支持 AI 大模型 + 工具调用
- 提供交互式命令行界面

### ai-support-client-nacos

在 `ai-support-client` 基础上集成 NACOS 服务发现：

- 通过 NACOS 按服务名自动发现 MCP Server
- 支持版本匹配，适用于多版本部署场景

---

## 架构概览

```
                         ┌─────────────────────────────┐
                         │       NACOS 3.x             │
                         │    (MCP Registry)            │
                         └──────┬──────────────┬───────┘
                           注册 │              │ 发现
                                │              │
┌──────────────┐         ┌──────▼──────┐  ┌────▼───────────┐
│  业务系统     │         │  MCP Server │  │   MCP Client   │
│              │         │             │  │                │
│ AITool 或     │────────▶│  /mcp       │◀─│  自动发现工具   │
│ @AiTool 接入  │  部署    │  /api/ai/*  │  │  ChatClient    │
└──────────────┘         └─────────────┘  └────────────────┘
                               │                  │
                    ┌──────────▼──────────┐  ┌────▼────────────┐
                    │  ai-support-core    │  │ ai-support-api  │
                    │  本地工具适配        │  │ 注解扫描/自动注册 │
                    └──────────┬──────────┘  └────┬────────────┘
                               │                  │
                         ┌─────▼──────────────────▼─────┐
                         │      ai-support-common       │
                         │   ToolRegistration 等共享模型  │
                         └──────────────────────────────┘
```

### 工具注册与调用流程

```
1. 本地模式：业务系统实现 AITool 接口 + @Service 注解
2. 远程模式：业务系统通过 ai-support-api 在 Controller 方法上标注 @AiTool + @AiParam
3. Server 启动时注册本地工具；业务系统启动后可动态注册远程工具
4. Server 收到远程注册后，刷新本地 MCP 工具列表
5. NACOS 模式下，运行时新增远程工具后，Server 会把最新工具列表重新发布到 Nacos MCP Registry
6. MCP Client 连接 Server 或通过 Nacos 发现 Server，自动获取工具列表
7. ChatClient 调用大模型时，模型可自主选择并调用工具
```

---

## 快速开始

### 环境要求

- JDK 21+
- Maven 3.x
- (可选) NACOS 3.x（使用 NACOS 模式时需要）

### 编译项目

```bash
cd ai-support
mvn clean package
```

### 启动 Server

**方式一：HTTP 直连模式**

```bash
cd ai-support-server
mvn spring-boot:run
```

Server 启动后监听 `8080` 端口，MCP 端点为 `/mcp`。

**方式二：NACOS 注册模式**

先确保 NACOS 3.x 已启动，然后修改 `ai-support-server-nacos/src/main/resources/application.yml` 中的 NACOS 地址：

```yaml
spring:
  ai:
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

```bash
cd ai-support-server-nacos
mvn spring-boot:run
```

如果业务系统在 Server 启动后才通过 `ai-support-api` 注册新工具，`ai-support-server-nacos` 会自动把新增工具重新回写到 Nacos，无需重启 Server。

如果同版本 Server 之前已经把动态工具写入过 Nacos，而本次启动时这些远程工具还未重新注册，当前需要先手动清理这份旧 metadata，再按当前本地静态工具重新启动注册。

### 启动 Client

**方式一：HTTP 直连模式**

修改 `ai-support-client/src/main/resources/application.yml` 中的模型配置和 Server 地址：

```yaml
spring:
  ai:
    openai:
      api-key: your-api-key
      base-url: your-api-base-url
      chat:
        options:
          model: your-model-name
    mcp:
      client:
        streamable-http:
          connections:
            server1:
              url: http://localhost:8080
```

```bash
cd ai-support-client
mvn spring-boot:run
```

Client 启动后自动连接 Server，发现可用工具，进入交互式问答。

**方式二：NACOS 发现模式**

```bash
cd ai-support-client-nacos
mvn spring-boot:run
```

通过 NACOS 按服务名 `ai-support-server-mcp` 自动发现 Server。

### 验证注解驱动远程注册

`ai-support-api` 模块自带一个 mock biz 示例应用，位于 `ai-support-api/src/test`：

- 配置文件：`ai-support-api/src/test/resources/application.yml`
- 默认 Server 地址：`ai-support.server-url: http://localhost:8080`
- 默认业务应用端口：`8081`

它用于验证 `@AiTool` 扫描、注册以及 Server 侧的动态工具刷新链路。

---

## API 接口

### REST API

```
POST /api/ai/executeTool

Headers:
  Content-Type: application/json
  User-Id: (可选) 用户标识
  Tenant-Id: (可选) 租户标识

Body:
{
  "toolId": "weather_query",
  "arguments": {
    "city": "北京"
  }
}

Response:
工具返回的文本或 JSON 字符串
```

**示例：查询天气**

```bash
curl -X POST http://localhost:8080/api/ai/executeTool \
  -H "Content-Type: application/json" \
  -d '{"toolId":"weather_query","arguments":{"city":"北京"}}'
```

### MCP 协议端点

```
POST /mcp    # MCP Streamable HTTP 端点
```

MCP Client 通过此端点自动发现和调用工具，无需手动对接。

---

## 配置参考

### Server 配置 (application.yml)

```yaml
spring:
  application:
    name: ai-support-server-mcp
  ai:
    mcp:
      server:
        name: ai-support-server-mcp
        version: 1.0.0
        type: SYNC                    # SYNC 或 ASYNC
        protocol: STREAMABLE          # Streamable HTTP 协议
        request-timeout: 20s
        streamable-http:
          mcp-endpoint: /mcp
          keep-alive-interval: 30s
```

### Client 配置 (application.yml)

```yaml
server:
  port: 8081
spring:
  ai:
    openai:
      api-key: your-api-key
      base-url: your-api-base-url
      chat:
        options:
          model: your-model-name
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
              url: http://localhost:8080
```

---

## 示例工具

项目内置两种风格的示例工具：

### 1. 实现 AITool 接口（WeatherQueryTool）

通过实现 `AITool` 接口定义工具的输入输出 Schema 和执行逻辑。详见 [接入文档](doc/integration-guide.md)。

### 2. 使用 @McpTool 注解（OrderAnalysis）

通过 `@McpTool` + `@McpToolParam` 注解声明工具，更加简洁：

```java
@Component
public class OrderAnalysis {

    @McpTool(name = "add", description = "Add two numbers together")
    public int add(
            @McpToolParam(description = "First number", required = true) int a,
            @McpToolParam(description = "Second number", required = true) int b) {
        return a + b;
    }
}
```

---

## 文档

- [接入文档](doc/integration-guide.md) - 业务系统接入指南，包含完整的开发步骤和示例代码
- [远程工具注册设计](doc/remote-tool-registration-design.md) - `ai-support-api` / 动态注册 / Nacos 刷新机制说明
