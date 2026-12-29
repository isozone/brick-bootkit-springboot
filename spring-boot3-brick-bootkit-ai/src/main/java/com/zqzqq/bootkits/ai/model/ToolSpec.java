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

/**
 * 工具/函数定义（请求侧，tool-use 地基）。
 *
 * @param name        工具名
 * @param description 工具说明
 * @param parametersSchema JSON Schema（原始对象，透传给 provider）
 * @author brick-bootkit
 * @since 4.1.0
 */
public record ToolSpec(String name, String description, Object parametersSchema) {
}
