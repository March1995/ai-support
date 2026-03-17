package com.umax.ai.support.core.config;

import com.umax.ai.support.core.AITool;
import com.umax.ai.support.core.adapter.AIToolAdapter;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.stream.Collectors;

@Configuration
public class AiToolProviderConfig {

    /**
     * 提供本地 ToolCallbackProvider，只负责 AITool → ToolCallback 适配。
     * server 模块若需要统一执行或聚合工具，会在上层再转换为其他执行模型。
     */
    @Bean("localToolCallbackProvider")
    public ToolCallbackProvider localToolCallbackProvider(
            java.util.List<AITool> localTools,
            AIToolAdapter toolAdapter) {

        var localCallbacks = localTools.stream()
                .map(toolAdapter::adapt)
                .collect(Collectors.toList());

        return () -> localCallbacks.toArray(org.springframework.ai.tool.ToolCallback[]::new);
    }
}
