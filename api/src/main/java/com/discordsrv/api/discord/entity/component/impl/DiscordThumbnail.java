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
import com.discordsrv.api.discord.entity.component.api.SectionAccessoryComponent;
import net.dv8tion.jda.api.components.thumbnail.Thumbnail;
import net.dv8tion.jda.api.utils.FileUpload;
import org.jetbrains.annotations.CheckReturnValue;
import org.jetbrains.annotations.NotNull;

/**
 * A Discord thumbnail.
 */
public class DiscordThumbnail implements SectionAccessoryComponent<Thumbnail> {

    /**
     * Creates a new DiscordThumbnail builder.
     *
     * @return a new thumbnail item builder
     */
    @NotNull
    public static DiscordThumbnail.Builder builder(FileUpload fileUpload) {
        return new DiscordThumbnail.Builder(fileUpload);
    }

    /**
     * Creates a new DiscordThumbnail builder.
     *
     * @return a new thumbnail item builder
     */
    @NotNull
    public static DiscordThumbnail.Builder builder(String fileUrl) {
        return new DiscordThumbnail.Builder(fileUrl);
    }

    private final String fileUrl;
    private final FileUpload fileUpload;

    private DiscordThumbnail(FileUpload fileUpload) {
        this.fileUrl = null;
        this.fileUpload = fileUpload;
    }

    private DiscordThumbnail(String fileUrl) {
        this.fileUrl = fileUrl;
        this.fileUpload = null;
    }

    public DiscordThumbnail(String fileUrl, FileUpload fileUpload) {
        this.fileUpload = fileUpload;
        this.fileUrl = fileUrl;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public FileUpload getFileUpload() {
        return fileUpload;
    }

    @Override
    @NotNull
    public DiscordThumbnail format(@NotNull ComponentFormatter formatter) {
        if (fileUrl == null) {
            return this;
        }
        String formattedUrl = formatter.formatPlain(fileUrl);
        return formattedUrl == null ? this : builder(formattedUrl).build();
    }

    @Override
    public Thumbnail asJDA() {
        if (fileUpload != null) {
            return Thumbnail.fromFile(fileUpload);
        } else if (fileUrl != null) {
            return Thumbnail.fromUrl(fileUrl);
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

        public Builder(FileUpload fileUpload) {
            this.fileUpload = fileUpload;
        }

        public Builder(String fileUrl) {
            this.fileUrl = fileUrl;
        }

        /**
         * Set the file upload for this thumbnail.
         *
         * @param fileUpload the file upload to set
         * @return this builder, useful for chaining
         */
        public DiscordThumbnail.Builder setFileUpload(FileUpload fileUpload) {
            this.fileUpload = fileUpload;
            return this;
        }

        /**
         * Set the file URL for this media gallery item.
         *
         * @param fileUrl the file URL to set
         * @return this builder, useful for chaining
         */
        public DiscordThumbnail.Builder setFileUrl(String fileUrl) {
            this.fileUrl = fileUrl;
            return this;
        }

        /**
         * Creates the thumbnail.
         * @return a new thumbnail
         */
        public DiscordThumbnail build() {
            return new DiscordThumbnail(fileUrl, fileUpload);
        }
    }
}
