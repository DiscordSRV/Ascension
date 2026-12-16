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

import com.discordsrv.api.color.Color;
import com.discordsrv.api.discord.entity.JDAEntity;
import com.discordsrv.api.discord.entity.component.api.ComponentFormatter;
import com.discordsrv.api.discord.entity.component.api.MessageComponent;
import com.discordsrv.api.discord.entity.message.DiscordMessageEmbed;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponentUnion;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A Discord container.
 */
public class DiscordMessageContainer implements MessageComponent<Container>  {

    /**
     * Create a new builder for {@link DiscordMessageContainer}s.
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    private final int uniqueId;
    private final List<MessageComponent<?>> components;
    private final boolean isSpoiler;
    private final Color accentColor;
    private final String unformattedColor;
    private final boolean disabled;

    public DiscordMessageContainer(int uniqueId, List<MessageComponent<?>> components, boolean isSpoiler, Color accentColor, boolean disabled) {
        this.uniqueId = uniqueId;
        this.components = new ArrayList<>(components);
        this.isSpoiler = isSpoiler;
        this.accentColor = accentColor;
        this.unformattedColor = String.valueOf(accentColor != null ? accentColor.hex() : null);
        this.disabled = disabled;
    }

    public int getUniqueId() {
        return uniqueId;
    }

    public List<MessageComponent<?>> getComponents() {
        return components;
    }

    public boolean isSpoiler() {
        return isSpoiler;
    }

    @Nullable
    public Color getColor() {
        return accentColor;
    }

    @Nullable
    public String getUnformattedColor() {
        return unformattedColor;
    }

    public boolean isDisabled() {
        return disabled;
    }

    public boolean isEnabled() {
        return !disabled;
    }

    @NotNull
    public Builder toBuilder() {
        return new Builder(this);
    }

    @Override
    @NotNull
    public DiscordMessageContainer format(@NotNull ComponentFormatter formatter) {
        Builder containerBuilder = toBuilder();

        Color color = containerBuilder.getColor();
        String formattedColorHex = formatter.formatPlain(containerBuilder.getUnformattedColor());
        try {
            if (formattedColorHex != null) color = new Color(formattedColorHex);
        } catch (Throwable ignored) {}
        containerBuilder.setColor(color);

        List<MessageComponent<?>> formattedComponents = new ArrayList<>(components.size());
        for (MessageComponent<?> component : components) {
            formattedComponents.add(component.format(formatter));
        }
        containerBuilder.setComponents(formattedComponents);
        return containerBuilder.build();
    }

    @NotNull
    public Container asJDA() {
        Container container = Container.of(components.stream().map(JDAEntity::asJDA).map(entity -> (ContainerChildComponentUnion) entity).collect(Collectors.toList()))
                .withAccentColor(accentColor != null ? accentColor.rgb() : null)
                .withSpoiler(isSpoiler)
                .withDisabled(disabled);
        if (uniqueId > 0) container = container.withUniqueId(uniqueId);
        return container;
    }

    @SuppressWarnings({"UnusedReturnValue", "unused"}) // API
    public static class Builder {

        private int uniqueId;
        private List<MessageComponent<?>> components;
        private boolean isSpoiler;
        private Color accentColor;
        private String unformattedColor;
        private boolean disabled;

        protected Builder() {
            this.uniqueId = -1;
            this.components = new ArrayList<>();
            this.isSpoiler = false;
            this.accentColor = null;
            this.unformattedColor = null;
            this.disabled = false;
        }

        protected Builder(int uniqueId, List<MessageComponent<?>> components, boolean isSpoiler, Color accentColor, boolean disabled) {
            this.uniqueId = uniqueId;
            this.components = new ArrayList<>(components);
            this.isSpoiler = isSpoiler;
            this.accentColor = accentColor;
            this.unformattedColor = String.valueOf(accentColor != null ? accentColor.hex() : null);
            this.disabled = disabled;
        }

        protected Builder(DiscordMessageContainer container) {
            this.uniqueId = container.uniqueId;
            this.components = new ArrayList<>(container.components);
            this.isSpoiler = container.isSpoiler;
            this.accentColor = container.accentColor;
            this.unformattedColor = container.unformattedColor;
            this.disabled = container.disabled;
        }

        public int getUniqueId() {
            return uniqueId;
        }

        public Builder setUniqueId(int uniqueId) {
            this.uniqueId = uniqueId;
            return this;
        }

        public List<MessageComponent<?>> getComponents() {
            return components;
        }

        public Builder setComponents(List<MessageComponent<?>> components) {
            this.components = new ArrayList<>(components);
            return this;
        }

        public Builder addComponent(MessageComponent<?> component) {
            this.components.add(component);
            return this;
        }

        public Builder removeComponent(MessageComponent<?> component) {
            this.components.remove(component);
            return this;
        }

        public boolean isSpoiler() {
            return isSpoiler;
        }

        public Builder setSpoiler(boolean spoiler) {
            isSpoiler = spoiler;
            return this;
        }

        @Nullable
        public Color getColor() {
            return accentColor;
        }

        @NotNull
        public Builder setColor(@Nullable Color color) {
            this.accentColor = color;
            this.unformattedColor = String.valueOf(color != null ? color.hex() : null);
            return this;
        }

        @Nullable
        public String getUnformattedColor() {
            return unformattedColor;
        }

        @NotNull
        public Builder setUnformattedColor(String unformattedColor) {
            this.unformattedColor = unformattedColor;
            return this;
        }

        @NotNull
        public Builder setColor(int rgb) {
            return setColor(new Color(rgb));
        }

        public boolean isDisabled() {
            return disabled;
        }

        public Builder setDisabled(boolean disabled) {
            this.disabled = disabled;
            return this;
        }

        @NotNull
        public DiscordMessageContainer build() {
            return new DiscordMessageContainer(uniqueId, components, isSpoiler, accentColor, disabled);
        }

        @SuppressWarnings("MethodDoesntCallSuperMethod")
        @Override
        @NotNull
        public Builder clone() {
            return new Builder(uniqueId, components, isSpoiler, accentColor, disabled);
        }
    }
}
