package com.umax.ai.support.client;


import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;

@SpringBootApplication
public class ClientApplication {
    public static void main(String[] args) {
        SpringApplication.run(ClientApplication.class, args);
    }


    @Bean
    public CommandLineRunner predefinedQuestionsDemo(ChatClient.Builder chatClientBuilder,
                                                     @Autowired SyncMcpToolCallbackProvider toolCallbackProvider,
                                                     ConfigurableApplicationContext context) {

        ToolCallback[] toolCallbacks = deduplicateToolCallbacks(toolCallbackProvider.getToolCallbacks());
        System.out.println(">>> Available tools: " + toolCallbacks.length);
        if (toolCallbacks.length == 0) {
            System.out.println(">>> No tools found! Check MCP server connection.");
        } else {
            for (int i = 0; i < toolCallbacks.length; i++) {
                System.out.println("[" + i + "] " + toolCallbacks[i].getToolDefinition().name());
            }
        }

        return args -> {
            var chatClient = chatClientBuilder
                    .defaultToolCallbacks(toolCallbacks)
                    .defaultToolContext(Map.of("tenantId", "acme"))
                    .build();

            Scanner scanner = new Scanner(System.in);
            while (true) {
                System.out.print("\n>>> QUESTION: ");
                String userInput = scanner.nextLine();
                if (userInput.equalsIgnoreCase("exit")) {
                    break;
                }
                if (userInput.isEmpty()) {
                    userInput = "北京时间现在几点钟";
                }
                System.out.println("\n>>> ASSISTANT: " + chatClient.prompt(userInput)
//                        .toolCallbacks(filterPromptToolCallbacks(toolCallbacks, toolCallbackProvider.getToolCallbacks()))
                        .toolContext(Map.of("tenantId", "acme"))
                        .call().content());
            }
            scanner.close();
            context.close();
        };
    }

    static ToolCallback[] deduplicateToolCallbacks(ToolCallback[] callbacks) {
        if (callbacks == null || callbacks.length == 0) {
            return new ToolCallback[0];
        }

        LinkedHashMap<String, ToolCallback> uniqueCallbacks = new LinkedHashMap<>();
        for (ToolCallback callback : callbacks) {
            if (callback == null || callback.getToolDefinition() == null || callback.getToolDefinition().name() == null) {
                continue;
            }
            uniqueCallbacks.putIfAbsent(callback.getToolDefinition().name(), callback);
        }
        return uniqueCallbacks.values().toArray(ToolCallback[]::new);
    }

    static ToolCallback[] filterPromptToolCallbacks(ToolCallback[] defaultCallbacks, ToolCallback[] promptCallbacks) {
        if (promptCallbacks == null || promptCallbacks.length == 0) {
            return new ToolCallback[0];
        }

        Map<String, ToolCallback> defaultByName = Arrays.stream(deduplicateToolCallbacks(defaultCallbacks))
                .collect(java.util.stream.Collectors.toMap(
                        callback -> callback.getToolDefinition().name(),
                        callback -> callback,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));

        LinkedHashMap<String, ToolCallback> promptOnlyCallbacks = new LinkedHashMap<>();
        for (ToolCallback callback : deduplicateToolCallbacks(promptCallbacks)) {
            String toolName = callback.getToolDefinition().name();
            if (!defaultByName.containsKey(toolName)) {
                promptOnlyCallbacks.put(toolName, callback);
            }
        }
        return promptOnlyCallbacks.values().toArray(ToolCallback[]::new);
    }
}
