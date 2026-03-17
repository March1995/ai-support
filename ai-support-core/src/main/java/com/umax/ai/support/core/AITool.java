package com.umax.ai.support.core;

import com.umax.ai.support.core.model.AIRequest;
import com.umax.ai.support.core.model.AIResponse;
import com.umax.ai.support.core.model.ToolSchema;
import org.springframework.ai.chat.model.ToolContext;

public interface AITool {
    String getToolId(); // 工具唯一标识（如"order_analysis"）
    String getToolName(); // 工具名称

    /** 工具描述，AI 模型据此判断何时调用。默认返回 toolName。 */
    default String getDescription() {
        return getToolName();
    }
    Class<?> getClazz(); // 工具名称
    Object getInstance(); // 工具名称
    ToolSchema getInputSchema(); // 输入格式
    ToolSchema getOutputSchema(); // 输出格式
//    AIResponse execute(AIRequest request, ToolContext context); // 核心逻辑
    AIResponse execute(String param); // 核心逻辑

    AIResponse execute(AIRequest request, ToolContext context);

    AIResponse execute(String request, ToolContext context);
}