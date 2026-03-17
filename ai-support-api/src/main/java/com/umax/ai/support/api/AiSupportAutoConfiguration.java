package com.umax.ai.support.api;

import com.umax.ai.support.api.register.AiToolAutoRegistrar;
import com.umax.ai.support.api.register.AiToolScanner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@ConditionalOnProperty(name = "ai-support.server-url")
@Import({AiToolScanner.class, AiToolAutoRegistrar.class})
public class AiSupportAutoConfiguration {
}
