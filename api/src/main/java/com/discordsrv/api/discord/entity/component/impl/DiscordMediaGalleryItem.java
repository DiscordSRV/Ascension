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
import com.discordsrv.api.discord.entity.component.api.ComponentFormatter;
import net.dv8tion.jda.api.components.mediagallery.MediaGalleryItem;
import net.dv8tion.jda.api.utils.FileUpload;
import org.jetbrains.annotations.CheckReturnValue;
import org.jetbrains.annotations.NotNull;

/**
 * A Discord media gallery item.
 */
public class DiscordMediaGalleryItem implements JDAEntity<MediaGalleryItem> {

    /**
     * Creates a new MediaGalleryItem builder.
     *
     * @return a new media gallery item builder
     */
    @NotNull
    public static Builder builder(FileUpload fileUpload) {
        return new Builder(fileUpload);
    }

    /**
     * Creates a new MediaGalleryItem builder.
     *
     * @return a new media gallery item builder
     */
    @NotNull
    public static Builder builder(String fileUrl) {
        return new Builder(fileUrl);
    }

    private final String fileUrl;
    private final FileUpload fileUpload;
    private final boolean isSpoiler;

    private DiscordMediaGalleryItem(FileUpload fileUpload) {
        this.fileUrl = null;
        this.fileUpload = fileUpload;
        this.isSpoiler = false;
    }

    private DiscordMediaGalleryItem(String fileUrl) {
        this.fileUrl = fileUrl;
        this.fileUpload = null;
        this.isSpoiler = false;
    }

    private DiscordMediaGalleryItem(String fileUrl, FileUpload fileUpload, boolean isSpoiler) {
        this.fileUpload = fileUpload;
        this.fileUrl = fileUrl;
        this.isSpoiler = isSpoiler;
    }

    public boolean isSpoiler() {
        return isSpoiler;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public FileUpload getFileUpload() {
        return fileUpload;
    }

    @NotNull
    public DiscordMediaGalleryItem format(@NotNull ComponentFormatter formatter) {
        if (fileUrl == null) {
            return this;
        }
        return builder(formatter.formatPlain(fileUrl))
                .setSpoiler(isSpoiler)
                .build();
    }

    @Override
    public MediaGalleryItem asJDA() {
        if (fileUpload != null) {
            return MediaGalleryItem.fromFile(fileUpload);
        } else if (fileUrl != null) {
            return MediaGalleryItem.fromUrl(fileUrl);
        } else {
            throw new IllegalStateException("No file upload or URL available");
        }
    }

    public boolean isEmpty() {
        return fileUpload == null && (fileUrl == null || fileUrl.isEmpty());
    }

    @CheckReturnValue
    public static class Builder {

        private String fileUrl;
        private FileUpload fileUpload;
        private boolean isSpoiler;

        public Builder(FileUpload fileUpload) {
            this.fileUpload = fileUpload;
            this.isSpoiler = false;
        }

        public Builder(String fileUrl) {
            this.fileUrl = fileUrl;
            this.isSpoiler = false;
        }

        public Builder(String fileUrl, FileUpload fileUpload, boolean isSpoiler) {
            this.fileUrl = fileUrl;
            this.fileUpload = fileUpload;
            this.isSpoiler = isSpoiler;
        }

        /**
         * Set the file upload for this file display.
         *
         * @param fileUpload the file upload to set
         * @return this builder, useful for chaining
         */
        public Builder setFileUpload(FileUpload fileUpload) {
            this.fileUpload = fileUpload;
            return this;
        }

        /**
         * Set the file URL for this media gallery item.
         *
         * @param fileUrl the file URL to set
         * @return this builder, useful for chaining
         */
        public Builder setFileUrl(String fileUrl) {
            this.fileUrl = fileUrl;
            return this;
        }

        /**
         * Set whether this file display is a spoiler.
         *
         * @param isSpoiler whether this file display is a spoiler
         * @return this builder, useful for chaining
         */
        public Builder setSpoiler(boolean isSpoiler) {
            this.isSpoiler = isSpoiler;
            return this;
        }

        /**
         * Creates the file display.
         * @return a new file display
         */
        public DiscordMediaGalleryItem build() {
            return new DiscordMediaGalleryItem(fileUrl, fileUpload, isSpoiler);
        }
    }
}
