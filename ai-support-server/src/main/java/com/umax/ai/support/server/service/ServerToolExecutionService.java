package com.umax.ai.support.server.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.umax.ai.support.server.protocol.core.RemoteToolCallbackRegistry;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ServerToolExecutionService {

    private static final Logger log = LoggerFactory.getLogger(ServerToolExecutionService.class);

    private final ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> mcpToolSpecificationsProvider;
    private final ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> callbackToolSpecificationsProvider;
    private final RemoteToolCallbackRegistry remoteToolCallbackRegistry;
    private final ObjectMapper objectMapper;
    private final Set<String> loggedConflicts = ConcurrentHashMap.newKeySet();

    public ServerToolExecutionService(
            @Qualifier("toolSpecs")
            ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> mcpToolSpecificationsProvider,
            @Qualifier("syncTools")
            ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> callbackToolSpecificationsProvider,
            RemoteToolCallbackRegistry remoteToolCallbackRegistry,
            ObjectMapper objectMapper) {
        this.mcpToolSpecificationsProvider = mcpToolSpecificationsProvider;
        this.callbackToolSpecificationsProvider = callbackToolSpecificationsProvider;
        this.remoteToolCallbackRegistry = remoteToolCallbackRegistry;
        this.objectMapper = objectMapper;
    }

    public List<McpServerFeatures.SyncToolSpecification> getAllTools() {
        LinkedHashMap<String, ToolHolder> tools = new LinkedHashMap<>();
        mergeTools(tools, getToolSpecifications(mcpToolSpecificationsProvider), ToolSource.MCP_ANNOTATION);
        mergeTools(tools, getToolSpecifications(callbackToolSpecificationsProvider), ToolSource.AI_TOOL);
        mergeTools(tools, remoteToolCallbackRegistry.getToolSpecifications(), ToolSource.REMOTE);
        return tools.values().stream()
                .map(ToolHolder::specification)
                .toList();
    }

    public Optional<McpServerFeatures.SyncToolSpecification> findTool(String toolId) {
        if (!hasText(toolId)) {
            return Optional.empty();
        }
        return getAllTools().stream()
                .filter(specification -> toolId.equals(specification.tool().name()))
                .findFirst();
    }

    public String executeTool(String toolId, Map<String, Object> arguments) {
        McpServerFeatures.SyncToolSpecification tool = findTool(toolId)
                .orElseThrow(() -> new RuntimeException("Tool not found: " + toolId));

        McpSchema.CallToolResult result = invoke(toolId, tool, arguments == null ? Collections.emptyMap() : arguments);
        return renderResult(result);
    }

    private List<McpServerFeatures.SyncToolSpecification> getToolSpecifications(
            ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> provider) {
        return provider.orderedStream()
                .flatMap(List::stream)
                .toList();
    }

    private void mergeTools(LinkedHashMap<String, ToolHolder> merged,
                            List<McpServerFeatures.SyncToolSpecification> specifications,
                            ToolSource source) {
        if (specifications == null || specifications.isEmpty()) {
            return;
        }

        for (McpServerFeatures.SyncToolSpecification specification : specifications) {
            if (specification == null || specification.tool() == null || !hasText(specification.tool().name())) {
                continue;
            }

            String toolName = specification.tool().name();
            ToolHolder existing = merged.get(toolName);
            if (existing == null) {
                merged.put(toolName, new ToolHolder(source, specification));
                continue;
            }

            String conflictKey = toolName + ":" + existing.source().name() + ":" + source.name();
            if (loggedConflicts.add(conflictKey)) {
                log.warn("[ai-support] Tool conflict detected, keep {}, ignore {}: {}",
                        existing.source().displayName, source.displayName, toolName);
            }
        }
    }

    private McpSchema.CallToolResult invoke(String toolId,
                                            McpServerFeatures.SyncToolSpecification specification,
                                            Map<String, Object> arguments) {
        if (specification.callHandler() != null) {
            return specification.callHandler().apply(null, new McpSchema.CallToolRequest(toolId, arguments, Collections.emptyMap()));
        }
        if (specification.call() != null) {
            return specification.call().apply(null, arguments);
        }
        throw new IllegalStateException("Tool is not executable: " + toolId);
    }

    private String renderResult(McpSchema.CallToolResult result) {
        if (result == null) {
            return "";
        }

        if (Boolean.TRUE.equals(result.isError())) {
            return writeJson(Map.of("error", extractTextContent(result)));
        }

        if (result.structuredContent() != null) {
            return writeJson(result.structuredContent());
        }

        String text = extractTextContent(result);
        if (text != null) {
            return text;
        }

        if (result.content() == null || result.content().isEmpty()) {
            return "";
        }

        return writeJson(result.content());
    }

    private String extractTextContent(McpSchema.CallToolResult result) {
        if (result.content() == null || result.content().isEmpty()) {
            return null;
        }

        if (result.content().size() == 1 && result.content().getFirst() instanceof McpSchema.TextContent textContent) {
            return textContent.text();
        }
        return writeJson(result.content());
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize tool result", e);
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private record ToolHolder(ToolSource source, McpServerFeatures.SyncToolSpecification specification) {
    }

    private enum ToolSource {
        MCP_ANNOTATION("@McpTool"),
        AI_TOOL("AITool"),
        REMOTE("RemoteTool");

        private final String displayName;

        ToolSource(String displayName) {
            this.displayName = displayName;
        }
    }
}
