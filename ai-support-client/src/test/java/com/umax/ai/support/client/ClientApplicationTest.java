package com.umax.ai.support.client;

import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientApplicationTest {

    @Test
    void shouldDeduplicateDefaultToolCallbacksByName() {
        ToolCallback add1 = tool("add");
        ToolCallback add2 = tool("add");
        ToolCallback weather = tool("weather_query");

        ToolCallback[] deduplicated = ClientApplication.deduplicateToolCallbacks(new ToolCallback[]{add1, add2, weather});

        assertEquals(2, deduplicated.length);
        assertArrayEquals(new String[]{"add", "weather_query"}, toolNames(deduplicated));
    }

    @Test
    void shouldExcludePromptCallbacksThatAlreadyExistInDefaults() {
        ToolCallback add = tool("add");
        ToolCallback weather = tool("weather_query");

        ToolCallback[] promptCallbacks = ClientApplication.filterPromptToolCallbacks(
                new ToolCallback[]{add, weather},
                new ToolCallback[]{tool("add"), tool("weather_query"), tool("process_data")}
        );

        assertArrayEquals(new String[]{"process_data"}, toolNames(promptCallbacks));
    }

    private static String[] toolNames(ToolCallback[] callbacks) {
        return java.util.Arrays.stream(callbacks)
                .map(callback -> callback.getToolDefinition().name())
                .toArray(String[]::new);
    }

    private static ToolCallback tool(String name) {
        ToolDefinition definition = ToolDefinition.builder()
                .name(name)
                .description(name)
                .inputSchema("{}")
                .build();

        return new ToolCallback() {
            @Override
            public ToolDefinition getToolDefinition() {
                return definition;
            }

            @Override
            public String call(String toolInput) {
                return "";
            }
        };
    }
}
