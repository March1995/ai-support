package com.umax.ai.support.core.model;

import java.util.HashMap;
import java.util.Map;

public class AIRequest {
    private Map<String, String> parameters = new HashMap<>();

    public Map<String, String> getParameters() {
        return parameters;
    }

    public void setParameters(Map<String, String> parameters) {
        this.parameters = parameters;
    }

    public String get(String key) {
        return parameters.get(key);
    }

    public AIRequest add(String key, String value) {
        parameters.put(key, value);
        return this;
    }
}