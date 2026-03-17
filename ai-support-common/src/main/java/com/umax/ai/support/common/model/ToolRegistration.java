package com.umax.ai.support.common.model;

import java.util.List;

/**
 * Tool registration DTO shared by client and server.
 */
public class ToolRegistration {

    private String name;
    private String description;
    private String endpoint;
    private String httpMethod;
    private List<ParamSchema> params;

    public ToolRegistration() {
    }

    public ToolRegistration(String name, String description, String endpoint, String httpMethod, List<ParamSchema> params) {
        this.name = name;
        this.description = description;
        this.endpoint = endpoint;
        this.httpMethod = httpMethod;
        this.params = params;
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
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getHttpMethod() {
        return httpMethod;
    }

    public void setHttpMethod(String httpMethod) {
        this.httpMethod = httpMethod;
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
}
