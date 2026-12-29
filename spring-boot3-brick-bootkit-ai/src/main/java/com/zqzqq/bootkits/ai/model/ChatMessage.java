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

import java.util.List;

/**
 * 单条对话消息。
 *
 * @param role       角色
 * @param content    文本内容
 * @param name       可选消息名
 * @param toolCalls  assistant 携带的工具调用
 * @param toolCallId tool 角色回传结果对应的调用 id
 * @param parts      多模态内容块（非空时优先于 content 下发）
 * @author brick-bootkit
 * @since 4.1.0
 */
public record ChatMessage(Role role, String content, String name,
                          List<ToolCall> toolCalls, String toolCallId, List<ContentPart> parts) {

    public ChatMessage {
        toolCalls = toolCalls == null ? null : List.copyOf(toolCalls);
        parts = parts == null ? null : List.copyOf(parts);
    }

    public ChatMessage(Role role, String content, String name, List<ToolCall> toolCalls, String toolCallId) {
        this(role, content, name, toolCalls, toolCallId, null);
    }

    public ChatMessage(Role role, String content, String name) {
        this(role, content, name, null, null, null);
    }

    public static ChatMessage system(String content) {
        return new ChatMessage(Role.SYSTEM, content, null);
    }

    public static ChatMessage user(String content) {
        return new ChatMessage(Role.USER, content, null);
    }

    public static ChatMessage assistant(String content) {
        return new ChatMessage(Role.ASSISTANT, content, null);
    }

    public static ChatMessage assistantToolCalls(List<ToolCall> toolCalls) {
        return new ChatMessage(Role.ASSISTANT, null, null, toolCalls, null, null);
    }

    public static ChatMessage tool(String toolCallId, String content) {
        return new ChatMessage(Role.TOOL, content, null, null, toolCallId, null);
    }

    /** 多模态：文本 + 图片 URL。 */
    public static ChatMessage userWithImage(String text, String imageUrl) {
        return new ChatMessage(Role.USER, null, null, null, null,
                List.of(ContentPart.text(text), ContentPart.imageUrl(imageUrl, "auto")));
    }
}
