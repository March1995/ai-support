package com.umax.ai.support.server.remote;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * gRPC 连接池管理器。
 * 避免频繁创建/销毁连接，复用已有连接。
 */
@Component
public class ManagedChannelRegistry {

    private static final Logger log = Logger.getLogger(ManagedChannelRegistry.class.getName());

    private final Map<String, ManagedChannel> channels = new ConcurrentHashMap<>();

    /**
     * 获取或创建指定地址的 gRPC 连接
     *
     * @param host 主机地址
     * @param port 端口号
     * @return ManagedChannel 实例
     */
    public ManagedChannel getOrCreate(String host, int port) {
        String key = host + ":" + port;
        return channels.computeIfAbsent(key, k -> {
            log.info("[ai-support] Creating new gRPC channel to " + k);
            return ManagedChannelBuilder.forAddress(host, port)
                    .usePlaintext()
                    .build();
        });
    }

    /**
     * 关闭指定连接
     *
     * @param host 主机地址
     * @param port 端口号
     */
    public void close(String host, int port) {
        String key = host + ":" + port;
        ManagedChannel channel = channels.remove(key);
        if (channel != null) {
            log.info("[ai-support] Closing gRPC channel to " + key);
            channel.shutdown();
        }
    }

    /**
     * 关闭所有连接（应用关闭时调用）
     */
    @PreDestroy
    public void shutdown() {
        log.info("[ai-support] Shutting down all gRPC channels");
        channels.values().forEach(channel -> {
            try {
                channel.shutdown();
            } catch (Exception e) {
                log.warning("Error shutting down channel: " + e.getMessage());
            }
        });
        channels.clear();
    }
}
