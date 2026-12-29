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

package com.zqzqq.bootkits.ai.observability;

import com.zqzqq.bootkits.ai.model.Usage;

import java.math.BigDecimal;

/**
 * 把 token 用量折算成成本（默认 USD）。未知模型返回 {@code null}（不计）。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public interface CostEstimator {

    BigDecimal estimateUsd(String model, Usage usage);
}
