package com.umax.ai.support.server.remote;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.server.grpc.ToolRequest;
import com.umax.ai.support.server.grpc.ToolResponse;
import com.umax.ai.support.server.grpc.ToolServiceGrpc;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HttpToolInvokerTest {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Test
    void shouldSendJsonBodyForPostRequests() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/biz/order-summary", exchange -> handle(exchange, requestBody, contentType));
        server.start();

        try {
            int port = server.getAddress().getPort();
            ToolRegistration registration = new ToolRegistration(
                    "bizorder_summary",
                    "summary",
                    "http://localhost:" + port + "/biz/order-summary",
                    "POST",
                    List.of()
            );
            registration.setEndpointSpec(ToolRegistration.EndpointSpec.http(
                    "http://localhost:" + port + "/biz/order-summary",
                    "POST"
            ));

            HttpToolInvoker invoker = new HttpToolInvoker();
            String response = invoker.invoke(registration, Map.of("orderId", "123", "userId", "u1"));

            assertEquals("{\"ok\":true}", response);
            assertEquals("application/json", contentType.get());
            assertEquals(
                    OBJECT_MAPPER.readTree("{\"orderId\":\"123\",\"userId\":\"u1\"}"),
                    OBJECT_MAPPER.readTree(requestBody.get())
            );
        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldInvokeGrpcUsingStructuredEndpointSpec() throws Exception {
        int port = randomPort();
        Server server = ServerBuilder.forPort(port)
                .addService(new ToolServiceGrpc.ToolServiceImplBase() {
                    @Override
                    public void execute(ToolRequest request, StreamObserver<ToolResponse> responseObserver) {
                        responseObserver.onNext(ToolResponse.newBuilder()
                                .setSuccess(true)
                                .setResult(request.getToolName() + "|" + request.getArgumentsOrDefault("orderNo", ""))
                                .build());
                        responseObserver.onCompleted();
                    }
                })
                .build()
                .start();

        try {
            ToolRegistration registration = new ToolRegistration();
            registration.setName("biz.order_summary");
            registration.setProtocolType(ToolRegistration.ProtocolType.GRPC);
            registration.setEndpointSpec(ToolRegistration.EndpointSpec.grpc("localhost:" + port));

            GrpcToolInvoker invoker = new GrpcToolInvoker(new ManagedChannelRegistry());
            String response = invoker.invoke(registration, Map.of("orderNo", "SO-1001"));

            assertEquals("biz.order_summary|SO-1001", response);
        } finally {
            server.shutdownNow();
        }
    }

    private static void handle(HttpExchange exchange,
                               AtomicReference<String> requestBody,
                               AtomicReference<String> contentType) throws IOException {
        contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
        requestBody.set(readBody(exchange.getRequestBody()));
        byte[] responseBytes = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, responseBytes.length);
        exchange.getResponseBody().write(responseBytes);
        exchange.close();
    }

    private static String readBody(InputStream inputStream) throws IOException {
        return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
    }

    private static int randomPort() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            return serverSocket.getLocalPort();
        }
    }
}
