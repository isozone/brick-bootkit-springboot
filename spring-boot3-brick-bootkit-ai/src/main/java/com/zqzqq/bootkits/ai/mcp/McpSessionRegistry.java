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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * MCP 会话注册表（传输无关）：每个会话可有多个「下行 sink」（如 SSE 通道），用于服务端主动推送通知。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class McpSessionRegistry {

    private final Map<String, List<Consumer<String>>> sinks = new ConcurrentHashMap<>();

    public String newSession() {
        String id = UUID.randomUUID().toString();
        sinks.put(id, new CopyOnWriteArrayList<>());
        return id;
    }

    public boolean has(String sessionId) {
        return sessionId != null && sinks.containsKey(sessionId);
    }

    public void addSink(String sessionId, Consumer<String> sink) {
        sinks.computeIfAbsent(sessionId, k -> new CopyOnWriteArrayList<>()).add(sink);
    }

    public void remove(String sessionId) {
        sinks.remove(sessionId);
    }

    public void push(String sessionId, String message) {
        List<Consumer<String>> list = sinks.get(sessionId);
        if (list != null) {
            list.forEach(sink -> sink.accept(message));
        }
    }

    public void broadcast(String message) {
        sinks.values().forEach(list -> list.forEach(sink -> sink.accept(message)));
    }

    public int sessionCount() {
        return sinks.size();
    }
}
