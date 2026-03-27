package com.umax.ai.support.api.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注在 Controller 方法上，声明该方法为一个 AI 工具。
 * 启动时自动扫描并注册到 AI Support Server。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AiTool {

    /** 工具名称，全局唯一，如 "order_analysis" */
    String name();

    /** 工具描述，AI 模型据此判断何时调用 */
    String description();

    /** 协议类型，默认 HTTP */
    String protocol() default "HTTP";
}
