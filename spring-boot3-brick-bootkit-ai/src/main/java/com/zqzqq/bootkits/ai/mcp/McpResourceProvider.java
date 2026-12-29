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

package com.zqzqq.bootkits.ai.mcp;

import java.util.List;
import java.util.Optional;

/**
 * MCP 资源来源（对齐 dsh 的 mcp-resources）：把只读领域数据（配置、目录、清单等）以 resources 暴露给模型。
 * 无实现时 MCP 广告空 resources。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface McpResourceProvider {

    /** 资源条目。 */
    record Resource(String uri, String name, String description, String mimeType) {
    }

    /** 资源内容。 */
    record ResourceContents(String uri, String mimeType, String text) {
    }

    List<Resource> list();

    Optional<ResourceContents> read(String uri);

    /** 空实现（默认）。 */
    static McpResourceProvider empty() {
        return new McpResourceProvider() {
            @Override
            public List<Resource> list() {
                return List.of();
            }

            @Override
            public Optional<ResourceContents> read(String uri) {
                return Optional.empty();
            }
        };
    }
}
