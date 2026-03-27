package com.umax.ai.support.api.register;

import com.umax.ai.support.api.annotation.AiParam;
import com.umax.ai.support.api.annotation.AiTool;
import com.umax.ai.support.common.model.ToolRegistration;
import com.umax.ai.support.common.model.ToolRegistration.EndpointSpec;
import com.umax.ai.support.common.model.ToolRegistration.ParamSchema;
import com.umax.ai.support.common.model.ToolRegistration.ProtocolType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 扫描 ApplicationContext 中所有带 @AiTool 注解的方法，
 * 提取元数据构建 ToolRegistration 列表。
 */
@Component
public class AiToolScanner {

    private static final Set<Class<?>> NUMBER_TYPES = new HashSet<>(Arrays.asList(
            int.class, Integer.class, long.class, Long.class,
            float.class, Float.class, double.class, Double.class, BigDecimal.class
    ));

    private static final Set<Class<?>> BOOLEAN_TYPES = new HashSet<>(Arrays.asList(
            boolean.class, Boolean.class
    ));

    @Value("${ai-support.base-url:}")
    private String baseUrl;

    @Value("${server.port:8080}")
    private String serverPort;

    @Value("${ai-support.grpc-port:}")
    private String grpcPort;

    public List<ToolRegistration> scan(ApplicationContext context) {
        List<ToolRegistration> registrations = new ArrayList<>();
        String effectiveBaseUrl = resolveBaseUrl();
        String grpcEndpoint = resolveGrpcEndpoint();

        for (String beanName : context.getBeanDefinitionNames()) {
            Object bean;
            try {
                bean = context.getBean(beanName);
            } catch (Exception e) {
                continue;
            }

            Class<?> beanClass = bean.getClass();
            // 处理 CGLIB 代理
            if (beanClass.getName().contains("$$")) {
                beanClass = beanClass.getSuperclass();
            }

            String classMapping = extractClassMapping(beanClass);

            for (Method method : beanClass.getDeclaredMethods()) {
                AiTool aiTool = method.getAnnotation(AiTool.class);
                if (aiTool == null) {
                    continue;
                }

                String methodMapping = extractMethodMapping(method);
                ProtocolType protocol = ProtocolType.from(aiTool.protocol());
                String httpMethod = extractHttpMethod(method);
                EndpointSpec endpointSpec = buildEndpoint(protocol, effectiveBaseUrl, grpcEndpoint, classMapping, methodMapping, httpMethod);
                List<ParamSchema> params = extractParams(method);

                ToolRegistration registration = new ToolRegistration(
                        aiTool.name(),
                        aiTool.description(),
                        endpointSpec.asText(),
                        httpMethod,
                        params
                );
                registration.setProtocolType(protocol);
                registration.setEndpointSpec(endpointSpec);
                registrations.add(registration);
            }
        }
        return registrations;
    }

    private String resolveBaseUrl() {
        if (baseUrl != null && !baseUrl.isEmpty()) {
            return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        }
        return "http://localhost:" + serverPort;
    }

    private String resolveGrpcEndpoint() {
        String port = (grpcPort != null && !grpcPort.isBlank()) ? grpcPort : serverPort;
        return "localhost:" + port;
    }

    private EndpointSpec buildEndpoint(ProtocolType protocol,
                                       String effectiveBaseUrl,
                                       String grpcEndpoint,
                                       String classMapping,
                                       String methodMapping,
                                       String httpMethod) {
        if (protocol == ProtocolType.GRPC) {
            return EndpointSpec.grpc(grpcEndpoint);
        }
        return EndpointSpec.http(effectiveBaseUrl + classMapping + methodMapping, httpMethod);
    }

    private String extractClassMapping(Class<?> clazz) {
        RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(clazz, RequestMapping.class);
        if (mapping != null && mapping.value().length > 0) {
            return mapping.value()[0];
        }
        return "";
    }

    private String extractMethodMapping(Method method) {
        RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
        if (mapping != null && mapping.value().length > 0) {
            return mapping.value()[0];
        }
        return "";
    }

    private String extractHttpMethod(Method method) {
        RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
        if (mapping != null && mapping.method().length > 0) {
            return mapping.method()[0].name();
        }
        return "POST";
    }

    private List<ParamSchema> extractParams(Method method) {
        List<ParamSchema> params = new ArrayList<>();
        Parameter[] parameters = method.getParameters();

        for (Parameter param : parameters) {
            // 情况B: @RequestBody DTO → 扫描字段上的 @AiParam
            if (param.isAnnotationPresent(RequestBody.class)) {
                params.addAll(extractFromDto(param.getType()));
                continue;
            }

            // 情况A: @AiParam 直接在方法参数上
            AiParam aiParam = param.getAnnotation(AiParam.class);
            if (aiParam != null) {
                String name = aiParam.name().isEmpty() ? param.getName() : aiParam.name();
                params.add(new ParamSchema(name, mapType(param.getType()), aiParam.required(), aiParam.description()));
            }
        }
        return params;
    }

    private List<ParamSchema> extractFromDto(Class<?> dtoClass) {
        List<ParamSchema> params = new ArrayList<>();
        for (Field field : dtoClass.getDeclaredFields()) {
            AiParam aiParam = field.getAnnotation(AiParam.class);
            if (aiParam != null) {
                String name = aiParam.name().isEmpty() ? field.getName() : aiParam.name();
                params.add(new ParamSchema(name, mapType(field.getType()), aiParam.required(), aiParam.description()));
            }
        }
        return params;
    }

    private String mapType(Class<?> type) {
        if (NUMBER_TYPES.contains(type)) {
            return "number";
        }
        if (BOOLEAN_TYPES.contains(type)) {
            return "boolean";
        }
        return "string";
    }
}
