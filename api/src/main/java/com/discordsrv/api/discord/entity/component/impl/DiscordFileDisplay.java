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

import com.discordsrv.api.discord.entity.component.api.MessageComponent;
import net.dv8tion.jda.api.components.filedisplay.FileDisplay;
import net.dv8tion.jda.api.utils.FileUpload;
import org.jetbrains.annotations.CheckReturnValue;
import org.jetbrains.annotations.NotNull;

/**
 * A Discord file display.
 */
public class DiscordFileDisplay implements MessageComponent<FileDisplay> {

    /**
     * Creates a new FileDisplay builder.
     *
     * @return a new file display builder
     */
    @NotNull
    public static Builder builder(FileUpload fileUpload) {
        return new Builder(fileUpload);
    }

    private final FileUpload fileUpload;
    private final boolean isSpoiler;

    private DiscordFileDisplay(FileUpload fileUpload) {
        this.fileUpload = fileUpload;
        this.isSpoiler = false;
    }

    private DiscordFileDisplay(FileUpload fileUpload, boolean isSpoiler) {
        this.fileUpload = fileUpload;
        this.isSpoiler = isSpoiler;
    }

    public FileUpload getFileUpload() {
        return fileUpload;
    }

    public boolean isSpoiler() {
        return isSpoiler;
    }

    @Override
    public FileDisplay asJDA() {
        return FileDisplay.fromFile(fileUpload);
    }

    @CheckReturnValue
    public static class Builder {

        private FileUpload fileUpload;
        private boolean isSpoiler;

        public Builder(FileUpload fileUpload) {
            this.fileUpload = fileUpload;
            this.isSpoiler = false;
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
        public DiscordFileDisplay build() {
            return new DiscordFileDisplay(fileUpload, isSpoiler);
        }
    }
}
