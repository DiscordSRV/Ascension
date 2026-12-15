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
import net.dv8tion.jda.api.components.mediagallery.MediaGallery;
import org.jetbrains.annotations.CheckReturnValue;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A Discord media gallery.
 */
public class DiscordMediaGallery implements MessageComponent<MediaGallery> {

    /**
     * Creates a new DiscordMediaGallery builder.
     *
     * @return a new media gallery builder
     */
    @NotNull
    public static Builder builder() {
        return new Builder(Collections.emptyList());
    }

    /**
     * Creates a new DiscordMediaGallery builder.
     *
     * @return a new media gallery builder
     */
    @NotNull
    public static Builder builder(List<DiscordMediaGalleryItem> items) {
        return new Builder(items);
    }

    private final List<DiscordMediaGalleryItem> items;

    private DiscordMediaGallery(List<DiscordMediaGalleryItem> items) {
        this.items = items;
    }

    public List<DiscordMediaGalleryItem> getItems() {
        return items;
    }

    @Override
    @NotNull
    public DiscordMediaGallery format(@NotNull ComponentFormatter formatter) {
        Builder galleryBuilder = builder();
        for (DiscordMediaGalleryItem item : items) {
            galleryBuilder = galleryBuilder.addItem(item.format(formatter));
        }
        return galleryBuilder.build();
    }

    @Override
    public MediaGallery asJDA() {
        return MediaGallery.of(items.stream().map(DiscordMediaGalleryItem::asJDA).collect(Collectors.toSet()));
    }

    @CheckReturnValue
    public static class Builder {

        private List<DiscordMediaGalleryItem> items;

        public Builder(List<DiscordMediaGalleryItem> items) {
            this.items = new ArrayList<>(items);
        }

        /**
         * Set the items for this media gallery.
         *
         * @param items the items to set
         * @return this builder, useful for chaining
         */
        public Builder setItems(List<DiscordMediaGalleryItem> items) {
            this.items = new ArrayList<>(items);
            return this;
        }

        /**
         * Add an item to this media gallery.
         *
         * @param item the item to add
         * @return this builder, useful for chaining
         */
        public Builder addItem(DiscordMediaGalleryItem item) {
            this.items.add(item);
            return this;
        }

        /**
         * Remove an item from this media gallery.
         *
         * @param item the item to remove
         * @return this builder, useful for chaining
         */
        public Builder removeItem(DiscordMediaGalleryItem item) {
            this.items.remove(item);
            return this;
        }

        /**
         * Creates the media gallery.
         * @return a new media gallery
         */
        public DiscordMediaGallery build() {
            return new DiscordMediaGallery(items);
        }
    }
}
