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

package com.discordsrv.api.discord.entity.message;

import com.discordsrv.api.color.Color;
import com.discordsrv.api.discord.entity.component.api.ComponentFormatter;
import com.discordsrv.api.placeholder.format.PlainPlaceholderFormat;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A Discord embed.
 */
public class DiscordMessageEmbed {

    /**
     * Create a new builder for {@link DiscordMessageEmbed}s.
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    private final Color color;
    private final String unformattedColor;
    private final String authorName, authorUrl, authorImageUrl;
    private final String title, titleUrl;
    private final String description;
    private final List<Field> fields;
    private final String thumbnailUrl;
    private final String imageUrl;
    private final OffsetDateTime timestamp;
    private final String unformattedTimestamp;
    private final String footer, footerImageUrl;

    public DiscordMessageEmbed(MessageEmbed embed) {
        MessageEmbed.AuthorInfo author = embed.getAuthor();
        MessageEmbed.Thumbnail thumbnail = embed.getThumbnail();
        MessageEmbed.ImageInfo image = embed.getImage();
        MessageEmbed.Footer footer = embed.getFooter();

        List<Field> fields = new ArrayList<>();
        for (MessageEmbed.Field field : embed.getFields()) {
            fields.add(new Field(field.getName(), field.getValue(), field.isInline()));
        }

        this.color = new Color(embed.getColorRaw());
        this.unformattedColor = String.valueOf(embed.getColorRaw());
        this.authorName = author != null ? author.getName(): null;
        this.authorUrl = author != null ? author.getUrl() : null;
        this.authorImageUrl = author != null ? author.getIconUrl() : null;
        this.title = embed.getTitle();
        this.titleUrl = embed.getUrl();
        this.description = embed.getDescription();
        this.fields = fields;
        this.thumbnailUrl = thumbnail != null ? thumbnail.getUrl() : null;
        this.imageUrl = image != null ? image.getUrl() : null;
        this.timestamp = embed.getTimestamp();
        this.unformattedTimestamp = embed.getTimestamp() != null ? embed.getTimestamp().toString() : null;
        this.footer = footer != null ? footer.getText() : null;
        this.footerImageUrl = footer != null ? footer.getIconUrl() : null;
    }

    public DiscordMessageEmbed(Color color, String unformattedColor, String authorName, String authorUrl, String authorAvatarUrl, String title,
                               String titleUrl, String description, List<Field> fields, String thumbnailUrl,
                               String imageUrl, OffsetDateTime timestamp, String unformattedTimestamp, String footer, String footerImageUrl) {
        this.color = color;
        this.unformattedColor = unformattedColor;
        this.authorName = authorName;
        this.authorUrl = authorUrl;
        this.authorImageUrl = authorAvatarUrl;
        this.title = title;
        this.titleUrl = titleUrl;
        this.description = description;
        this.fields = fields;
        this.thumbnailUrl = thumbnailUrl;
        this.imageUrl = imageUrl;
        this.timestamp = timestamp;
        this.unformattedTimestamp = unformattedTimestamp;
        this.footer = footer;
        this.footerImageUrl = footerImageUrl;
    }

    @Nullable
    public Color getColor() {
        return color;
    }

    @Nullable
    public String getUnformattedColor() {
        return unformattedColor;
    }

    @Nullable
    public String getAuthorName() {
        return authorName;
    }

    @Nullable
    public String getAuthorUrl() {
        return authorUrl;
    }

    @Nullable
    public String getAuthorImageUrl() {
        return authorImageUrl;
    }

    @Nullable
    public String getTitle() {
        return title;
    }

    @Nullable
    public String getTitleUrl() {
        return titleUrl;
    }

    @Nullable
    public String getDescription() {
        return description;
    }

    @NotNull
    public List<Field> getFields() {
        return fields;
    }

    @Nullable
    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    @Nullable
    public String getImageUrl() {
        return imageUrl;
    }

    @Nullable
    public OffsetDateTime getTimestamp() {
        return timestamp;
    }

    @Nullable
    public String getUnformattedTimestamp() {
        return unformattedTimestamp;
    }

    @Nullable
    public String getFooter() {
        return footer;
    }

    @Nullable
    public String getFooterImageUrl() {
        return footerImageUrl;
    }

    @NotNull
    public Builder toBuilder() {
        return new Builder(this);
    }

    @NotNull
    public DiscordMessageEmbed format(@NotNull ComponentFormatter formatter) {
        Builder embedBuilder = toBuilder();

        Color color = embedBuilder.getColor();
        String formattedColorHex = formatter.formatPlain(embedBuilder.getUnformattedColor());
        try {
            color = new Color(formattedColorHex);
        } catch (Throwable ignored) {}
        embedBuilder.setColor(color);

        embedBuilder.setAuthor(
                cutToLength(
                        formatter.formatPlain(embedBuilder.getAuthorName()),
                        MessageEmbed.AUTHOR_MAX_LENGTH
                ),
                formatter.formatUrl(embedBuilder.getAuthorUrl()),
                formatter.formatUrl(embedBuilder.getAuthorImageUrl())
        );

        embedBuilder.setTitle(
                cutToLength(
                        formatter.formatPlain(embedBuilder.getTitle()),
                        MessageEmbed.TITLE_MAX_LENGTH
                ),
                formatter.formatUrl(embedBuilder.getTitleUrl())
        );

        embedBuilder.setThumbnailUrl(formatter.formatUrl(embedBuilder.getThumbnailUrl()));
        embedBuilder.setImageUrl(formatter.formatUrl(embedBuilder.getImageUrl()));

        embedBuilder.setFooter(
                cutToLength(
                        formatter.formatPlain(embedBuilder.getFooter()),
                        MessageEmbed.TEXT_MAX_LENGTH
                ),
                formatter.formatPlain(embedBuilder.getFooterImageUrl())
        );

        embedBuilder.setTimestamp(
                parseTimestamp(formatter.formatPlain(embedBuilder.getUnformattedTimestamp()))
        );

        PlainPlaceholderFormat.with(PlainPlaceholderFormat.Formatting.DISCORD_MARKDOWN, () -> embedBuilder.setDescription(
                cutToLength(
                        formatter.formatMarkdown(embedBuilder.getDescription()),
                        MessageEmbed.DESCRIPTION_MAX_LENGTH
                )
        ));

        List<Field> currentFields = new ArrayList<>(embedBuilder.getFields());
        embedBuilder.getFields().clear();

        PlainPlaceholderFormat.with(PlainPlaceholderFormat.Formatting.DISCORD_MARKDOWN, () -> {
            for (Field field : currentFields) {
                Field formattedField = field.format(formatter);
                embedBuilder.addField(formattedField.getTitle(), formattedField.getValue(), formattedField.isInline());
            }
        });

        return embedBuilder.build();
    }

    private static String cutToLength(String input, int maxLength) {
        if (input == null) {
            return null;
        }
        return input.length() > maxLength ? input.substring(0, maxLength) : input;
    }

    private static OffsetDateTime parseTimestamp(String timestamp) {
        try {
            return OffsetDateTime.parse(timestamp);
        } catch (Throwable ignored) {
            try {
                return ZonedDateTime.parse(timestamp).toOffsetDateTime();
            } catch (Throwable ignoredAgain) {
                return null;
            }
        }
    }

    @NotNull
    public MessageEmbed toJDA() {
        checkUrl(authorUrl);
        checkUrl(authorImageUrl);
        checkUrl(titleUrl);
        checkUrl(thumbnailUrl);
        checkUrl(imageUrl);

        EmbedBuilder embedBuilder = new EmbedBuilder();
        if (color != null) {
            embedBuilder.setColor(color.rgb());
        }
        embedBuilder.setAuthor(authorName, authorUrl, authorImageUrl);
        embedBuilder.setTitle(title, titleUrl);
        embedBuilder.setDescription(description);
        for (Field field : fields) {
            embedBuilder.addField(new MessageEmbed.Field(field.getTitle(), field.getValue(), field.isInline(), false));
        }
        embedBuilder.setThumbnail(thumbnailUrl);
        embedBuilder.setImage(imageUrl);
        embedBuilder.setTimestamp(timestamp);
        embedBuilder.setFooter(footer, footerImageUrl);
        return embedBuilder.build();
    }

    private void checkUrl(String url) {
        if (url == null) {
            return;
        }
        if (!EmbedBuilder.URL_PATTERN.matcher(url).matches() || url.length() > MessageEmbed.URL_MAX_LENGTH) {
            throw new IllegalArgumentException("Invalid url: " + url);
        }
    }

    public static class Field {

        private final String title;
        private final String value;
        private final boolean inline;

        public Field(@Nullable CharSequence title, @Nullable CharSequence value, boolean inline) {
            this.title = title != null ? title.toString() : null;
            this.value = value != null ? value.toString() : null;
            this.inline = inline;
        }

        @NotNull
        public String getTitle() {
            return title;
        }

        @NotNull
        public String getValue() {
            return value;
        }

        public boolean isInline() {
            return inline;
        }

        @NotNull
        public Field format(@NotNull ComponentFormatter formatter) {
            return new Field(
                    cutToLength(formatter.formatPlain(title), MessageEmbed.TITLE_MAX_LENGTH),
                    cutToLength(formatter.formatPlain(value), MessageEmbed.VALUE_MAX_LENGTH),
                    inline
            );
        }
    }

    @SuppressWarnings({"UnusedReturnValue", "unused"}) // API
    public static class Builder {

        private Color color;
        private String unformattedColor;
        private String authorName, authorUrl, authorImageUrl;
        private String title, titleUrl;
        private String description;
        private final List<Field> fields;
        private String thumbnailUrl;
        private String imageUrl;
        private OffsetDateTime timestamp;
        private String unformattedTimestamp;
        private String footer, footerImageUrl;

        protected Builder() {
            this.fields = new ArrayList<>();
        }

        protected Builder(Color color, String unformattedColor, String authorName, String authorUrl, String authorImageUrl, String title,
                       String titleUrl, String description, List<Field> fields, String thumbnailUrl, String imageUrl,
                       OffsetDateTime timestamp, String unformattedTimestamp, String footer, String footerImageUrl) {
            this.color = color;
            this.unformattedColor = unformattedColor;
            this.authorName = authorName;
            this.authorUrl = authorUrl;
            this.authorImageUrl = authorImageUrl;
            this.title = title;
            this.titleUrl = titleUrl;
            this.description = description;
            this.fields = new ArrayList<>(fields);
            this.thumbnailUrl = thumbnailUrl;
            this.imageUrl = imageUrl;
            this.timestamp = timestamp;
            this.unformattedTimestamp = unformattedTimestamp;
            this.footer = footer;
            this.footerImageUrl = footerImageUrl;
        }

        protected Builder(DiscordMessageEmbed embed) {
            this.color = embed.getColor();
            this.unformattedColor = embed.getUnformattedColor();
            this.authorName = embed.getAuthorName();
            this.authorUrl = embed.getAuthorUrl();
            this.authorImageUrl = embed.getAuthorImageUrl();
            this.title = embed.getTitle();
            this.titleUrl = embed.getTitleUrl();
            this.description = embed.getDescription();
            this.fields = new ArrayList<>(embed.getFields());
            this.thumbnailUrl = embed.getThumbnailUrl();
            this.imageUrl = embed.getImageUrl();
            this.timestamp = embed.getTimestamp();
            this.unformattedTimestamp = embed.getUnformattedTimestamp();
            this.footer = embed.getFooter();
            this.footerImageUrl = embed.getFooterImageUrl();
        }

        @Nullable
        public Color getColor() {
            return color;
        }

        @NotNull
        public Builder setColor(@Nullable Color color) {
            this.color = color;
            return this;
        }

        @NotNull
        public Builder setColor(int rgb) {
            return setColor(new Color(rgb));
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
        public Builder setAuthor(@Nullable CharSequence authorName, @Nullable CharSequence authorUrl) {
            return setAuthor(authorName, authorUrl, null);
        }

        @NotNull
        public Builder setAuthor(@Nullable CharSequence authorName, @Nullable CharSequence authorUrl, @Nullable CharSequence authorImageUrl) {
            this.authorName = authorName != null ? authorName.toString() : null;
            this.authorUrl = authorUrl != null ? authorUrl.toString() : null;
            this.authorImageUrl = authorImageUrl != null ? authorImageUrl.toString() : null;
            return this;
        }

        @Nullable
        public String getAuthorName() {
            return authorName;
        }

        @NotNull
        public Builder setAuthorName(@Nullable CharSequence authorName) {
            this.authorName = authorName != null ? authorName.toString() : null;
            return this;
        }

        @Nullable
        public String getAuthorUrl() {
            return authorUrl;
        }

        @NotNull
        public Builder setAuthorUrl(@Nullable CharSequence authorUrl) {
            this.authorUrl = authorUrl != null ? authorUrl.toString() : null;
            return this;
        }

        @Nullable
        public String getAuthorImageUrl() {
            return authorImageUrl;
        }

        @NotNull
        public Builder setAuthorImageUrl(@Nullable CharSequence authorImageUrl) {
            this.authorImageUrl = authorImageUrl != null ? authorImageUrl.toString() : null;
            return this;
        }

        @NotNull
        public Builder setTitle(@Nullable CharSequence title, @Nullable CharSequence titleUrl) {
            this.title = title != null ? title.toString() : null;
            this.titleUrl = titleUrl != null ? titleUrl.toString() : null;
            return this;
        }

        @Nullable
        public String getTitle() {
            return title;
        }

        @NotNull
        public Builder setTitle(@Nullable CharSequence title) {
            this.title = title != null ? title.toString() : null;
            return this;
        }

        @Nullable
        public String getTitleUrl() {
            return titleUrl;
        }

        @NotNull
        public Builder setTitleUrl(@Nullable CharSequence titleUrl) {
            this.titleUrl = titleUrl != null ? titleUrl.toString() : null;
            return this;
        }

        @Nullable
        public String getDescription() {
            return description;
        }

        @NotNull
        public Builder setDescription(@Nullable CharSequence description) {
            this.description = description != null ? description.toString() : null;
            return this;
        }

        @NotNull
        public List<Field> getFields() {
            return fields;
        }

        @NotNull
        public Builder addField(@NotNull CharSequence title, @NotNull CharSequence value, boolean inline) {
            return addField(new Field(title, value, inline));
        }

        @NotNull
        public Builder addField(@NotNull Field field) {
            this.fields.add(field);
            return this;
        }

        @NotNull
        public Builder removeField(@NotNull Field field) {
            this.fields.remove(field);
            return this;
        }

        @Nullable
        public String getThumbnailUrl() {
            return thumbnailUrl;
        }

        @NotNull
        public Builder setThumbnailUrl(@Nullable CharSequence thumbnailUrl) {
            this.thumbnailUrl = thumbnailUrl != null ? thumbnailUrl.toString() : null;
            return this;
        }

        @Nullable
        public String getImageUrl() {
            return imageUrl;
        }

        @NotNull
        public Builder setImageUrl(@Nullable CharSequence imageUrl) {
            this.imageUrl = imageUrl != null ? imageUrl.toString() : null;
            return this;
        }

        @Nullable
        public OffsetDateTime getTimestamp() {
            return timestamp;
        }

        @NotNull
        public Builder setTimestamp(@Nullable OffsetDateTime timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        @Nullable
        public String getUnformattedTimestamp() {
            return unformattedTimestamp;
        }

        @NotNull
        public Builder setUnformattedTimestamp(String unformattedTimestamp) {
            this.unformattedTimestamp = unformattedTimestamp;
            return this;
        }

        @NotNull
        public Builder setFooter(@Nullable CharSequence footer, @Nullable CharSequence footerImageUrl) {
            this.footer = footer != null ? footer.toString() : null;
            this.footerImageUrl = footerImageUrl != null && footerImageUrl.length() != 0 ? footerImageUrl.toString() : null;
            return this;
        }

        @Nullable
        public String getFooter() {
            return footer;
        }

        @NotNull
        public Builder setFooter(@Nullable CharSequence footer) {
            this.footer = footer != null ? footer.toString() : null;
            return this;
        }

        @Nullable
        public String getFooterImageUrl() {
            return footerImageUrl;
        }

        @NotNull
        public Builder setFooterImageUrl(@Nullable CharSequence footerImageUrl) {
            this.footerImageUrl = footerImageUrl != null ? footerImageUrl.toString() : null;
            return this;
        }

        @NotNull
        public DiscordMessageEmbed build() {
            return new DiscordMessageEmbed(color, unformattedColor, authorName, authorUrl, authorImageUrl, title, titleUrl, description,
                    fields, thumbnailUrl, imageUrl, timestamp, unformattedTimestamp, footer, footerImageUrl);
        }

        @SuppressWarnings("MethodDoesntCallSuperMethod")
        @Override
        @NotNull
        public Builder clone() {
            return new Builder(color, unformattedColor, authorName, authorUrl, authorImageUrl, title, titleUrl, description,
                    fields, thumbnailUrl, imageUrl, timestamp, unformattedTimestamp, footer, footerImageUrl);
        }
    }
}
