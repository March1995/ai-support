//package com.umax.ai.support.server.controller;
//
//import com.umax.ai.support.server.model.ExecuteToolRequest;
//import com.umax.ai.support.server.service.ServerToolExecutionService;
//import org.springframework.web.bind.annotation.*;
//
//@RestController
//@RequestMapping("/api/ai")
//public class AIController {
//
//    private final ServerToolExecutionService serverToolExecutionService;
//
//    public AIController(ServerToolExecutionService serverToolExecutionService) {
//        this.serverToolExecutionService = serverToolExecutionService;
//    }
//
//    @PostMapping("/executeTool")
//    public String executeTool(
//            @RequestBody ExecuteToolRequest request) {
//
//        if (request == null || request.getToolId() == null || request.getToolId().isBlank()) {
//            throw new IllegalArgumentException("toolId must not be blank");
//        }
//
//        return serverToolExecutionService.executeTool(request.getToolId(), request.getArguments());
//    }
//}
