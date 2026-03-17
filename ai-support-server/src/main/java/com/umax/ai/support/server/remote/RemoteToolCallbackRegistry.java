package com.umax.ai.support.server.remote;

import com.umax.ai.support.common.model.ToolRegistration;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;

/**
 * 远程工具注册表，管理所有通过 API 注册的远程工具。
 */
@Component
public class RemoteToolCallbackRegistry {

    private static final Logger log = Logger.getLogger(RemoteToolCallbackRegistry.class.getName());

    private final CopyOnWriteArrayList<RemoteToolCallback> callbacks = new CopyOnWriteArrayList<>();
    private final ObjectProvider<McpSyncServer> mcpSyncServerProvider;
    private final List<RemoteToolRefreshHook> refreshHooks;

    public RemoteToolCallbackRegistry(ObjectProvider<McpSyncServer> mcpSyncServerProvider,
                                      List<RemoteToolRefreshHook> refreshHooks) {
        this.mcpSyncServerProvider = mcpSyncServerProvider;
        this.refreshHooks = refreshHooks;
    }

    /**
     * 注册远程工具。同名工具会被覆盖。
     */
    public void register(ToolRegistration registration) {
        callbacks.removeIf(cb -> cb.getName().equals(registration.getName()));
        RemoteToolCallback callback = new RemoteToolCallback(registration);
        callbacks.add(callback);
        mcpSyncServerProvider.ifAvailable(server -> refreshServerTool(server, callback));
        log.info("[ai-support] Remote tool registered: " + registration.getName() + " → " + registration.getEndpoint());
    }

    public List<McpServerFeatures.SyncToolSpecification> getToolSpecifications() {
        return callbacks.stream()
                .map(RemoteToolCallback::toSyncToolSpecification)
                .toList();
    }

    private void refreshServerTool(McpSyncServer server, RemoteToolCallback callback) {
        server.removeTool(callback.getName());
        server.addTool(callback.toSyncToolSpecification());
        server.notifyToolsListChanged();
        refreshHooks.forEach(hook -> hook.afterToolRefreshed(server, callback));
        log.info("[ai-support] MCP server tool registry refreshed: " + callback.getName());
    }
}
