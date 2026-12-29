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

package com.zqzqq.bootkits.ai.model;

import java.util.Locale;

/**
 * 对话消息角色。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public enum Role {

    SYSTEM,
    USER,
    ASSISTANT,
    TOOL;

    /** 转为 OpenAI 兼容 API 使用的小写值。 */
    public String wireValue() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 从 wire 文本解析角色，未知值回退为 USER。 */
    public static Role fromWire(String value) {
        if (value == null) {
            return USER;
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "system" -> SYSTEM;
            case "assistant" -> ASSISTANT;
            case "tool" -> TOOL;
            default -> USER;
        };
    }
}
