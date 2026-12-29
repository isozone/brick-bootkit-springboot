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

import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.core.communication.PluginServiceRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CapabilityToolContributorTest {

    public interface Greeter {
        String greet(String name);

        String getName(String id);
    }

    static final class GreeterImpl implements Greeter {
        @Override
        public String greet(String name) {
            return "Hello " + name;
        }

        @Override
        public String getName(String id) {
            return "name-" + id;
        }
    }

    @Test
    void exposesServiceMethodAsTool() {
        PluginServiceRegistry registry = mock(PluginServiceRegistry.class);
        when(registry.getRegisteredInterfaces()).thenReturn(Set.of(Greeter.class));
        doReturn(List.of(new GreeterImpl())).when(registry).getServices(Greeter.class);

        CapabilityToolContributor contributor = new CapabilityToolContributor(registry);
        List<ToolCallback> tools = contributor.tools();

        assertTrue(tools.stream().anyMatch(t -> t.name().equals("Greeter_greet")));
        ToolCallback greet = tools.stream().filter(t -> t.name().equals("Greeter_greet")).findFirst().orElseThrow();
        Map<String, Object> schema = greet.parameterSchema();
        assertEquals("object", schema.get("type"));
        // -parameters 编译：使用真实参数名 name
        @SuppressWarnings("unchecked")
        Map<String, Object> props = (Map<String, Object>) schema.get("properties");
        assertTrue(props.containsKey("name"));
        assertEquals("Hello World", greet.call(Map.of("name", "World")));
        // 注解启发式：greet 视为写(需批准)，getName 视为只读
        assertEquals(Boolean.TRUE, greet.annotations().get("destructiveHint"));
        ToolCallback getName = tools.stream().filter(t -> t.name().equals("Greeter_getName")).findFirst().orElseThrow();
        assertEquals(Boolean.TRUE, getName.annotations().get("readOnlyHint"));
    }
}
