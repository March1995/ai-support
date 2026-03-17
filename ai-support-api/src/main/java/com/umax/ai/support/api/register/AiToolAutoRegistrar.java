package com.umax.ai.support.api.register;

import com.umax.ai.support.common.model.ToolRegistration;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 应用启动后自动扫描 @AiTool 注解并注册到 AI Support Server。
 */
@Component
public class AiToolAutoRegistrar {

    private static final Logger log = Logger.getLogger(AiToolAutoRegistrar.class.getName());

    private final AiToolScanner scanner;
    private final ApplicationContext applicationContext;
    private final ObjectMapper objectMapper;

    @Value("${ai-support.server-url}")
    private String serverUrl;

    public AiToolAutoRegistrar(AiToolScanner scanner, ApplicationContext applicationContext, ObjectMapper objectMapper) {
        this.scanner = scanner;
        this.applicationContext = applicationContext;
        this.objectMapper = objectMapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        List<ToolRegistration> registrations = scanner.scan(applicationContext);
        if (registrations.isEmpty()) {
            log.info("[ai-support] No @AiTool methods found, skipping registration.");
            return;
        }

        log.info("[ai-support] Found " + registrations.size() + " tool(s), registering to " + serverUrl);

        String registerEndpoint = serverUrl.endsWith("/")
                ? serverUrl + "api/tools/register"
                : serverUrl + "/api/tools/register";

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        for (ToolRegistration reg : registrations) {
            try {
                String body = objectMapper.writeValueAsString(reg);
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(registerEndpoint))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .timeout(Duration.ofSeconds(10))
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    log.info("[ai-support] Registered tool: " + reg.getName() + " → " + reg.getEndpoint());
                } else {
                    log.warning("[ai-support] Failed to register tool: " + reg.getName()
                            + ", status=" + response.statusCode() + ", body=" + response.body());
                }
            } catch (Exception e) {
                log.log(Level.WARNING, "[ai-support] Failed to register tool: " + reg.getName() + ", server may be unavailable.", e);
            }
        }
    }
}
