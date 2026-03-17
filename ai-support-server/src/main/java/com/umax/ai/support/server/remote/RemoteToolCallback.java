package com.umax.ai.support.server.remote;

import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.common.model.ToolRegistration.ParamSchema;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 远程工具回调，实现 Spring AI ToolCallback。
 * execute 时通过 HTTP 调用业务系统的 endpoint。
 */
public class RemoteToolCallback implements ToolCallback {

    private static final Logger log = Logger.getLogger(RemoteToolCallback.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final ToolRegistration registration;
    private final ToolDefinition toolDefinition;

    public RemoteToolCallback(ToolRegistration registration) {
        this.registration = registration;
        this.toolDefinition = ToolDefinition.builder()
                .name(registration.getName())
                .description(registration.getDescription())
                .inputSchema(buildInputSchema(registration))
                .build();
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return toolDefinition;
    }

    @Override
    public String call(String toolInput) {
        try {
            HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(registration.getEndpoint()))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(30));

            if ("GET".equalsIgnoreCase(registration.getHttpMethod())) {
                requestBuilder.GET();
            } else {
                requestBuilder.POST(HttpRequest.BodyPublishers.ofString(toolInput));
            }

            HttpResponse<String> response = HTTP_CLIENT.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return response.body();
            } else {
                String error = "Remote tool [" + registration.getName() + "] returned status " + response.statusCode();
                log.warning(error + ": " + response.body());
                return "{\"error\":\"" + error + "\"}";
            }
        } catch (Exception e) {
            log.log(Level.SEVERE, "Failed to call remote tool: " + registration.getName(), e);
            return "{\"error\":\"Failed to call remote tool: " + e.getMessage() + "\"}";
        }
    }

    public String getName() {
        return registration.getName();
    }

    public McpServerFeatures.SyncToolSpecification toSyncToolSpecification() {
        ToolDefinition definition = getToolDefinition();
        McpSchema.Tool tool = new McpSchema.Tool(
                definition.name(),
                null,
                definition.description(),
                toJsonSchema(definition.inputSchema()),
                null,
                null,
                null
        );
        return new McpServerFeatures.SyncToolSpecification(tool, (exchange, arguments) -> {
            try {
                String input = MAPPER.writeValueAsString(arguments == null ? Collections.emptyMap() : arguments);
                return new McpSchema.CallToolResult(call(input), false);
            } catch (Exception e) {
                return new McpSchema.CallToolResult(e.getMessage(), true);
            }
        });
    }

    private static String buildInputSchema(ToolRegistration reg) {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");

        ObjectNode properties = MAPPER.createObjectNode();
        ArrayNode required = MAPPER.createArrayNode();

        if (reg.getParams() != null) {
            for (ParamSchema param : reg.getParams()) {
                ObjectNode prop = MAPPER.createObjectNode();
                prop.put("type", param.getType());
                if (param.getDescription() != null && !param.getDescription().isEmpty()) {
                    prop.put("description", param.getDescription());
                }
                properties.set(param.getName(), prop);

                if (param.isRequired()) {
                    required.add(param.getName());
                }
            }
        }

        schema.set("properties", properties);
        schema.set("required", required);

        try {
            return MAPPER.writeValueAsString(schema);
        } catch (Exception e) {
            throw new RuntimeException("Failed to build input schema", e);
        }
    }

    private static McpSchema.JsonSchema toJsonSchema(String inputSchema) {
        if (inputSchema == null || inputSchema.isBlank()) {
            return new McpSchema.JsonSchema("object", Collections.emptyMap(), Collections.emptyList(), null, null, null);
        }
        try {
            Map<String, Object> schema = MAPPER.readValue(inputSchema, new TypeReference<Map<String, Object>>() {
            });
            return new McpSchema.JsonSchema(
                    (String) schema.getOrDefault("type", "object"),
                    asMap(schema.get("properties")),
                    asStringList(schema.get("required")),
                    (Boolean) schema.get("additionalProperties"),
                    asMap(schema.get("$defs")),
                    asMap(schema.get("definitions"))
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to convert tool input schema", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Collections.emptyMap();
    }

    private static List<String> asStringList(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return Collections.emptyList();
    }
}
