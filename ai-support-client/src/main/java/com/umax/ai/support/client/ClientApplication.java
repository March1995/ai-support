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

        ToolCallback[] toolCallbacks = toolCallbackProvider.getToolCallbacks();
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
                    .defaultToolCallbacks(toolCallbackProvider.getToolCallbacks())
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
                        .toolCallbacks(toolCallbackProvider.getToolCallbacks())
                        .toolContext(Map.of("tenantId", "acme"))
                        .call().content());
            }
            scanner.close();
            context.close();
        };
    }
}