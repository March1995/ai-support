package com.umax.ai.support.api.register;

import com.umax.ai.support.api.annotation.AiParam;
import com.umax.ai.support.api.annotation.AiTool;
import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.common.model.ToolRegistration.GrpcEndpointSpec;
import com.umax.ai.support.common.model.ToolRegistration.HttpEndpointSpec;
import com.umax.ai.support.common.model.ToolRegistration.ProtocolType;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiToolScannerTest {

    @Test
    void shouldRegisterGrpcToolWithHostPortEndpoint() {
        AiToolScanner scanner = new AiToolScanner();
        ReflectionTestUtils.setField(scanner, "serverPort", "8081");
        ReflectionTestUtils.setField(scanner, "grpcPort", "9090");
        ReflectionTestUtils.setField(scanner, "baseUrl", "");

        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(TestToolController.class)) {
            List<ToolRegistration> registrations = scanner.scan(context);

            assertEquals(2, registrations.size());
            ToolRegistration httpTool = findByName(registrations, "bizorder_summary");
            ToolRegistration grpcTool = findByName(registrations, "biz.order_summary");

            assertEquals(ProtocolType.HTTP, httpTool.getProtocolType());
            assertEquals(HttpEndpointSpec.class, httpTool.getEndpointSpec().getClass());
            assertEquals("http://localhost:8081/biz/order-summary", httpTool.getEndpoint());
            assertEquals("POST", httpTool.getHttpMethod());

            assertEquals(ProtocolType.GRPC, grpcTool.getProtocolType());
            assertEquals(GrpcEndpointSpec.class, grpcTool.getEndpointSpec().getClass());
            assertEquals("localhost:9090", grpcTool.getEndpoint());
        }
    }

    private ToolRegistration findByName(List<ToolRegistration> registrations, String name) {
        return registrations.stream()
                .filter(registration -> name.equals(registration.getName()))
                .findFirst()
                .orElseThrow();
    }

    @Component
    @RequestMapping("/biz")
    static class TestToolController {

        @AiTool(name = "bizorder_summary", description = "HTTP tool")
        @PostMapping("/order-summary")
        public String httpTool(@RequestBody OrderRequest request) {
            return request.orderId;
        }

        @AiTool(name = "biz.order_summary", description = "gRPC tool", protocol = "GRPC")
        @PostMapping("/order-summary")
        public String grpcTool(@RequestBody OrderRequest request) {
            return request.orderId;
        }
    }

    static class OrderRequest {
        @AiParam(name = "orderId", description = "order id", required = true)
        private String orderId;
    }
}
