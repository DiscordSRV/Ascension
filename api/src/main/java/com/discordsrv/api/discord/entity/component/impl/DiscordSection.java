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
import com.discordsrv.api.discord.entity.component.api.SectionAccessoryComponent;
import com.discordsrv.api.discord.entity.component.api.SectionContentComponent;
import net.dv8tion.jda.api.components.section.Section;
import org.jetbrains.annotations.CheckReturnValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A Discord section.
 */
public class DiscordSection implements MessageComponent<Section> {

    /**
     * Creates a new Section builder.
     *
     * @return a new section builder
     */
    @NotNull
    public static Builder builder() {
        return new Builder(null, null, false);
    }

    /**
     * Creates a new Section builder.
     *
     * @return a new section builder
     */
    @NotNull
    public static Builder builder(SectionAccessoryComponent<?> accessory, List<SectionContentComponent<?>> components, boolean disabled) {
        return new Builder(accessory, components, disabled);
    }

    private final SectionAccessoryComponent<?> accessory;
    private final List<SectionContentComponent<?>> components;
    private final boolean disabled;

    private DiscordSection(
            SectionAccessoryComponent<?> accessory,
            List<SectionContentComponent<?>> components,
            boolean disabled
    ) {
        this.accessory = accessory;
        this.components = components;
        this.disabled = disabled;
    }

    /**
     * The accessory component for this section.
     *
     * @return the accessory component
     */
    @Nullable
    public SectionAccessoryComponent<?> getAccessory() {
        return accessory;
    }

    /**
     * The content components for this section.
     *
     * @return the content components
     */
    @NotNull
    public List<SectionContentComponent<?>> getComponents() {
        return components;
    }

    /**
     * Whether this section is disabled.
     *
     * @return true if the section is disabled, false otherwise
     */
    public boolean isDisabled() {
        return disabled;
    }

    @Override
    @NotNull
    public DiscordSection format(@NotNull ComponentFormatter formatter) {
        SectionAccessoryComponent<?> formattedAccessory = accessory != null ? accessory.format(formatter) : null;
        List<SectionContentComponent<?>> formattedComponents = new ArrayList<>(components.size());
        for (SectionContentComponent<?> child : components) {
            formattedComponents.add(child.format(formatter));
        }
        return builder(formattedAccessory, formattedComponents, disabled).build();
    }

    @Override
    public Section asJDA() {
        return Section.of(accessory.asJDA(), components.stream().map(SectionContentComponent::asJDA).collect(Collectors.toSet()))
                .withDisabled(disabled);
    }

    @CheckReturnValue
    public static class Builder {

        private SectionAccessoryComponent<?> accessory;
        private final List<SectionContentComponent<?>> components = new java.util.ArrayList<>();
        private boolean disabled;

        public Builder(
                SectionAccessoryComponent<?> accessory,
                List<SectionContentComponent<?>> components,
                boolean disabled
        ) {
            this.accessory = accessory;
            if (components != null) this.components.addAll(components);
            this.disabled = disabled;
        }


        /**
         * Set the accessory component for this section.
         *
         * @param accessory the accessory component
         * @return this builder, useful for chaining
         */
        public Builder setAccessory(SectionAccessoryComponent<?> accessory) {
            this.accessory = accessory;
            return this;
        }

        /**
         * Set the content components for this section.
         *
         * @param components the content components to set
         * @return this builder, useful for chaining
         */
        public Builder setContentComponent(List<SectionContentComponent<?>> components) {
            this.components.clear();
            this.components.addAll(components);
            return this;
        }

        /**
         * Add a content component to this section.
         *
         * @param component the content component to add
         * @return this builder, useful for chaining
         */
        public Builder addContentComponent(SectionContentComponent<?> component) {
            this.components.add(component);
            return this;
        }

        /**
         * Remove a content component from this section.
         *
         * @param component the content component to remove
         * @return this builder, useful for chaining
         */
        public Builder removeContentComponent(SectionContentComponent<?> component) {
            this.components.remove(component);
            return this;
        }

        /**
         * Set if this section is disabled or not. Default is {@code false}.
         * @param disabled if this section should be disabled
         * @return this builder, useful for chaining
         */
        @NotNull
        public Builder setDisabled(boolean disabled) {
            this.disabled = disabled;
            return this;
        }

        /**
         * Creates the section.
         * @return a new section
         */
        public DiscordSection build() {
            return new DiscordSection(
                accessory,
                components,
                disabled
            );
        }
    }
}
