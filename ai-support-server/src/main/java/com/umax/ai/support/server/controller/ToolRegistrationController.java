package com.umax.ai.support.server.controller;

import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.server.protocol.core.RemoteToolCallbackRegistry;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/tools")
public class ToolRegistrationController {

    private final RemoteToolCallbackRegistry registry;

    public ToolRegistrationController(RemoteToolCallbackRegistry registry) {
        this.registry = registry;
    }

    @PostMapping("/register")
    public Map<String, String> register(@RequestBody ToolRegistration registration) {
        registry.register(registration);
        return Map.of("status", "ok", "tool", registration.getName());
    }
}
