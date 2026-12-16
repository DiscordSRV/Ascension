/*
 * This file is part of the DiscordSRV API, licensed under the MIT License
 * Copyright (c) 2016-2026 Austin "Scarsz" Shapiro, Henri "Vankka" Schubin and DiscordSRV contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.discordsrv.api.discord.entity.component.impl;

import com.discordsrv.api.discord.entity.component.api.ComponentFormatter;
import com.discordsrv.api.discord.entity.component.api.MessageComponent;
import com.discordsrv.api.discord.entity.component.api.SectionContentComponent;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import org.jetbrains.annotations.CheckReturnValue;
import org.jetbrains.annotations.NotNull;

/**
 * A Discord text display.
 */
public class DiscordTextDisplay implements MessageComponent<TextDisplay>, SectionContentComponent<TextDisplay> {

    /**
     * Creates a new TextDisplay builder.
     *
     * @return a new text display builder
     */
    @NotNull
    public static Builder builder(String content) {
        return new Builder(content);
    }

    private final String content;

    private DiscordTextDisplay(String content) {
        this.content = content;
    }

    public String getContent() {
        return content;
    }

    @Override
    @NotNull
    public DiscordTextDisplay format(@NotNull ComponentFormatter formatter) {
        return DiscordTextDisplay.builder(formatter.formatMarkdown(content)).build();
    }

    @Override
    public TextDisplay asJDA() {
        return TextDisplay.of(content);
    }

    @CheckReturnValue
    public static class Builder {

        private String content;

        public Builder(String content) {
            this.content = content;
        }

        /**
         * Set the content for this text display.
         *
         * @param content the content to set
         * @return this builder, useful for chaining
         */
        public Builder setContent(String content) {
            this.content = content;
            return this;
        }

        /**
         * Creates the text display.
         * @return a new text display
         */
        public DiscordTextDisplay build() {
            return new DiscordTextDisplay(content);
        }
    }
}
