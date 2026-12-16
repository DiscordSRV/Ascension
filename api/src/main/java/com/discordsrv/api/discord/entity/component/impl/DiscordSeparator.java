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

import com.discordsrv.api.discord.entity.JDAEntity;
import com.discordsrv.api.discord.entity.component.api.MessageComponent;
import net.dv8tion.jda.api.components.separator.Separator;
import org.jetbrains.annotations.NotNull;

public class DiscordSeparator implements MessageComponent<Separator> {

    @NotNull
    public static DiscordSeparator of(boolean isDivider, Spacing spacing) {
        return new DiscordSeparator(isDivider, spacing);
    }

    private final boolean isDivider;
    private final Spacing spacing;

    private DiscordSeparator(boolean isDivider, Spacing spacing) {
        this.isDivider = isDivider;
        this.spacing = spacing;
    }

    public boolean isDivider() {
        return isDivider;
    }

    public Spacing getSpacing() {
        return spacing;
    }

    @Override
    public Separator asJDA() {
        return Separator.create(isDivider, spacing.asJDA());
    }

    public enum Spacing implements JDAEntity<Separator.Spacing> {
        UNKNOWN(Separator.Spacing.UNKNOWN),
        SMALL(Separator.Spacing.SMALL),
        LARGE(Separator.Spacing.LARGE);

        private final Separator.Spacing spacing;

        Spacing(Separator.Spacing spacing) {
            this.spacing = spacing;
        }

        @Override
        public Separator.Spacing asJDA() {
            return spacing;
        }
    }
}
