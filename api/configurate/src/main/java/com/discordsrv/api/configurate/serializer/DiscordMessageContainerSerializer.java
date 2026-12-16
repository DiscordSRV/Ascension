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

package com.discordsrv.api.configurate.serializer;

import com.discordsrv.api.color.Color;
import com.discordsrv.api.discord.entity.component.api.MessageComponent;
import com.discordsrv.api.discord.entity.component.api.SectionAccessoryComponent;
import com.discordsrv.api.discord.entity.component.api.SectionContentComponent;
import com.discordsrv.api.discord.entity.component.impl.*;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;
import org.spongepowered.configurate.serialize.TypeSerializer;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Configurate serializer for Discord V2 containers and their supported child components. */
public class DiscordMessageContainerSerializer implements TypeSerializer<DiscordMessageContainer> {

    @Override
    public DiscordMessageContainer deserialize(Type type, ConfigurationNode node) throws SerializationException {
        Object raw = node.raw();
        if (raw instanceof DiscordMessageContainer) {
            return (DiscordMessageContainer) raw;
        }

        List<MessageComponent<?>> components = new ArrayList<>();
        for (ConfigurationNode componentNode : node.node("components").childrenList()) {
            String componentType = componentNode.node("type").getString();
            if ("text-display".equalsIgnoreCase(componentType)) {
                components.add(componentNode.get(DiscordTextDisplay.class));
            } else if ("media-gallery".equalsIgnoreCase(componentType)) {
                components.add(componentNode.get(DiscordMediaGallery.class));
            } else if ("separator".equalsIgnoreCase(componentType)) {
                components.add(componentNode.get(DiscordSeparator.class));
            } else if ("section".equalsIgnoreCase(componentType)) {
                components.add(componentNode.get(DiscordSection.class));
            } else {
                throw new SerializationException("Unsupported Discord container component type: " + componentType);
            }
        }

        DiscordMessageContainer.Builder builder = DiscordMessageContainer.builder()
                .setUniqueId(node.node("unique-id").getInt(-1))
                .setSpoiler(node.node("spoiler").getBoolean(false))
                .setDisabled(node.node("disabled").getBoolean(false))
                .setComponents(components);
        Color color = node.node("color").get(Color.class);
        if (color != null) {
            builder.setColor(color);
        }
        return builder.build();
    }

    @Override
    public void serialize(Type type, @Nullable DiscordMessageContainer container, ConfigurationNode node) throws SerializationException {
        if (container == null) {
            node.set(null);
            return;
        }
        node.node("unique-id").set(container.getUniqueId());
        node.node("spoiler").set(container.isSpoiler());
        node.node("disabled").set(container.isDisabled());
        node.node("color").set(container.getColor());

        ConfigurationNode componentsNode = node.node("components");
        componentsNode.raw(new ArrayList<>());
        for (MessageComponent<?> component : container.getComponents()) {
            ConfigurationNode componentNode = componentsNode.appendListNode();
            if (component instanceof DiscordTextDisplay) {
                componentNode.set(DiscordTextDisplay.class, (DiscordTextDisplay) component);
            } else if (component instanceof DiscordMediaGallery) {
                componentNode.set(DiscordMediaGallery.class, (DiscordMediaGallery) component);
            } else if (component instanceof DiscordSeparator) {
                componentNode.set(DiscordSeparator.class, (DiscordSeparator) component);
            } else if (component instanceof DiscordSection) {
                componentNode.set(DiscordSection.class, (DiscordSection) component);
            } else {
                throw new SerializationException("Unsupported Discord container component: " + component.getClass().getName());
            }
        }
    }

    public static class TextDisplaySerializer implements TypeSerializer<DiscordTextDisplay> {

        @Override
        public DiscordTextDisplay deserialize(Type type, ConfigurationNode node) {
            Object raw = node.raw();
            if (raw instanceof DiscordTextDisplay) {
                return (DiscordTextDisplay) raw;
            }
            return DiscordTextDisplay.builder(node.node("content").getString("")).build();
        }

        @Override
        public void serialize(Type type, @Nullable DiscordTextDisplay component, ConfigurationNode node) throws SerializationException {
            if (component == null) {
                node.set(null);
                return;
            }
            node.node("type").set("text-display");
            node.node("content").set(component.getContent());
        }
    }

    public static class MediaGallerySerializer implements TypeSerializer<DiscordMediaGallery> {

        @Override
        public DiscordMediaGallery deserialize(Type type, ConfigurationNode node) {
            Object raw = node.raw();
            if (raw instanceof DiscordMediaGallery) {
                return (DiscordMediaGallery) raw;
            }
            DiscordMediaGallery.Builder gallery = DiscordMediaGallery.builder();
            for (ConfigurationNode itemNode : node.node("urls").childrenList()) {
                gallery = gallery.addItem(DiscordMediaGalleryItem.builder(itemNode.getString()).build());
            }
            return gallery.build();
        }

        @Override
        public void serialize(Type type, @Nullable DiscordMediaGallery component, ConfigurationNode node) throws SerializationException {
            if (component == null || component.getItems().isEmpty()) {
                node.set(null);
                return;
            }
            node.node("type").set("media-gallery");
            List<String> urls = new ArrayList<>();
            for (DiscordMediaGalleryItem item : component.getItems()) {
                if (item.getFileUrl() != null && !item.getFileUrl().isEmpty()) {
                    urls.add(item.getFileUrl());
                }
            }
            node.node("urls").setList(String.class, urls);
        }
    }

    public static class SeparatorSerializer implements TypeSerializer<DiscordSeparator> {

        @Override
        public DiscordSeparator deserialize(Type type, ConfigurationNode node) throws SerializationException {
            Object raw = node.raw();
            if (raw instanceof DiscordSeparator) {
                return (DiscordSeparator) raw;
            }
            DiscordSeparator.Spacing spacing;
            try {
                spacing = DiscordSeparator.Spacing.valueOf(node.node("spacing").getString("SMALL").toUpperCase());
            } catch (IllegalArgumentException exception) {
                throw new SerializationException(type, exception);
            }
            return DiscordSeparator.of(node.node("divider").getBoolean(true), spacing);
        }

        @Override
        public void serialize(Type type, @Nullable DiscordSeparator component, ConfigurationNode node) throws SerializationException {
            if (component == null) {
                node.set(null);
                return;
            }
            node.node("type").set("separator");
            node.node("divider").set(component.isDivider());
            node.node("spacing").set(component.getSpacing().name());
        }
    }

    public static class SectionSerializer implements TypeSerializer<DiscordSection> {

        @Override
        public DiscordSection deserialize(Type type, ConfigurationNode node) throws SerializationException {
            Object raw = node.raw();
            if (raw instanceof DiscordSection) {
                return (DiscordSection) raw;
            }
            ConfigurationNode accessoryNode = node.node("accessory");
            String accessoryType = accessoryNode.node("type").getString();
            SectionAccessoryComponent<?> accessory;
            if ("button".equalsIgnoreCase(accessoryType)
                    || (accessoryType == null && (!accessoryNode.node("style").virtual() || !accessoryNode.node("id").virtual()))) {
                accessory = accessoryNode.get(DiscordButton.class);
            } else if ("thumbnail".equalsIgnoreCase(accessoryType)
                    || (accessoryType == null && !accessoryNode.node("url").virtual())) {
                accessory = accessoryNode.get(DiscordThumbnail.class);
            } else {
                throw new SerializationException("Unsupported section accessory type: " + accessoryType);
            }
            List<SectionContentComponent<?>> content = new ArrayList<>();
            for (ConfigurationNode textNode : node.node("content").childrenList()) {
                content.add(DiscordTextDisplay.builder(textNode.getString("")).build());
            }
            return DiscordSection.builder(accessory, content, node.node("disabled").getBoolean(false)).build();
        }

        @Override
        public void serialize(Type type, @Nullable DiscordSection component, ConfigurationNode node) throws SerializationException {
            if (component == null) {
                node.set(null);
                return;
            }
            node.node("type").set("section");
            node.node("disabled").set(component.isDisabled());
            SectionAccessoryComponent<?> accessory = component.getAccessory();
            ConfigurationNode accessoryNode = node.node("accessory");
            if (accessory instanceof DiscordButton) {
                accessoryNode.set(DiscordButton.class, (DiscordButton) accessory);
            } else if (accessory instanceof DiscordThumbnail) {
                accessoryNode.set(DiscordThumbnail.class, (DiscordThumbnail) accessory);
            } else {
                throw new SerializationException("Unsupported section accessory: "
                        + (accessory == null ? "null" : accessory.getClass().getName()));
            }
            List<String> content = new ArrayList<>();
            for (SectionContentComponent<?> child : component.getComponents()) {
                content.add(((DiscordTextDisplay) child).getContent());
            }
            node.node("content").setList(String.class, content);
        }
    }

    public static class ButtonSerializer implements TypeSerializer<DiscordButton> {

        @Override
        public DiscordButton deserialize(Type type, ConfigurationNode node) throws SerializationException {
            Object raw = node.raw();
            if (raw instanceof DiscordButton) {
                return (DiscordButton) raw;
            }
            DiscordButton.Style style;
            try {
                style = DiscordButton.Style.valueOf(node.node("style").getString("SECONDARY").toUpperCase());
            } catch (IllegalArgumentException exception) {
                throw new SerializationException(type, exception);
            }
            String url = node.node("url").getString();
            DiscordButton.Builder builder;
            if (style == DiscordButton.Style.LINK) {
                if (url == null) {
                    throw new SerializationException(type, "Link button requires a URL");
                }
                builder = DiscordButton.urlBuilder(url);
            } else {
                String id = node.node("id").getString("");
                try {
                    builder = DiscordButton.customIdBuilder(id, style);
                } catch (IllegalArgumentException exception) {
                    throw new SerializationException(type, "Interactive button requires a valid id: " + exception.getMessage());
                }
            }
            return builder.setLabel(node.node("label").getString())
                    .setDisabled(node.node("disabled").getBoolean(false)).build();
        }

        @Override
        public void serialize(Type type, @Nullable DiscordButton button, ConfigurationNode node) throws SerializationException {
            if (button == null) {
                node.set(null);
                return;
            }
            node.node("type").set("button");
            node.node("style").set(button.getButtonStyle().name());
            node.node("label").set(button.getLabel());
            node.node("disabled").set(button.isDisabled());
            if (button.getButtonStyle() == DiscordButton.Style.LINK) {
                node.node("url").set(button.getUrl());
            } else {
                node.node("id").set(Objects.requireNonNull(button.getId()));
            }
        }
    }

    public static class ThumbnailSerializer implements TypeSerializer<DiscordThumbnail> {

        @Override
        public DiscordThumbnail deserialize(Type type, ConfigurationNode node) throws SerializationException {
            Object raw = node.raw();
            if (raw instanceof DiscordThumbnail) {
                return (DiscordThumbnail) raw;
            }
            String url = node.node("url").getString();
            if (url == null) {
                throw new SerializationException(type, "Thumbnail requires a URL");
            }
            return DiscordThumbnail.builder(url).build();
        }

        @Override
        public void serialize(Type type, @Nullable DiscordThumbnail thumbnail, ConfigurationNode node) throws SerializationException {
            if (thumbnail == null) {
                node.set(null);
                return;
            }
            if (thumbnail.getFileUrl() == null) {
                throw new SerializationException("File uploads cannot be serialized to configuration");
            }
            node.node("type").set("thumbnail");
            node.node("url").set(thumbnail.getFileUrl());
        }
    }
}
