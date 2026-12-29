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
 * 多模态消息内容块（OpenAI content parts 形状）。
 *
 * @param type     "text" 或 "image_url"
 * @param text     文本（type=text 时）
 * @param imageUrl 图片（type=image_url 时）
 * @author brick-bootkit
 * @since 4.1.0
 */
public record ContentPart(String type, String text, ImageUrl imageUrl) {

    public static ContentPart text(String value) {
        return new ContentPart("text", value, null);
    }

    public static ContentPart imageUrl(String url, String detail) {
        return new ContentPart("image_url", null, new ImageUrl(url, detail));
    }

    /** 图片 URL 块。 */
    public record ImageUrl(String url, String detail) {
    }
}
