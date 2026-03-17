# Spring AI 1.1.2 MCP Tools 学习笔记

## 概述
Spring AI 1.1.2 支持 Model Context Protocol (MCP) 的完整集成，允许与外部工具和服务进行标准化通信。

## MCP 工具注册和查看方法

### 1. 使用 `McpSyncClient.listTools()`

```java
@Autowired
private List<McpSyncClient> mcpSyncClients;

public void showAllMcpTools() {
    // 获取所有同步客户端
    for (McpSyncClient client : mcpSyncClients) {
        // 获取服务器信息
        System.out.println("Server: " + client.getServerInfo().name());
        System.out.println("Version: " + client.getServerInfo().version());

        // 列出所有可用工具
        List<McpSchema.Tool> tools = client.listTools();
        System.out.println("Available tools: " + tools.size());

        // 显示每个工具的详细信息
        for (McpSchema.Tool tool : tools) {
            System.out.println("  - Tool: " + tool.name());
            System.out.println("    Description: " + tool.description());
            System.out.println("    Input Schema: " + tool.inputSchema());
            System.out.println("    Metadata: " + tool.metadata());
        }
        System.out.println("----------------------------------------");
    }
}

// 使用特定客户端
public void showToolsForClient(String serverName) {
    List<McpSyncClient> selectedClients = mcpSyncClients.stream()
        .filter(c -> serverName.equals(c.getServerInfo().name()))
        .toList();

    if (!selectedClients.isEmpty()) {
        McpSyncClient client = selectedClients.get(0);
        List<McpSchema.Tool> tools = client.listTools();
        System.out.println("Tools for " + serverName + ": " + tools.size());

        tools.forEach(tool ->
            System.out.println("  - " + tool.name() + ": " + tool.description()));
    }
}
```

### 2. 使用 `ToolCallbackProvider`

```java
@Autowired
private SyncMcpToolCallbackProvider toolCallbackProvider;

public void showToolsViaToolCallbackProvider() {
    // 获取所有工具回调
    ToolCallback[] toolCallbacks = toolCallbackProvider.getToolCallbacks();

    System.out.println("Total available tools: " + toolCallbacks.length);

    for (ToolCallback callback : toolCallbacks) {
        System.out.println("  - " + callback.getName());
        System.out.println("    Description: " + callback.getDescription());
        System.out.println("    Type: " + callback.getType());
    }
}

public void createCustomToolCallbackProvider(Set<String> allowedServerNames) {
    // 过滤指定的服务器
    List<McpSyncClient> selectedClients = mcpSyncClients.stream()
        .filter(c -> allowedServerNames.contains(c.getServerInfo().name()))
        .toList();

    // 创建特定的 provider
    ToolCallbackProvider provider = new SyncMcpToolCallbackProvider(selectedClients);

    // 获取过滤后的工具
    ToolCallback[] filteredCallbacks = provider.getToolCallbacks();

    System.out.println("Filtered tools from " + allowedServerNames + ": " + filteredCallbacks.length);

    for (ToolCallback callback : filteredCallbacks) {
        System.out.println("  - " + callback.getName());
    }
}
```

### 3. 使用工具助手类

```java
import org.springframework.ai.mcp.tool.McpToolUtils;

public void showToolsUsingUtils() {
    // 从同步客户端获取工具
    List<ToolCallback> syncCallbacks = McpToolUtils.getToolCallbacksFromSyncClients(mcpSyncClients);

    System.out.println("Sync tools: " + syncCallbacks.size());

    // 从异步客户端获取工具（如果有）
    List<McpAsyncClient> asyncClients = // 获取异步客户端
    List<ToolCallback> asyncCallbacks = McpToolUtils.getToolCallbacksFromAsyncClients(asyncClients);

    System.out.println("Async tools: " + asyncCallbacks.size());
}
```

### 4. 创建工具查看端点

```java
@RestController
@RequestMapping("/api/mcp")
public class McpController {

    private final List<McpSyncClient> mcpSyncClients;

    public McpController(List<McpSyncClient> mcpSyncClients) {
        this.mcpSyncClients = mcpSyncClients;
    }

    @GetMapping("/clients")
    public List<Map<String, String>> getClientsInfo() {
        List<Map<String, String>> clients = new ArrayList<>();

        for (McpSyncClient client : mcpSyncClients) {
            Map<String, String> clientInfo = new HashMap<>();
            clientInfo.put("name", client.getServerInfo().name());
            clientInfo.put("version", client.getServerInfo().version());
            clientInfo.put("version", client.getServerInfo().version());
            clients.add(clientInfo);
        }

        return clients;
    }

    @GetMapping("/tools")
    public List<Map<String, Object>> getAllTools() {
        List<Map<String, Object>> allTools = new ArrayList<>();

        for (McpSyncClient client : mcpSyncClients) {
            List<McpSchema.Tool> tools = client.listTools();

            for (McpSchema.Tool tool : tools) {
                Map<String, Object> toolInfo = new HashMap<>();
                toolInfo.put("serverName", client.getServerInfo().name());
                toolInfo.put("name", tool.name());
                toolInfo.put("description", tool.description());
                toolInfo.put("inputSchema", tool.inputSchema());
                toolInfo.put("metadata", tool.metadata());
                allTools.add(toolInfo);
            }
        }

        return allTools;
    }

    @GetMapping("/tools/{serverName}")
    public List<Map<String, Object>> getToolsByServer(@PathVariable String serverName) {
        List<Map<String, Object>> toolsList = new ArrayList<>();

        List<McpSyncClient> selectedClients = mcpSyncClients.stream()
            .filter(c -> serverName.equals(c.getServerInfo().name()))
            .toList();

        if (selectedClients.isEmpty()) {
            return toolsList;
        }

        McpSyncClient client = selectedClients.get(0);
        List<McpSchema.Tool> tools = client.listTools();

        for (McpSchema.Tool tool : tools) {
            Map<String, Object> toolInfo = new HashMap<>();
            toolInfo.put("serverName", client.getServerInfo().name());
            toolInfo.put("name", tool.name());
            toolInfo.put("description", tool.description());
            toolInfo.put("inputSchema", tool.inputSchema());
            toolInfo.put("metadata", tool.metadata());
            toolsList.add(toolInfo);
        }

        return toolsList;
    }
}
```

### 5. 处理工具列表变更

```java
@Component
public class ToolListChangeHandler {

    @EventListener
    public void handleToolListChanged(@McpToolListChanged List<McpSchema.Tool> updatedTools) {
        System.out.println("Tool list updated: " + updatedTools.size() + " tools available");

        for (McpSchema.Tool tool : updatedTools) {
            System.out.println("  - " + tool.name() + ": " + tool.description());
        }

        // 可以在这里更新内部工具注册表
        toolRegistry.updateAllTools(updatedTools);
    }

    @McpToolListChanged(clients = "specific-server")
    public void handleServerToolUpdate(List<McpSchema.Tool> updatedTools) {
        System.out.println("Specific server tools updated");
        processServerTools("specific-server", updatedTools);
    }
}
```

## 实际使用示例

### 1. 检查服务器连接状态

```java
@Scheduled(fixedRate = 30000) // 每30秒检查一次
public void checkServerConnections() {
    for (McpSyncClient client : mcpSyncClients) {
        try {
            // 尝试获取工具列表来验证连接
            List<McpSchema.Tool> tools = client.listTools();
            System.out.println(client.getServerInfo().name() + ": OK (" + tools.size() + " tools)");
        } catch (Exception e) {
            System.err.println(client.getServerInfo().name() + ": Error - " + e.getMessage());
        }
    }
}
```

### 2. 工具使用统计

```java
@Component
public class ToolUsageTracker {

    private final Map<String, Integer> toolUsageCount = new ConcurrentHashMap<>();

    public void recordToolUsage(String toolName) {
        toolUsageCount.merge(toolName, 1, Integer::sum);
    }

    public Map<String, Integer> getUsageStats() {
        return new HashMap<>(toolUsageCount);
    }

    public void showMostUsedTools() {
        toolUsageCount.entrySet().stream()
            .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
            .limit(10)
            .forEach(entry ->
                System.out.println(entry.getKey() + ": " + entry.getValue() + " uses"));
    }
}
```

## 配置说明

确保在 `application.yml` 中配置了 MCP 客户端：

```yaml
spring:
  ai:
    mcp:
      client:
        connections:
          weather-server:
            url: http://localhost:8080
          calculator-server:
            url: http://localhost:9090
          # 或使用其他连接方式
          file-server:
            type: STDIO
            command: npx -y @modelcontextprotocol/server-filesystem /path/to/dir
```

## 总结

通过以上方法，你可以：
1. 查看所有已注册的 MCP 工具
2. 获取工具的详细信息（名称、描述、参数等）
3. 监听工具列表变更事件
4. 按服务器筛选工具
5. 通过 REST API 暴露工具信息
6. 跟踪工具使用情况

Spring AI 的 MCP 集成提供了完整的工具管理功能，使得与外部服务的交互变得简单和标准化。