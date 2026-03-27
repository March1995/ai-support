package com.umax.ai.support.common.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.util.List;
import java.util.Map;

/**
 * Tool registration DTO shared by client and server.
 */
public class ToolRegistration {

    private String name;
    private String description;
    private ProtocolType protocol = ProtocolType.HTTP;
    private EndpointSpec endpointSpec;
    private Map<String, Object> config;
    private List<ParamSchema> params;

    public ToolRegistration() {
    }

    public ToolRegistration(String name, String description, String endpoint, String httpMethod, List<ParamSchema> params) {
        this.name = name;
        this.description = description;
        this.params = params;
        this.endpointSpec = EndpointSpec.http(endpoint, httpMethod);
    }

    public String getProtocol() {
        return protocol != null ? protocol.name() : null;
    }

    public void setProtocol(String protocol) {
        this.protocol = ProtocolType.from(protocol);
    }

    public ProtocolType getProtocolType() {
        return protocol;
    }

    public void setProtocolType(ProtocolType protocol) {
        this.protocol = protocol != null ? protocol : ProtocolType.HTTP;
    }

    public Map<String, Object> getConfig() {
        return config;
    }

    public void setConfig(Map<String, Object> config) {
        this.config = config;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getEndpoint() {
        return endpointSpec != null ? endpointSpec.asText() : null;
    }

    @JsonIgnore
    public void setEndpoint(String endpoint) {
        if (endpoint == null) {
            this.endpointSpec = null;
            return;
        }
        if (protocol == ProtocolType.GRPC) {
            this.endpointSpec = EndpointSpec.grpc(endpoint);
            return;
        }
        String method = null;
        if (endpointSpec instanceof HttpEndpointSpec) {
            HttpEndpointSpec httpEndpointSpec = (HttpEndpointSpec) endpointSpec;
            method = httpEndpointSpec.getMethod();
        }
        this.endpointSpec = EndpointSpec.http(endpoint, method);
    }

    public String getHttpMethod() {
        if (endpointSpec instanceof HttpEndpointSpec) {
            HttpEndpointSpec httpEndpointSpec = (HttpEndpointSpec) endpointSpec;
            return httpEndpointSpec.getMethod();
        }
        return null;
    }

    @JsonIgnore
    public void setHttpMethod(String httpMethod) {
        if (endpointSpec instanceof HttpEndpointSpec) {
            HttpEndpointSpec httpEndpointSpec = (HttpEndpointSpec) endpointSpec;
            httpEndpointSpec.setMethod(httpMethod);
            return;
        }
        String address = endpointSpec != null ? endpointSpec.asText() : null;
        this.endpointSpec = EndpointSpec.http(address, httpMethod);
    }

    public EndpointSpec getEndpointSpec() {
        return endpointSpec;
    }

    public void setEndpointSpec(EndpointSpec endpointSpec) {
        this.endpointSpec = endpointSpec;
        if (endpointSpec != null && endpointSpec.getProtocol() != null) {
            this.protocol = endpointSpec.getProtocol();
        }
    }

    public List<ParamSchema> getParams() {
        return params;
    }

    public void setParams(List<ParamSchema> params) {
        this.params = params;
    }

    public static class ParamSchema {
        private String name;
        private String type;
        private boolean required;
        private String description;

        public ParamSchema() {
        }

        public ParamSchema(String name, String type, boolean required, String description) {
            this.name = name;
            this.type = type;
            this.required = required;
            this.description = description;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public boolean isRequired() {
            return required;
        }

        public void setRequired(boolean required) {
            this.required = required;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }
    }

    public enum ProtocolType {
        HTTP,
        GRPC;

        public static ProtocolType from(String value) {
            if (value == null || value.isBlank()) {
                return HTTP;
            }
            return ProtocolType.valueOf(value.trim().toUpperCase());
        }
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "protocol")
    @JsonSubTypes({
            @JsonSubTypes.Type(value = HttpEndpointSpec.class, name = "HTTP"),
            @JsonSubTypes.Type(value = GrpcEndpointSpec.class, name = "GRPC")
    })
    public abstract static class EndpointSpec {
        private final ProtocolType protocol;

        protected EndpointSpec(ProtocolType protocol) {
            this.protocol = protocol;
        }

        public ProtocolType getProtocol() {
            return protocol;
        }

        public abstract String asText();

        public static HttpEndpointSpec http(String url, String method) {
            return new HttpEndpointSpec(url, method);
        }

        public static GrpcEndpointSpec grpc(String target) {
            return new GrpcEndpointSpec(target);
        }
    }

    public static final class HttpEndpointSpec extends EndpointSpec {
        private String url;
        private String method;

        public HttpEndpointSpec() {
            this(null, null);
        }

        public HttpEndpointSpec(String url, String method) {
            super(ProtocolType.HTTP);
            this.url = url;
            this.method = method;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getMethod() {
            return method;
        }

        public void setMethod(String method) {
            this.method = method;
        }

        @Override
        public String asText() {
            return url;
        }
    }

    public static final class GrpcEndpointSpec extends EndpointSpec {
        private String target;

        public GrpcEndpointSpec() {
            this(null);
        }

        public GrpcEndpointSpec(String target) {
            super(ProtocolType.GRPC);
            this.target = target;
        }

        public String getTarget() {
            return target;
        }

        public void setTarget(String target) {
            this.target = target;
        }

        @Override
        public String asText() {
            return target;
        }
    }
}
