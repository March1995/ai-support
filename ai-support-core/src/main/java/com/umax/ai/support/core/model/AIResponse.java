package com.umax.ai.support.core.model;

import java.util.HashMap;
import java.util.Map;

public class AIResponse {
    private Map<String, Object> results = new HashMap<>();

    public Map<String, Object> getResults() {
        return results;
    }

    public void setResults(Map<String, Object> results) {
        this.results = results;
    }

    public Object get(String key) {
        return results.get(key);
    }

    public AIResponse add(String key, Object value) {
        results.put(key, value);
        return this;
    }
}