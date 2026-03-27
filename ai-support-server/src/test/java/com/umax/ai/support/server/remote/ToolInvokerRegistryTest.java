package com.umax.ai.support.server.remote;

import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.common.model.ToolRegistration.ProtocolType;
import com.umax.ai.support.server.protocol.core.ToolInvoker;
import com.umax.ai.support.server.protocol.core.ToolInvokerRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolInvokerRegistryTest {

    @Test
    void shouldRouteInvokersByProtocolType() {
        ToolInvoker httpInvoker = new StaticToolInvoker(ProtocolType.HTTP);
        ToolInvoker grpcInvoker = new StaticToolInvoker(ProtocolType.GRPC);

        ToolInvokerRegistry registry = new ToolInvokerRegistry();
        registry.registerInvokers(List.of(httpInvoker, grpcInvoker));

        assertSame(httpInvoker, registry.getInvoker(ProtocolType.HTTP));
        assertSame(grpcInvoker, registry.getInvoker(ProtocolType.GRPC));
    }

    @Test
    void shouldValidateRegistrationUsingStructuredProtocol() {
        ToolInvokerRegistry registry = new ToolInvokerRegistry();
        registry.registerInvokers(List.of(
                new HttpToolInvoker(),
                new GrpcToolInvoker(new ManagedChannelRegistry())
        ));

        ToolRegistration grpcRegistration = new ToolRegistration();
        grpcRegistration.setName("biz.order_summary");
        grpcRegistration.setProtocolType(ProtocolType.GRPC);
        grpcRegistration.setEndpointSpec(ToolRegistration.EndpointSpec.grpc("localhost:9090"));

        ToolRegistration invalidRegistration = new ToolRegistration();
        invalidRegistration.setProtocolType(ProtocolType.GRPC);

        ToolRegistration invalidGrpcRegistration = new ToolRegistration();
        invalidGrpcRegistration.setName("biz.order_summary");
        invalidGrpcRegistration.setProtocolType(ProtocolType.GRPC);
        invalidGrpcRegistration.setEndpointSpec(ToolRegistration.EndpointSpec.grpc("http://localhost:8081/biz/order-summary"));

        ToolRegistration invalidHttpRegistration = new ToolRegistration();
        invalidHttpRegistration.setName("bizorder_summary");
        invalidHttpRegistration.setProtocolType(ProtocolType.HTTP);
        invalidHttpRegistration.setEndpointSpec(ToolRegistration.EndpointSpec.http("", "POST"));

        assertTrue(registry.validate(grpcRegistration));
        assertFalse(registry.validate(invalidRegistration));
        assertFalse(registry.validate(invalidGrpcRegistration));
        assertFalse(registry.validate(invalidHttpRegistration));
    }

    @Test
    void shouldRejectUnknownProtocolStringAtCompatibilityEntry() {
        ToolInvokerRegistry registry = new ToolInvokerRegistry();
        registry.registerInvokers(List.of(new StaticToolInvoker(ProtocolType.HTTP), new StaticToolInvoker(ProtocolType.GRPC)));

        assertThrows(IllegalArgumentException.class, () -> registry.getInvoker("dubbo"));
    }

    private static final class StaticToolInvoker implements ToolInvoker {
        private final ProtocolType protocolType;

        private StaticToolInvoker(ProtocolType protocolType) {
            this.protocolType = protocolType;
        }

        @Override
        public String invoke(ToolRegistration registration, Map<String, Object> arguments) {
            return "";
        }

        @Override
        public ProtocolType getProtocolType() {
            return protocolType;
        }
    }
}
