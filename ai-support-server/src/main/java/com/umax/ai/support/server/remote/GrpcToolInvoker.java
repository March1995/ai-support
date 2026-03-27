package com.umax.ai.support.server.remote;

import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.common.model.ToolRegistration.GrpcEndpointSpec;
import com.umax.ai.support.common.model.ToolRegistration.ProtocolType;
import com.umax.ai.support.server.protocol.core.ToolInvoker;
import com.umax.ai.support.server.grpc.ToolRequest;
import com.umax.ai.support.server.grpc.ToolResponse;
import com.umax.ai.support.server.grpc.ToolServiceGrpc;
import io.grpc.ManagedChannel;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * gRPC 协议工具调用器实现。
 * 通过 gRPC 调用业务系统的工具服务。
 */
@Component
public class GrpcToolInvoker implements ToolInvoker {

    private static final Logger log = Logger.getLogger(GrpcToolInvoker.class.getName());

    private final ManagedChannelRegistry channelRegistry;

    public GrpcToolInvoker(ManagedChannelRegistry channelRegistry) {
        this.channelRegistry = channelRegistry;
    }

    @Override
    public String invoke(ToolRegistration registration, Map<String, Object> arguments) {
        try {
            GrpcEndpointSpec endpointSpec = resolveGrpcEndpoint(registration);
            String host = extractHost(endpointSpec.getTarget());
            int port = extractPort(endpointSpec.getTarget());

            ManagedChannel channel = channelRegistry.getOrCreate(host, port);
            ToolServiceGrpc.ToolServiceBlockingStub stub = ToolServiceGrpc.newBlockingStub(channel);

            ToolRequest request = ToolRequest.newBuilder()
                    .setToolName(registration.getName())
                    .putAllArguments(convertArguments(arguments))
                    .build();

            ToolResponse response = stub.execute(request);

            if (response.getSuccess()) {
                return response.getResult();
            } else {
                String error = response.getError();
                log.warning("gRPC tool [" + registration.getName() + "] returned error: " + error);
                return "{\"error\":\"" + error + "\"}";
            }
        } catch (Exception e) {
            log.log(Level.SEVERE, "Failed to call gRPC tool: " + registration.getName(), e);
            return "{\"error\":\"Failed to call gRPC tool: " + e.getMessage() + "\"}";
        }
    }

    @Override
    public ProtocolType getProtocolType() {
        return ProtocolType.GRPC;
    }

    @Override
    public boolean validate(ToolRegistration registration) {
        if (!ToolInvoker.super.validate(registration)) {
            return false;
        }

        GrpcEndpointSpec endpointSpec = resolveGrpcEndpoint(registration);
        String target = endpointSpec.getTarget();
        if (target == null || target.isBlank()) {
            return false;
        }

        return isValidTarget(target);
    }

    /**
     * 从 endpoint 中提取主机地址
     * 支持格式：localhost:9090, 192.168.1.1:9090
     */
    private String extractHost(String endpoint) {
        Pattern pattern = Pattern.compile("^([^:]+):\\d+$");
        Matcher matcher = pattern.matcher(endpoint);
        if (matcher.matches()) {
            return matcher.group(1);
        }
        throw new IllegalArgumentException("Invalid gRPC endpoint format: " + endpoint);
    }

    /**
     * 从 endpoint 中提取端口号
     */
    private int extractPort(String endpoint) {
        Pattern pattern = Pattern.compile("^[^:]+:(\\d+)$");
        Matcher matcher = pattern.matcher(endpoint);
        if (matcher.matches()) {
            return Integer.parseInt(matcher.group(1));
        }
        throw new IllegalArgumentException("Invalid gRPC endpoint format: " + endpoint);
    }

    /**
     * 转换参数格式为 String
     */
    private Map<String, String> convertArguments(Map<String, Object> arguments) {
        if (arguments == null) {
            return Map.of();
        }
        return arguments.entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue() != null ? e.getValue().toString() : ""
                ));
    }

    private GrpcEndpointSpec resolveGrpcEndpoint(ToolRegistration registration) {
        if (registration.getEndpointSpec() instanceof GrpcEndpointSpec) {
            return (GrpcEndpointSpec) registration.getEndpointSpec();
        }
        return ToolRegistration.EndpointSpec.grpc(registration.getEndpoint());
    }

    private boolean isValidTarget(String endpoint) {
        Pattern pattern = Pattern.compile("^[^:]+:\\d+$");
        return pattern.matcher(endpoint).matches();
    }
}
