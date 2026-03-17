package com.umax.ai.support.server.tool;

import com.umax.ai.support.core.AITool;
import com.umax.ai.support.core.model.AIRequest;
import com.umax.ai.support.core.model.AIResponse;
import com.umax.ai.support.core.model.ToolSchema;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Service;

@Service("weather_query")
public class WeatherQueryTool implements AITool {

    @Override
    public String getToolId() {
        return "weather_query";
    }

    @Override
    public String getToolName() {
        return "weather_query";
    }

    public Class<?> getClazz() {
        return WeatherQueryTool.class;
    }

    @Override
    public Object getInstance() {
        return this;
    }

    @Override
    public ToolSchema getInputSchema() {
        ToolSchema schema = new ToolSchema();
        schema.addField("city", "string", true, "城市名称");
        return schema;
    }


    @Override
    public ToolSchema getOutputSchema() {
        ToolSchema schema = new ToolSchema();
        schema.addField("temperature", "number", true, "温度(摄氏度)");
        schema.addField("condition", "string", true, "天气状况");
        return schema;
    }

    @Override
    public AIResponse execute(String city) {
        // 模拟天气查询结果
        AIResponse response = new AIResponse();
        response.add("temperature", getTemperatureForCity(city));
        response.add("condition", getConditionForCity(city));

        return response;
    }

    @Override
    public AIResponse execute(AIRequest request, ToolContext context) {
                // 1. 获取参数
        String cityName = request.get("city").toString();
        // 模拟天气查询结果
        AIResponse response = new AIResponse();
        response.add("temperature", getTemperatureForCity(cityName));
        response.add("condition", getConditionForCity(cityName));

        return response;
    }

    @Override
    @Tool(description = "get city weather")
    public AIResponse execute(String city, ToolContext context) {

        // 1. 获取参数
//        String cityName = request.get("city").toString();
        context.getContext().get("tenantId");
        // 模拟天气查询结果
        AIResponse response = new AIResponse();
        response.add("temperature", getTemperatureForCity(city));
        response.add("condition", getConditionForCity(city));

        return response;
    }

    private double getTemperatureForCity(String city) {
        // 简单模拟，实际应该调用天气API
        if ("北京".equals(city)) {
            return 22.5;
        } else if ("上海".equals(city)) {
            return 25.0;
        } else if ("广州".equals(city)) {
            return 28.0;
        } else {
            return 20.0; // 默认温度
        }
    }

    private String getConditionForCity(String city) {
        // 简单模拟，实际应该调用天气API
        if ("北京".equals(city)) {
            return "晴";
        } else if ("上海".equals(city)) {
            return "多云";
        } else if ("广州".equals(city)) {
            return "雨";
        } else {
            return "阴"; // 默认天气
        }
    }
}