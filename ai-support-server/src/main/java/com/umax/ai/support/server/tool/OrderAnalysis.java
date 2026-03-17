package com.umax.ai.support.server.tool;

import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springaicommunity.mcp.context.McpSyncRequestContext;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

@Component
public class OrderAnalysis {

    @McpTool(name = "add", description = "Add two numbers together")
    public int add(
            @McpToolParam(description = "First number", required = true) int a,
            @McpToolParam(description = "Second number", required = true) int b) {
        return a + b;
    }

    @McpTool(name = "calculate-area",
            description = "Calculate the area of a rectangle",
            annotations = @McpTool.McpAnnotations(
                    title = "Rectangle Area Calculator",
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true
            ))
    public String calculateRectangleArea(
            @McpToolParam(description = "Width", required = true) double width,
            @McpToolParam(description = "Height", required = true) double height) {

        return width * height + "square units";
    }

    @McpTool(name = "process-data", description = "Process data with request context")
    public String processData(
            McpSyncRequestContext context,
            @McpToolParam(description = "Data to process", required = true) String data) {

        // Send logging notification
        context.info("Processing data: " + data);

        // Send progress notification (using convenient method)
        context.progress(p -> p.progress(0.5).total(1.0).message("Processing..."));

        // Ping the client
        context.ping();

        return "Processed: " + data.toUpperCase();
    }
}
