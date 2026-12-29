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

import java.util.Map;

/**
 * 工具执行前的权限裁决（对齐 CosmosBot dsh 的 guard/sandbox 思路）。写/破坏性工具默认需要批准。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface ToolGuard {

    /** 决策。 */
    enum Decision { ALLOW, REQUIRE_APPROVAL, DENY }

    Decision check(com.zqzqq.bootkits.ai.spi.ToolCallback tool, Map<String, Object> arguments);

    /** 默认守卫：破坏性工具需批准，其余放行。 */
    static ToolGuard defaultGuard() {
        return (tool, arguments) -> tool.destructive() ? Decision.REQUIRE_APPROVAL : Decision.ALLOW;
    }
}
