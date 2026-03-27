package com.umax.ai.support.server.registry;

import com.alibaba.cloud.ai.mcp.nacos.service.NacosMcpOperationService;
import com.alibaba.cloud.ai.mcp.register.NacosMcpRegisterProperties;
import com.alibaba.nacos.api.ai.model.mcp.McpEndpointSpec;
import com.alibaba.nacos.api.ai.model.mcp.McpServerBasicInfo;
import com.alibaba.nacos.api.ai.model.mcp.McpServerDetailInfo;
import com.alibaba.nacos.api.ai.model.mcp.McpServerRemoteServiceConfig;
import com.alibaba.nacos.api.ai.model.mcp.McpServiceRef;
import com.alibaba.nacos.api.ai.model.mcp.McpTool;
import com.alibaba.nacos.api.ai.model.mcp.McpToolMeta;
import com.alibaba.nacos.api.ai.model.mcp.McpToolSpecification;
import com.alibaba.nacos.api.ai.model.mcp.registry.ServerVersionDetail;
import com.alibaba.nacos.api.exception.NacosException;
import com.umax.ai.support.server.protocol.core.RemoteToolCallback;
import com.umax.ai.support.server.protocol.core.RemoteToolRefreshHook;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerSseProperties;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class NacosToolMetadataPublisher implements RemoteToolRefreshHook {

    private static final Logger log = Logger.getLogger(NacosToolMetadataPublisher.class.getName());

    private final NacosMcpOperationService nacosMcpOperationService;
    private final McpServerProperties mcpServerProperties;
    private final NacosMcpRegisterProperties nacosMcpRegisterProperties;
    private final ObjectProvider<McpServerSseProperties> mcpServerSsePropertiesProvider;
    private final ObjectProvider<McpServerStreamableHttpProperties> mcpServerStreamableHttpPropertiesProvider;

    public NacosToolMetadataPublisher(NacosMcpOperationService nacosMcpOperationService,
                                      McpServerProperties mcpServerProperties,
                                      NacosMcpRegisterProperties nacosMcpRegisterProperties,
                                      ObjectProvider<McpServerSseProperties> mcpServerSsePropertiesProvider,
                                      ObjectProvider<McpServerStreamableHttpProperties> mcpServerStreamableHttpPropertiesProvider) {
        this.nacosMcpOperationService = nacosMcpOperationService;
        this.mcpServerProperties = mcpServerProperties;
        this.nacosMcpRegisterProperties = nacosMcpRegisterProperties;
        this.mcpServerSsePropertiesProvider = mcpServerSsePropertiesProvider;
        this.mcpServerStreamableHttpPropertiesProvider = mcpServerStreamableHttpPropertiesProvider;
    }

    public synchronized void publishCurrentTools(McpSyncServer server) {
        McpSchema.Implementation serverInfo = server.getServerInfo();
        try {
            McpServerDetailInfo existingServer = findExistingServer(serverInfo);
            McpToolSpecification toolSpecification = buildToolSpecification(server.listTools(), existingServer);
            McpServerBasicInfo serverBasicInfo = buildServerBasicInfo(serverInfo, existingServer);
            McpEndpointSpec endpointSpec = buildEndpointSpec(serverInfo, existingServer);

            if (existingServer == null) {
                nacosMcpOperationService.createMcpServer(serverInfo.name(), serverBasicInfo, toolSpecification, endpointSpec);
                log.info("[ai-support] Published MCP tools to Nacos by create: " + serverInfo.name());
                return;
            }

            boolean updated = nacosMcpOperationService.updateMcpServer(
                    serverInfo.name(),
                    serverBasicInfo,
                    toolSpecification,
                    endpointSpec
            );
            log.info("[ai-support] Published MCP tools to Nacos by update: " + serverInfo.name() + ", updated=" + updated);
        } catch (Exception e) {
            log.log(Level.WARNING, "[ai-support] Failed to publish MCP tools to Nacos: " + serverInfo.name(), e);
        }
    }

    @Override
    public void afterToolRefreshed(McpSyncServer server, RemoteToolCallback callback) {
        publishCurrentTools(server);
    }

    private McpServerDetailInfo findExistingServer(McpSchema.Implementation serverInfo) {
        try {
            return nacosMcpOperationService.getServerDetail(serverInfo.name(), serverInfo.version());
        } catch (NacosException e) {
            return null;
        }
    }

    private McpToolSpecification buildToolSpecification(List<McpSchema.Tool> tools, McpServerDetailInfo existingServer) {
        McpToolSpecification toolSpecification = new McpToolSpecification();
        List<McpTool> nacosTools = toNacosTools(tools);
        toolSpecification.setTools(nacosTools);

        Map<String, McpToolMeta> toolsMeta = mergeToolsMeta(nacosTools, existingServer);
        if (!toolsMeta.isEmpty()) {
            toolSpecification.setToolsMeta(toolsMeta);
        }
        return toolSpecification;
    }

    private List<McpTool> toNacosTools(List<McpSchema.Tool> tools) {
        if (tools == null || tools.isEmpty()) {
            return Collections.emptyList();
        }
        return tools.stream()
                .map(this::toNacosTool)
                .toList();
    }

    private McpTool toNacosTool(McpSchema.Tool tool) {
        McpTool nacosTool = new McpTool();
        nacosTool.setName(tool.name());
        nacosTool.setDescription(hasText(tool.description()) ? tool.description() : tool.title());
        nacosTool.setInputSchema(toInputSchema(tool.inputSchema()));
        return nacosTool;
    }

    private Map<String, Object> toInputSchema(McpSchema.JsonSchema inputSchema) {
        if (inputSchema == null) {
            return Collections.emptyMap();
        }

        Map<String, Object> schema = new LinkedHashMap<>();
        putIfNotBlank(schema, "type", inputSchema.type());
        putIfNotEmpty(schema, "properties", inputSchema.properties());
        putIfNotEmpty(schema, "required", inputSchema.required());
        if (inputSchema.additionalProperties() != null) {
            schema.put("additionalProperties", inputSchema.additionalProperties());
        }
        putIfNotEmpty(schema, "$defs", inputSchema.defs());
        putIfNotEmpty(schema, "definitions", inputSchema.definitions());
        return schema;
    }

    private Map<String, McpToolMeta> mergeToolsMeta(List<McpTool> tools, McpServerDetailInfo existingServer) {
        if (tools == null || tools.isEmpty() || existingServer == null || existingServer.getToolSpec() == null) {
            return Collections.emptyMap();
        }

        Map<String, McpToolMeta> existingToolsMeta = existingServer.getToolSpec().getToolsMeta();
        if (existingToolsMeta == null || existingToolsMeta.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<String, McpToolMeta> mergedToolsMeta = new LinkedHashMap<>();
        for (McpTool tool : tools) {
            McpToolMeta toolMeta = existingToolsMeta.get(tool.getName());
            if (toolMeta != null) {
                mergedToolsMeta.put(tool.getName(), toolMeta);
            }
        }
        return mergedToolsMeta;
    }

    private McpServerBasicInfo buildServerBasicInfo(McpSchema.Implementation serverInfo, McpServerDetailInfo existingServer) {
        McpServerBasicInfo serverBasicInfo = new McpServerBasicInfo();
        serverBasicInfo.setName(serverInfo.name());
        serverBasicInfo.setVersionDetail(buildVersionDetail(serverInfo, existingServer));
        serverBasicInfo.setDescription(resolveDescription(existingServer, serverInfo.name()));

        String protocol = resolveProtocol(existingServer);
        serverBasicInfo.setProtocol(protocol);
        serverBasicInfo.setFrontProtocol(hasText(existingServer == null ? null : existingServer.getFrontProtocol())
                ? existingServer.getFrontProtocol()
                : protocol);

        McpServerRemoteServiceConfig remoteServiceConfig = buildRemoteServiceConfig(protocol, existingServer);
        if (remoteServiceConfig != null) {
            serverBasicInfo.setRemoteServerConfig(remoteServiceConfig);
        }
        return serverBasicInfo;
    }

    private ServerVersionDetail buildVersionDetail(McpSchema.Implementation serverInfo, McpServerDetailInfo existingServer) {
        ServerVersionDetail versionDetail = existingServer != null && existingServer.getVersionDetail() != null
                ? existingServer.getVersionDetail()
                : new ServerVersionDetail();
        versionDetail.setVersion(serverInfo.version());
        return versionDetail;
    }

    private String resolveDescription(McpServerDetailInfo existingServer, String defaultName) {
        if (existingServer != null && hasText(existingServer.getDescription())) {
            return existingServer.getDescription();
        }
        if (hasText(mcpServerProperties.getInstructions())) {
            return mcpServerProperties.getInstructions();
        }
        return defaultName;
    }

    private McpServerRemoteServiceConfig buildRemoteServiceConfig(String protocol, McpServerDetailInfo existingServer) {
        if ("stdio".equals(protocol)) {
            return null;
        }

        McpServerRemoteServiceConfig remoteServiceConfig = existingServer != null && existingServer.getRemoteServerConfig() != null
                ? existingServer.getRemoteServerConfig()
                : new McpServerRemoteServiceConfig();

        if (!hasText(remoteServiceConfig.getExportPath())) {
            remoteServiceConfig.setExportPath(resolveExportPath(protocol));
        }
        return remoteServiceConfig;
    }

    private McpEndpointSpec buildEndpointSpec(McpSchema.Implementation serverInfo, McpServerDetailInfo existingServer) {
        McpEndpointSpec endpointSpec = new McpEndpointSpec();
        String protocol = resolveProtocol(existingServer);
        if ("stdio".equals(protocol)) {
            return endpointSpec;
        }

        endpointSpec.setType("REF");
        Map<String, String> data = new HashMap<>();

        McpServiceRef serviceRef = existingServer != null
                && existingServer.getRemoteServerConfig() != null
                ? existingServer.getRemoteServerConfig().getServiceRef()
                : null;

        data.put("serviceName", hasText(serviceRef == null ? null : serviceRef.getServiceName())
                ? serviceRef.getServiceName()
                : getRegisterServiceName(serverInfo));
        data.put("groupName", hasText(serviceRef == null ? null : serviceRef.getGroupName())
                ? serviceRef.getGroupName()
                : getServiceGroup());
        endpointSpec.setData(data);
        return endpointSpec;
    }

    private String resolveProtocol(McpServerDetailInfo existingServer) {
        if (existingServer != null && hasText(existingServer.getProtocol())) {
            return existingServer.getProtocol();
        }
        if (mcpServerProperties.isStdio()) {
            return "stdio";
        }
        if (mcpServerProperties.getProtocol() == McpServerProperties.ServerProtocol.SSE) {
            return "mcp-sse";
        }
        return "mcp-streamable";
    }

    private String resolveExportPath(String protocol) {
        String prefix = defaultString(nacosMcpRegisterProperties.getSseExportContextPath());
        if ("mcp-sse".equals(protocol)) {
            McpServerSseProperties sseProperties = mcpServerSsePropertiesProvider.getIfAvailable();
            String baseUrl = sseProperties == null ? "" : defaultString(sseProperties.getBaseUrl());
            String endpoint = sseProperties == null ? "/sse" : defaultString(sseProperties.getSseEndpoint(), "/sse");
            return prefix + baseUrl + endpoint;
        }

        McpServerStreamableHttpProperties streamableHttpProperties =
                mcpServerStreamableHttpPropertiesProvider.getIfAvailable();
        String endpoint = streamableHttpProperties == null
                ? "/mcp"
                : defaultString(streamableHttpProperties.getMcpEndpoint(), "/mcp");
        return prefix + endpoint;
    }

    private String getRegisterServiceName(McpSchema.Implementation serverInfo) {
        if (hasText(nacosMcpRegisterProperties.getServiceName())) {
            return nacosMcpRegisterProperties.getServiceName();
        }
        return serverInfo.name() + "::" + serverInfo.version();
    }

    private String getServiceGroup() {
        return hasText(nacosMcpRegisterProperties.getServiceGroup())
                ? nacosMcpRegisterProperties.getServiceGroup()
                : "DEFAULT_GROUP";
    }

    private static String defaultString(String value) {
        return value == null ? "" : value;
    }

    private static String defaultString(String value, String defaultValue) {
        return hasText(value) ? value : defaultValue;
    }

    private static void putIfNotBlank(Map<String, Object> target, String key, String value) {
        if (hasText(value)) {
            target.put(key, value);
        }
    }

    private static void putIfNotEmpty(Map<String, Object> target, String key, Map<String, ?> value) {
        if (value != null && !value.isEmpty()) {
            target.put(key, value);
        }
    }

    private static void putIfNotEmpty(Map<String, Object> target, String key, List<?> value) {
        if (value != null && !value.isEmpty()) {
            target.put(key, value);
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
