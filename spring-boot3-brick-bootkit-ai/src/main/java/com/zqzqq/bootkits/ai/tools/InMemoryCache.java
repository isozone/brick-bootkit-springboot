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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简单进程内缓存（有界，超限时整体清空，够用且无额外依赖）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class InMemoryCache implements Cache {

    private final Map<String, Object> map = new ConcurrentHashMap<>();
    private final int maxSize;

    public InMemoryCache() {
        this(1024);
    }

    public InMemoryCache(int maxSize) {
        this.maxSize = maxSize <= 0 ? 1024 : maxSize;
    }

    @Override
    public Object get(String key) {
        return map.get(key);
    }

    @Override
    public void put(String key, Object value) {
        if (map.size() >= maxSize) {
            map.clear();
        }
        map.put(key, value);
    }

    @Override
    public void invalidate(String key) {
        map.remove(key);
    }
}
