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

package com.zqzqq.bootkits.ai.exception;

/**
 * AI 调用统一异常。消息中不包含 apiKey 等敏感信息。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public class AiException extends RuntimeException {

    private final transient String providerId;
    private final transient FailureKind kind;

    public AiException(String providerId, String message) {
        this(providerId, FailureKind.CLIENT, message, null);
    }

    public AiException(String providerId, FailureKind kind, String message) {
        this(providerId, kind, message, null);
    }

    public AiException(String providerId, FailureKind kind, String message, Throwable cause) {
        super("[" + providerId + "] " + message, cause);
        this.providerId = providerId;
        this.kind = kind;
    }

    public String getProviderId() {
        return providerId;
    }

    /** 失败分类，供门面判定是否重试/降级。 */
    public FailureKind getKind() {
        return kind;
    }
}
