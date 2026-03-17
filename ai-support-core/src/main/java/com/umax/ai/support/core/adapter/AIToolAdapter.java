package com.umax.ai.support.core.adapter;

import com.umax.ai.support.core.AITool;
import com.umax.ai.support.core.utils.SchemaConverter;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.method.MethodToolCallback;
import org.springframework.stereotype.Component;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Method;

/**
 * 将平台AITool适配为Spring AI Alibaba Tool
 */
@Component
public class AIToolAdapter {

    /**
     * 将平台AITool转换为Spring AI Alibaba Tool
     *
     * @param aiTool 平台AITool实例
     * @return Spring AI Alibaba Tool实例
     */
    public ToolCallback adapt(AITool aiTool) {
//        // 创建一个简单的适配器，暂时不实现完整的接口
//        Map<String, Object> toolMap = new HashMap<>();
//        toolMap.put("name", aiTool.getToolId());
//        toolMap.put("description", aiTool.getToolName());
//        return toolMap;
        return getToolCall(aiTool);
    }

    /**
     * 动态工具注册方法
     *
     * @param toolService 工具服务实例（必须通过依赖注入获取）
     * @return 工具回调列表
     * <p>
     * 典型应用场景：
     * 1. 从数据库读取工具配置
     * 2. 运行时动态注册工具
     * 3. 支持工具的热更新
     */
    public ToolCallback getToolCall(AITool aiTool) {
        // 示例：通过反射获取工具方法
        Method method = ReflectionUtils.findMethod(
                aiTool.getClazz(),
                "execute",
                String.class,
                ToolContext.class);

        // 构建工具定义（JSON Schema格式）
        ToolDefinition toolDefinition = ToolDefinition.builder()
                .name(aiTool.getToolName())
                .description(aiTool.getDescription())
//                .inputSchema("""
//                        {
//                          "type" : "object",
//                          "properties" : {
//                            "city" : {
//                              "type" : "string",
//                              "description" : "城市名称"
//                            }
//                          },
//                          "required" : [ "city" ]
//                        }
//                        """)
                .inputSchema(SchemaConverter.convertToSchema(aiTool.getInputSchema()))
//                .inputSchema(JsonSchemaGenerator.generateForMethodInput(method))
                .build();

        // 构建工具回调
        ToolCallback toolCallback = MethodToolCallback.builder()
                .toolDefinition(toolDefinition)
                .toolMethod(method)
                .toolObject(aiTool.getInstance()) // 必须使用注入的实例
                .build();

        return toolCallback;
    }
}