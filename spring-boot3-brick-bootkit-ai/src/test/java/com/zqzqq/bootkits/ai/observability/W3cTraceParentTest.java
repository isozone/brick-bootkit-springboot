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

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class W3cTraceParentTest {

    @Test
    void parsesValidHeader() {
        Optional<W3cTraceParent> tp = W3cTraceParent.parse("00-0123456789abcdef0123456789abcdef-0123456789abcdef-01");
        assertTrue(tp.isPresent());
        assertEquals("0123456789abcdef0123456789abcdef", tp.get().traceId());
        assertEquals("0123456789abcdef", tp.get().spanId());
    }

    @Test
    void rejectsInvalid() {
        assertTrue(W3cTraceParent.parse(null).isEmpty());
        assertTrue(W3cTraceParent.parse("garbage").isEmpty());
        assertTrue(W3cTraceParent.parse("00-00000000000000000000000000000000-0123456789abcdef-01").isEmpty());
        assertTrue(W3cTraceParent.parse("00-0123456789ABCDEF0123456789ABCDEF-0123456789abcdef-01").isEmpty());
        assertTrue(W3cTraceParent.parse("00-short-span-01").isEmpty());
    }
}
