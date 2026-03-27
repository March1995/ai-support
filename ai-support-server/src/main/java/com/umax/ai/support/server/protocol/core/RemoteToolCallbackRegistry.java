package com.umax.ai.support.server.protocol.core;

import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.common.model.ToolRegistration.ProtocolType;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;

@Component
public class RemoteToolCallbackRegistry {

    private static final Logger log = Logger.getLogger(RemoteToolCallbackRegistry.class.getName());

    private final CopyOnWriteArrayList<RemoteToolCallback> callbacks = new CopyOnWriteArrayList<>();
    private final ObjectProvider<McpSyncServer> mcpSyncServerProvider;
    private final List<RemoteToolRefreshHook> refreshHooks;
    private final ToolInvokerRegistry invokerRegistry;

    public RemoteToolCallbackRegistry(ObjectProvider<McpSyncServer> mcpSyncServerProvider,
                                      List<RemoteToolRefreshHook> refreshHooks,
                                      ToolInvokerRegistry invokerRegistry) {
        this.mcpSyncServerProvider = mcpSyncServerProvider;
        this.refreshHooks = refreshHooks;
        this.invokerRegistry = invokerRegistry;
    }

    public void register(ToolRegistration registration) {
        ProtocolType protocol = registration.getProtocolType() != null ? registration.getProtocolType() : ProtocolType.HTTP;
        ToolInvoker invoker = invokerRegistry.getInvoker(protocol);

        callbacks.removeIf(cb -> cb.getName().equals(registration.getName()));
        RemoteToolCallback callback = new RemoteToolCallback(registration, invoker);
        callbacks.add(callback);
        mcpSyncServerProvider.ifAvailable(server -> refreshServerTool(server, callback));
        log.info("[ai-support] Remote tool registered: " + registration.getName() + " → " + registration.getEndpoint() + " [" + protocol + "]");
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
