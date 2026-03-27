package com.umax.ai.support.server.protocol.core;

import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.common.model.ToolRegistration.ProtocolType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * 协议核心层的调用器注册中心。
 */
@Component
public class ToolInvokerRegistry {

    private static final Logger log = Logger.getLogger(ToolInvokerRegistry.class.getName());

    private final Map<ProtocolType, ToolInvoker> invokers = new ConcurrentHashMap<>();

    @Autowired
    public void registerInvokers(List<ToolInvoker> invokers) {
        invokers.forEach(invoker -> {
            ProtocolType protocol = invoker.getProtocolType();
            this.invokers.put(protocol, invoker);
            log.info("[ai-support] ToolInvoker registered for protocol: " + protocol);
        });
    }

    public ToolInvoker getInvoker(String protocol) {
        return getInvoker(ProtocolType.from(protocol));
    }

    public ToolInvoker getInvoker(ProtocolType protocol) {
        ProtocolType protocolKey = protocol != null ? protocol : ProtocolType.HTTP;
        ToolInvoker invoker = invokers.get(protocolKey);
        if (invoker == null) {
            throw new IllegalArgumentException("Unsupported protocol: " + protocol + ". Available protocols: " + invokers.keySet());
        }
        return invoker;
    }

    public Map<ProtocolType, ToolInvoker> getAllInvokers() {
        return Map.copyOf(invokers);
    }

    public boolean validate(ToolRegistration registration) {
        if (registration == null) {
            return false;
        }
        ProtocolType protocol = registration.getProtocolType() != null ? registration.getProtocolType() : ProtocolType.HTTP;
        ToolInvoker invoker = invokers.get(protocol);
        return invoker != null && invoker.validate(registration);
    }
}
