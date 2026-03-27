package com.umax.ai.support.api.mockbiz;

import com.umax.ai.support.server.grpc.ToolRequest;
import com.umax.ai.support.server.grpc.ToolResponse;
import com.umax.ai.support.server.grpc.ToolServiceGrpc;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.io.IOException;
import java.util.Map;
import java.util.logging.Logger;

@Component
public class MockBizGrpcServer extends ToolServiceGrpc.ToolServiceImplBase {

    private static final Logger log = Logger.getLogger(MockBizGrpcServer.class.getName());

    @Value("${ai-support.grpc-port:9090}")
    private int grpcPort;

    private Server server;

    @PostConstruct
    public void start() throws IOException {
        server = ServerBuilder.forPort(grpcPort)
                .addService(this)
                .build()
                .start();
        log.info("[ai-support] MockBiz gRPC server started on port " + grpcPort);
    }

    @PreDestroy
    public void stop() {
        if (server != null) {
            server.shutdown();
            log.info("[ai-support] MockBiz gRPC server stopped");
        }
    }

    @Override
    public void execute(ToolRequest request, StreamObserver<ToolResponse> responseObserver) {
        ToolResponse response;
        try {
            response = handle(request);
        } catch (Exception e) {
            response = ToolResponse.newBuilder()
                    .setSuccess(false)
                    .setError("Failed to execute tool: " + e.getMessage())
                    .build();
        }

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    private ToolResponse handle(ToolRequest request) {
        if (!"biz.order_summary".equals(request.getToolName())) {
            return ToolResponse.newBuilder()
                    .setSuccess(false)
                    .setError("Unsupported tool: " + request.getToolName())
                    .build();
        }

        String result = summarizeOrder(request.getArgumentsMap());
        return ToolResponse.newBuilder()
                .setSuccess(true)
                .setResult(result)
                .build();
    }

    private String summarizeOrder(Map<String, String> arguments) {
        String orderNo = arguments.getOrDefault("orderNo", "");
        if ("SO-1001".equals(orderNo)) {
            return "SO-1001|PAID|99.00";
        }
        return orderNo + "|UNKNOWN|0.00";
    }
}
