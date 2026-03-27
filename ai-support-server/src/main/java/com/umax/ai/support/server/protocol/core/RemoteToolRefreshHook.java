package com.umax.ai.support.server.protocol.core;

import io.modelcontextprotocol.server.McpSyncServer;

/**
 * server 标准扩展点。扩展模块可在远程工具刷新到 MCP Server 后执行附加动作。
 */
public interface RemoteToolRefreshHook {

    void afterToolRefreshed(McpSyncServer server, RemoteToolCallback callback);
}
