package com.umax.ai.support.common.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class ToolRegistrationJacksonTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldDeserializeHttpEndpointSpec() throws Exception {
        ToolRegistration registration = new ToolRegistration();
        registration.setName("biz.echo");
        registration.setDescription("echo");
        registration.setEndpointSpec(ToolRegistration.EndpointSpec.http("http://localhost:8081/biz/echo", "POST"));
        registration.setParams(List.of(new ToolRegistration.ParamSchema("message", "string", true, "message")));

        String json = objectMapper.writeValueAsString(registration);
        ToolRegistration restored = objectMapper.readValue(json, ToolRegistration.class);

        assertInstanceOf(ToolRegistration.HttpEndpointSpec.class, restored.getEndpointSpec());
        ToolRegistration.HttpEndpointSpec endpointSpec =
                (ToolRegistration.HttpEndpointSpec) restored.getEndpointSpec();
        assertEquals("http://localhost:8081/biz/echo", endpointSpec.getUrl());
        assertEquals("POST", endpointSpec.getMethod());
    }

    @Test
    void shouldDeserializeGrpcEndpointSpec() throws Exception {
        ToolRegistration registration = new ToolRegistration();
        registration.setName("biz.order_summary");
        registration.setDescription("order summary");
        registration.setEndpointSpec(ToolRegistration.EndpointSpec.grpc("localhost:9090"));

        String json = objectMapper.writeValueAsString(registration);
        ToolRegistration restored = objectMapper.readValue(json, ToolRegistration.class);

        assertInstanceOf(ToolRegistration.GrpcEndpointSpec.class, restored.getEndpointSpec());
        ToolRegistration.GrpcEndpointSpec endpointSpec =
                (ToolRegistration.GrpcEndpointSpec) restored.getEndpointSpec();
        assertEquals("localhost:9090", endpointSpec.getTarget());
    }
}
