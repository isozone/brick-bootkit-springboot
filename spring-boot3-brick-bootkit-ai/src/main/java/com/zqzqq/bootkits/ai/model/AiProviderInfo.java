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
 * 当前生效 provider 的诊断信息，不含密钥。供 doctor/排障使用。
 *
 * @param providerId provider 标识
 * @param model      默认模型
 * @author brick-bootkit
 * @since 4.1.0
 */
public record AiProviderInfo(String providerId, String model) {
}
