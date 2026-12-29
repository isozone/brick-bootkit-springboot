/**
 * Copyright 2019-Present starBlues and the brick-bootkit contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.zqzqq.bootkits.springboot.starter.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.core.communication.PluginServiceRegistry;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 把「服务接口的一个方法」适配成一个工具。反射调用首个服务实例。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
final class ServiceMethodTool implements ToolCallback {

    private final Class<?> serviceInterface;
    private final Method method;
    private final PluginServiceRegistry registry;
    private final ObjectMapper mapper;

    ServiceMethodTool(Class<?> serviceInterface, Method method, PluginServiceRegistry registry, ObjectMapper mapper) {
        this.serviceInterface = serviceInterface;
        this.method = method;
        this.registry = registry;
        this.mapper = mapper;
        this.method.setAccessible(true);
    }

    @Override
    public String name() {
        return sanitize(serviceInterface.getSimpleName() + "_" + method.getName());
    }

    @Override
    public String description() {
        return "调用服务 " + serviceInterface.getName() + "#" + method.getName();
    }

    @Override
    public Map<String, Object> annotations() {
        String m = method.getName().toLowerCase(java.util.Locale.ROOT);
        boolean readOnly = m.startsWith("get") || m.startsWith("find") || m.startsWith("list")
                || m.startsWith("query") || m.startsWith("read") || m.startsWith("count")
                || m.startsWith("exists") || m.startsWith("is") || m.startsWith("search");
        Map<String, Object> ann = new LinkedHashMap<>();
        ann.put("readOnlyHint", readOnly);
        ann.put("destructiveHint", !readOnly);
        ann.put("idempotentHint", readOnly);
        ann.put("openWorldHint", false);
        return ann;
    }

    @Override
    public Map<String, Object> parameterSchema() {
        Parameter[] params = method.getParameters();
        Map<String, Object> properties = new LinkedHashMap<>();
        List<String> required = new java.util.ArrayList<>();
        for (int i = 0; i < params.length; i++) {
            String key = paramKey(params[i], i);
            properties.put(key, Map.of("type", jsonType(params[i].getType())));
            required.add(key);
        }
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", required);
        return schema;
    }

    @Override
    public Object call(Map<String, Object> arguments) {
        List<?> services = registry.getServices(serviceInterface);
        if (services.isEmpty()) {
            throw new IllegalStateException("服务未注册: " + serviceInterface.getName());
        }
        Object instance = services.get(0);
        Parameter[] params = method.getParameters();
        Object[] argv = new Object[params.length];
        Map<String, Object> args = arguments == null ? Map.of() : arguments;
        for (int i = 0; i < params.length; i++) {
            String key = paramKey(params[i], i);
            Object raw = args.get(key);
            if (raw == null) {
                raw = args.get(params[i].getName());
            }
            if (raw == null) {
                raw = args.get("arg" + i);
            }
            argv[i] = raw == null ? null : mapper.convertValue(raw, params[i].getType());
        }
        try {
            return method.invoke(instance, argv);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("工具调用失败: " + e.getMessage(), e);
        }
    }

    /** -parameters 编译时用真实名，否则回退 argN。 */
    private static String paramKey(Parameter parameter, int index) {
        String n = parameter.getName();
        return (n != null && !n.startsWith("arg")) ? n : "arg" + index;
    }

    private static String jsonType(Class<?> type) {
        if (type == String.class || type == char.class || type == Character.class || type.isEnum()) {
            return "string";
        }
        if (type == boolean.class || type == Boolean.class) {
            return "boolean";
        }
        if (type == int.class || type == long.class || type == short.class || type == byte.class
                || Integer.class.isAssignableFrom(type) || Long.class.isAssignableFrom(type)) {
            return "integer";
        }
        if (type == double.class || type == float.class
                || Double.class.isAssignableFrom(type) || Float.class.isAssignableFrom(type)) {
            return "number";
        }
        return "object";
    }

    private static String sanitize(String s) {
        return s.replaceAll("[^A-Za-z0-9_-]", "_");
    }
}
