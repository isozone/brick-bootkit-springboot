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
import java.util.Map;

/**
 * 常见模型定价表（USD / 1M token）。可通过自定义 {@link CostEstimator} bean 覆盖。
 *
 * @author brick-bootkit
 * @since 4.1.0
 */
public final class DefaultCostEstimator implements CostEstimator {

    // [输入, 输出] 每百万 token 美元价
    private static final Map<String, double[]> PRICES = Map.of(
            "gpt-4o-mini", new double[]{0.15, 0.60},
            "gpt-4o", new double[]{2.50, 10.00},
            "text-embedding-3-small", new double[]{0.02, 0.0},
            "text-embedding-3-large", new double[]{0.13, 0.0});

    @Override
    public BigDecimal estimateUsd(String model, Usage usage) {
        if (model == null || usage == null) {
            return null;
        }
        double[] price = PRICES.get(model);
        if (price == null) {
            return null;
        }
        double cost = usage.promptTokens() / 1_000_000.0 * price[0]
                + usage.completionTokens() / 1_000_000.0 * price[1];
        if (cost <= 0) {
            return null;
        }
        return BigDecimal.valueOf(cost);
    }
}
