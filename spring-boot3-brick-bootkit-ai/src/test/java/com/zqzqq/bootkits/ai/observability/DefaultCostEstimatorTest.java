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
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultCostEstimatorTest {

    @Test
    void computesKnownModel() {
        BigDecimal cost = new DefaultCostEstimator().estimateUsd("gpt-4o-mini", new Usage(1_000_000, 1_000_000, 2_000_000));
        assertNotNull(cost);
        // 1M*0.15 + 1M*0.60 = 0.75 USD
        assertTrue(cost.doubleValue() > 0.74 && cost.doubleValue() < 0.76);
    }

    @Test
    void embeddingOnlyPromptCost() {
        BigDecimal cost = new DefaultCostEstimator().estimateUsd("text-embedding-3-small", new Usage(1_000_000, 0, 1_000_000));
        assertNotNull(cost);
        assertTrue(cost.doubleValue() > 0.019 && cost.doubleValue() < 0.021);
    }

    @Test
    void unknownModelReturnsNull() {
        assertNull(new DefaultCostEstimator().estimateUsd("mystery", new Usage(100, 100, 200)));
        assertNull(new DefaultCostEstimator().estimateUsd(null, new Usage(100, 100, 200)));
    }
}
