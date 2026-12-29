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
 * AI 调用失败分类，驱动两层韧性决策：
 * <ul>
 *   <li>{@link #retryable()}：传输层是否对同一 provider 重试（退避）。</li>
 *   <li>{@link #failoverable()}：门面层是否切换到链上下一个 provider。</li>
 * </ul>
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public enum FailureKind {

    /** 5xx / 429 / 408 / 网络异常：同 provider 重试，仍失败则可降级。 */
    RETRYABLE(true, true),
    /** 401 / 403 鉴权：快速失败，不重试、不降级。 */
    AUTH(false, false),
    /** 其它 4xx（含解析请求错误）：不重试、不降级。 */
    CLIENT(false, false),
    /** provider 不支持该能力：不重试，但可降级到下一个。 */
    UNSUPPORTED(true, false),
    /** 响应解析失败：不重试、不降级（数据问题）。 */
    PARSE(false, false),
    /** 调用被中断：不重试、不降级。 */
    INTERRUPTED(false, false);

    private final boolean retryable;
    private final boolean failoverable;

    FailureKind(boolean retryable, boolean failoverable) {
        this.retryable = retryable;
        this.failoverable = failoverable;
    }

    public boolean retryable() {
        return retryable;
    }

    public boolean failoverable() {
        return failoverable;
    }
}
