package com.umax.ai.support.core.utils;

import com.umax.ai.support.core.model.ToolSchema;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

import java.util.ArrayList;
import java.util.List;

public class SchemaConverter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 将 ToolSchema 对象转换为标准 JSON Schema (G11N 格式)
     */
    public static String convertToSchema(ToolSchema toolSchema) {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");

        ObjectNode properties = MAPPER.createObjectNode();
        schema.set("properties", properties);

        List<String> requiredList = new ArrayList<>();

        for (ToolSchema.ToolField field : toolSchema.getFields()) {
            String name = field.getName();
            String type = field.getType();
            boolean required = field.isRequired();

            // 构建属性定义（仅包含 type）
            ObjectNode propDef = MAPPER.createObjectNode();
            propDef.put("type", type);

            // 可选：加入 description（JSON Schema 允许）
            if (field.getDescription() != null && !field.getDescription().isEmpty()) {
                propDef.put("description", field.getDescription());
            }

            properties.set(name, propDef);

            if (required) {
                requiredList.add(name);
            }
        }

        // 设置 required 数组（即使为空也设置）
        ArrayNode requiredArray = MAPPER.valueToTree(requiredList);
        schema.set("required", requiredArray);

        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(schema);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    // ===== 示例用法 =====
    public static void main(String[] args) throws Exception {
        ToolSchema schema = new ToolSchema();
        schema.addField("city", "string", true, "城市名称");
        schema.addField("unit", "string", true, "单位");

        String jsonSchema = convertToSchema(schema);
        System.out.println(jsonSchema);
    }
}