package com.umax.ai.support.core.model;

import java.util.ArrayList;
import java.util.List;

public class ToolSchema {
    private List<ToolField> fields = new ArrayList<>();

    public List<ToolField> getFields() {
        return fields;
    }

    public void setFields(List<ToolField> fields) {
        this.fields = fields;
    }

    public void addField(String name, String type, boolean required, String description) {
        ToolField field = new ToolField();
        field.setName(name);
        field.setType(type);
        field.setRequired(required);
        field.setDescription(description);
        this.fields.add(field);
    }

    public static class ToolField {
        private String name;
        private String type;
        private boolean required;
        private String description;

        // Getters and setters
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