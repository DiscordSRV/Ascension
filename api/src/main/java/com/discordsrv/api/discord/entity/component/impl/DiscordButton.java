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
import com.discordsrv.api.discord.entity.component.ComponentIdentifier;
import com.discordsrv.api.discord.entity.component.api.ActionRowComponent;
import com.discordsrv.api.discord.entity.component.api.ComponentFormatter;
import com.discordsrv.api.discord.entity.component.api.SectionAccessoryComponent;
import com.discordsrv.api.discord.entity.guild.DiscordCustomEmoji;
import com.discordsrv.api.events.discord.interaction.component.DiscordButtonInteractionEvent;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.buttons.ButtonStyle;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.entities.emoji.UnicodeEmoji;
import org.jetbrains.annotations.CheckReturnValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A Discord button.
 * @see #builder(ComponentIdentifier, Style)
 * @see #customIdBuilder(String, Style)
 * @see #urlBuilder(String)
 * @see DiscordButtonInteractionEvent
 */
public class DiscordButton implements ActionRowComponent<Button>, SectionAccessoryComponent<Button> {

    /**
     * The maximum length of a button id, as defined by Discord.
     */
    public static final int ID_MAX_LENGTH = Button.ID_MAX_LENGTH;

    /**
     * Creates a new Button builder.
     *
     * @param id a unique identifier for this interaction, used to check if a given event was for this interaction
     * @param style the style of the button
     * @return a new button builder
     */
    @NotNull
    public static Builder builder(@NotNull ComponentIdentifier id, @NotNull DiscordButton.Style style) {
        return new Builder(id.getDiscordIdentifier(), style);
    }

    /**
     * Creates a new Button builder with a custom id, which is not required to be a {@link ComponentIdentifier}.
     * The id is formatted with placeholders when the message is formatted.
     *
     * <p>DiscordSRV will only fire a {@link DiscordButtonInteractionEvent} for ids that were created from a
     * {@link ComponentIdentifier}, this is meant for integrating with other bots running on the same token.</p>
     *
     * @param customId the custom id of this button (1-{@value #ID_MAX_LENGTH} characters)
     * @param style the style of the button, may not be {@link Style#LINK} (see {@link #urlBuilder(String)})
     * @return a new button builder
     * @throws IllegalArgumentException if the id is empty or too long, or if the style is {@link Style#LINK}
     */
    @NotNull
    public static Builder customIdBuilder(@NotNull String customId, @NotNull DiscordButton.Style style) {
        if (style == Style.LINK) {
            throw new IllegalArgumentException("Link buttons don't have an id");
        }
        if (!isValidId(customId)) {
            throw new IllegalArgumentException("The id must be 1-" + ID_MAX_LENGTH + " characters long");
        }
        return new Builder(customId, style);
    }

    private static boolean isValidId(String id) {
        return id != null && !id.isEmpty() && id.length() <= ID_MAX_LENGTH;
    }

    /**
     * Creates a new Link button builder.
     *
     * @param url the link the button leads to
     * @return a new button builder
     */
    @NotNull
    public static Builder urlBuilder(@NotNull String url) {
        return new Builder(null, Style.LINK).setUrl(url);
    }

    private final Style buttonStyle;
    private final String idOrUrl;
    private final String label;
    private final Emoji emoji;
    private final boolean disabled;

    private DiscordButton(
            String id,
            Style buttonStyle,
            String url,
            String label,
            Emoji emoji,
            boolean disabled
    ) {
        this.buttonStyle = buttonStyle;
        this.idOrUrl = buttonStyle == Style.LINK ? url : id;
        this.label = label;
        this.emoji = emoji;
        this.disabled = disabled;
    }

    @NotNull
    public Style getButtonStyle() {
        return buttonStyle;
    }

    @Nullable
    public String getId() {
        return buttonStyle != Style.LINK ? idOrUrl : null;
    }

    @Nullable
    public String getUrl() {
        return buttonStyle == Style.LINK ? idOrUrl : null;
    }

    @NotNull
    public String getLabel() {
        return label;
    }

    @Nullable
    public Emoji getJDAEmoji() {
        return emoji;
    }

    public boolean isDisabled() {
        return disabled;
    }

    @Override
    @NotNull
    public DiscordButton format(@NotNull ComponentFormatter formatter) {
        Builder buttonBuilder;
        if (buttonStyle == Style.LINK) {
            String formattedUrl = formatter.formatPlain(getUrl());
            if (formattedUrl == null) {
                return this;
            }
            buttonBuilder = urlBuilder(formattedUrl);
        } else {
            String id = getId();
            if (id == null) {
                return this;
            }

            // Fall back to the unformatted id if formatting results in an empty or too long id
            String formattedId = formatter.formatPlain(id);
            buttonBuilder = customIdBuilder(isValidId(formattedId) ? formattedId : id, buttonStyle);
        }

        buttonBuilder = buttonBuilder.setLabel(formatter.formatPlain(label))
                .setDisabled(disabled);
        if (emoji instanceof UnicodeEmoji) {
            buttonBuilder = buttonBuilder.setEmoji(emoji.getName());
        }
        return buttonBuilder.build();
    }

    @Override
    public Button asJDA() {
        return Button.of(
                buttonStyle.asJDA(),
                idOrUrl,
                label,
                emoji
        ).withDisabled(disabled);
    }

    @CheckReturnValue
    public static class Builder {

        private final String id;
        private final Style style;
        private String url;
        private String label;
        private Emoji emoji;
        private boolean disabled;

        private Builder(String id, Style style) {
            this.id = id;
            this.style = style;
        }

        /**
         * Sets the url for this button, only works if the style is {@link Style#LINK}.
         *
         * @param url the url for this button
         * @return this builder, useful for chaining
         */
        @NotNull
        public Builder setUrl(@NotNull String url) {
            if (style != Style.LINK) {
                throw new IllegalStateException("Style must be LINK to set a url");
            }
            this.url = url;
            return this;
        }

        /**
         * Sets the text shown on this button.
         * @param label the text
         * @return this builder, useful for chaining
         */
        @NotNull
        public Builder setLabel(String label) {
            this.label = label;
            return this;
        }

        /**
         * Sets the emoji to show on this button.
         * @param unicodeEmoji the unicode code point for the emoji
         * @return this builder, useful for chaining
         */
        @NotNull
        public Builder setEmoji(String unicodeEmoji) {
            this.emoji = Emoji.fromUnicode(unicodeEmoji);
            return this;
        }

        /**
         * Sets the emoji to show on this button.
         * @param emote the Discord server/guild emote
         * @return this builder, useful for chaining
         */
        @NotNull
        public Builder setEmoji(DiscordCustomEmoji emote) {
            this.emoji = Emoji.fromCustom(emote.asJDA());
            return this;
        }

        /**
         * Set if this button is disabled or not. Default is {@code false}.
         * @param disabled if this button should be disabled
         * @return this builder, useful for chaining
         */
        @NotNull
        public Builder setDisabled(boolean disabled) {
            this.disabled = disabled;
            return this;
        }

        /**
         * Creates the button.
         * @return a new button
         */
        public DiscordButton build() {
            if (style == null) {
                throw new IllegalStateException("No style set");
            }
            return new DiscordButton(
                    id,
                    style,
                    style == Style.LINK ? url : UUID.randomUUID().toString(),
                    label,
                    emoji,
                    disabled
            );
        }
    }

    public enum Style implements JDAEntity<ButtonStyle> {
        PRIMARY(ButtonStyle.PRIMARY),
        SECONDARY(ButtonStyle.SECONDARY),
        SUCCESS(ButtonStyle.SUCCESS),
        DANGER(ButtonStyle.DANGER),
        LINK(ButtonStyle.LINK);

        private final ButtonStyle style;

        Style(ButtonStyle style) {
            this.style = style;
        }

        @Override
        public ButtonStyle asJDA() {
            return style;
        }
    }
}
