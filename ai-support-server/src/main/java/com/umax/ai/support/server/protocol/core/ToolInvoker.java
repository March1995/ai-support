package com.umax.ai.support.server.protocol.core;

import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.common.model.ToolRegistration.ProtocolType;

import java.util.Map;

/**
 * 协议核心层的工具调用抽象。
 */
public interface ToolInvoker {

    String invoke(ToolRegistration registration, Map<String, Object> arguments);

    ProtocolType getProtocolType();

    default String getProtocol() {
        ProtocolType protocolType = getProtocolType();
        return protocolType != null ? protocolType.name() : null;
    }

    default boolean validate(ToolRegistration registration) {
        return registration != null
                && registration.getName() != null
                && registration.getEndpoint() != null;
    }
}
