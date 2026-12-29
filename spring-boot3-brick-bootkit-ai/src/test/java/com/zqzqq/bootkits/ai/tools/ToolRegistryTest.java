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

package com.zqzqq.bootkits.ai.tools;

import com.zqzqq.bootkits.ai.model.ToolSpec;
import com.zqzqq.bootkits.ai.spi.ToolCallback;
import com.zqzqq.bootkits.ai.spi.ToolContributor;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolRegistryTest {

    private ToolCallback cb(String name) {
        return new ToolCallback() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String description() {
                return "d-" + name;
            }

            @Override
            public Map<String, Object> parameterSchema() {
                return Map.of("type", "object");
            }

            @Override
            public Object call(Map<String, Object> arguments) {
                return "ok-" + name;
            }
        };
    }

    @Test
    void collectsCallbacksAndContributorsDedupByName() {
        ToolContributor contributor = () -> List.of(cb("x"), cb("y"));
        ToolRegistry registry = new ToolRegistry(List.of(cb("x")), List.of(contributor));
        assertEquals(2, registry.size());
        List<String> names = registry.toToolSpecs().stream().map(ToolSpec::name).toList();
        assertTrue(names.containsAll(List.of("x", "y")));
    }

    @Test
    void emptyRegistryWhenNoBeans() {
        ToolRegistry registry = new ToolRegistry(List.of(), List.of());
        assertEquals(0, registry.size());
        assertEquals(List.of(), registry.toToolSpecs());
    }
}
