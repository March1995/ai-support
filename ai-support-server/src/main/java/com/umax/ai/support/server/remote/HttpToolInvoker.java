package com.umax.ai.support.server.remote;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.common.model.ToolRegistration.HttpEndpointSpec;
import com.umax.ai.support.common.model.ToolRegistration.ProtocolType;
import com.umax.ai.support.server.protocol.core.ToolInvoker;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * HTTP 协议工具调用器实现。
 * 从 RemoteToolCallback 中提取的 HTTP 调用逻辑。
 */
@Component
public class HttpToolInvoker implements ToolInvoker {

    private static final Logger log = Logger.getLogger(HttpToolInvoker.class.getName());
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Override
    public String invoke(ToolRegistration registration, Map<String, Object> arguments) {
        try {
            HttpEndpointSpec endpointSpec = resolveHttpEndpoint(registration);
            String method = endpointSpec.getMethod() != null
                    ? endpointSpec.getMethod()
                    : "POST";

            HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(endpointSpec.getUrl()))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(30));

            if ("GET".equalsIgnoreCase(method)) {
                requestBuilder.GET();
            } else {
                requestBuilder.POST(HttpRequest.BodyPublishers.ofString(toJson(arguments)));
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

    @Override
    public ProtocolType getProtocolType() {
        return ProtocolType.HTTP;
    }

    @Override
    public boolean validate(ToolRegistration registration) {
        if (!ToolInvoker.super.validate(registration)) {
            return false;
        }

        HttpEndpointSpec endpointSpec = resolveHttpEndpoint(registration);
        return endpointSpec.getUrl() != null
                && !endpointSpec.getUrl().isBlank()
                && (endpointSpec.getMethod() == null || !endpointSpec.getMethod().isBlank());
    }

    private HttpEndpointSpec resolveHttpEndpoint(ToolRegistration registration) {
        if (registration.getEndpointSpec() instanceof HttpEndpointSpec) {
            return (HttpEndpointSpec) registration.getEndpointSpec();
        }
        return ToolRegistration.EndpointSpec.http(registration.getEndpoint(), registration.getHttpMethod());
    }

    private String toJson(Map<String, Object> arguments) {
        try {
            return OBJECT_MAPPER.writeValueAsString(arguments == null ? Map.of() : arguments);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to serialize HTTP tool arguments", e);
        }
    }
}
