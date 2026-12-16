/*
 * This file is part of DiscordSRV, licensed under the GPLv3 License
 * Copyright (c) 2016-2026 Austin "Scarsz" Shapiro, Henri "Vankka" Schubin and DiscordSRV contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.discordsrv.common.core.component.translation;

import com.discordsrv.common.DiscordSRV;
import com.discordsrv.common.core.component.ComponentFactory;
import com.discordsrv.common.core.logging.NamedLogger;
import com.discordsrv.common.util.ComponentUtil;
import com.fasterxml.jackson.databind.JsonNode;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.translation.TranslationStore;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.MessageFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class TranslationLoader {

    protected final DiscordSRV discordSRV;
    protected final NamedLogger logger;
    private TranslationStore<MessageFormat> currentTranslationStore;

    public TranslationLoader(DiscordSRV discordSRV) {
        this.discordSRV = discordSRV;
        this.logger = new NamedLogger(discordSRV, "TRANSLATION_LOADER");
    }

    public void reload() {
        try {
            TranslationStore<MessageFormat> translationStore = TranslationStore.messageFormat(Key.key("discordsrv", "user-defined"));
            translationStore.defaultLocale(ComponentFactory.TRANSLATION_LOCALE);

            Path languages = discordSRV.dataDirectory().resolve("game_languages");
            extractArchives(languages);
            moveLooseLanguageFiles(languages);
            if (Files.exists(languages)) loadFromFiles(languages, translationStore);

            // Remove our previous store
            if (currentTranslationStore != null) {
                discordSRV.componentFactory().translators().remove(currentTranslationStore);
            }

            currentTranslationStore = translationStore;
            discordSRV.componentFactory().translators().add(0, translationStore);
        } catch (Throwable t) {
            logger.error("Failed to reload languages", t);
        }
    }

    private void extractArchives(Path languages) throws IOException {
        if (!Files.isDirectory(languages)) return;
        try (var paths = Files.list(languages)) {
            for (Path archive : paths.filter(Files::isRegularFile).toList()) {
                String name = archive.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!name.endsWith(".jar") && !name.endsWith(".zip")) continue;
                logger.debug("Found language archive in game_languages: " + archive.relativize(languages));
                try {
                    int extracted = extractFromArchive(archive, languages);
                    Files.delete(archive);
                    if (extracted == 0) logger.warning("No .json or .lang files in a lang directory were found in " + archive.relativize(languages) + "; deleting the file");
                    else logger.info("Extracted " + extracted + " language files from " + archive.relativize(languages) + " and deleted the file");
                } catch (IOException exception) {
                    logger.warning("Failed to extract language files from " + archive.relativize(languages) + "; keeping the file in game_languages", exception);
                }
            }
        }
    }

    private void moveLooseLanguageFiles(Path languages) throws IOException {
        try (var paths = Files.list(languages)) {
            for (Path file : paths.filter(Files::isRegularFile).toList()) {
                String filename = file.getFileName().toString();
                int extensionIndex = filename.lastIndexOf('.');
                if (extensionIndex <= 0) continue;

                String extension = filename.substring(extensionIndex + 1);
                if (!extension.equalsIgnoreCase("json") && !extension.equalsIgnoreCase("lang")) continue;

                String localeName = filename.substring(0, extensionIndex);
                Locale locale = ComponentUtil.extractLocale(localeName);
                if (locale == null || locale.getLanguage().isEmpty()) {
                    logger.debug("Leaving language file " + filename + " in game_languages because its filename does not contain a valid locale");
                    continue;
                }

                Path localeDirectory = languages.resolve(localeName);
                Files.createDirectories(localeDirectory);
                Path destination = localeDirectory.resolve(filename);
                int suffix = 2;
                while (Files.exists(destination)) {
                    String uniqueName = filename.substring(0, extensionIndex) + "-" + suffix++ + filename.substring(extensionIndex);
                    destination = localeDirectory.resolve(uniqueName);
                }
                Files.move(file, destination, StandardCopyOption.REPLACE_EXISTING);
                logger.debug("Moved loose language file " + filename + " to " + languages.relativize(destination));
            }
        }
    }

    private int extractFromArchive(Path archive, Path languages) throws IOException {
        int extracted = 0;
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (!entry.isDirectory() && isLanguageFile(entry.getName())) {
                    try (InputStream input = zip.getInputStream(entry)) {
                        writeLanguageFile(archive, Path.of(entry.getName()), entry.getName(), input, languages);
                        extracted++;
                        logger.debug("Extracted " + entry.getName() + " from " + archive.getFileName());
                    }
                }
            }
        }
        return extracted;
    }

    private boolean isLanguageFile(String path) {
        return path.replace('\\', '/').toLowerCase(Locale.ROOT).contains("/lang/")
                && (path.toLowerCase(Locale.ROOT).endsWith(".json") || path.toLowerCase(Locale.ROOT).endsWith(".lang"));
    }

    private void writeLanguageFile(Path source, Path relative, String entryName, InputStream input, Path languages) throws IOException {
        String fileName = relative.getFileName().toString();

        int extension = fileName.lastIndexOf('.');
        if (extension <= 0) return;

        String locale = fileName.substring(0, extension);
        Path localeDirectory = languages.resolve(locale);
        Files.createDirectories(localeDirectory);

        String sourceName = source.getFileName().toString();
        String entryPath = entryName.replace('\\', '_').replace('/', '_');
        String destinationFileName = (sourceName + "_" + entryPath).replaceAll("[^a-zA-Z0-9._-]", "_");

        Files.copy(input, localeDirectory.resolve(destinationFileName), StandardCopyOption.REPLACE_EXISTING);
    }

    protected void loadFromFiles(Path folder, TranslationStore<MessageFormat> translationStore) throws IOException {
        try (var paths = Files.walk(folder)) {
            paths.forEach(path -> {
                if (!Files.isRegularFile(path)) return;
                String fileName = path.getFileName().toString();
                int lastDot = fileName.lastIndexOf(".");
                String extension = lastDot == -1 ? null : fileName.substring(lastDot + 1);

                try {
                    if (extension == null || (!extension.equalsIgnoreCase("json") && !extension.equalsIgnoreCase("lang"))) {
                        discordSRV.logger().debug("Unexpected file in game_languages: " + fileName);
                        return;
                    }

                    // Grab locale from file name to pass to MessageFormat
                    Path relative = folder.relativize(path);
                    String language = relative.getNameCount() > 1 ? relative.getName(0).toString() : fileName.substring(0, lastDot);
                    Locale locale = ComponentUtil.extractLocale(language);

                    URL url = path.toUri().toURL();

                    Map<String, String> translations;
                    if (extension.equalsIgnoreCase("json")) {
                        translations = getFromJson(url);
                    } else {
                        translations = getFromProperties(url);
                    }
                    if (translations != null && !translations.isEmpty()) {
                        registerTranslations(translations, locale, fileName, translationStore);
                        logger.debug("Loaded " + translations.size() + " translations from " + fileName + " (in " + locale + ")");
                    }
                } catch (Throwable t) {
                    logger.warning("Failed to read language file " + fileName, t);
                }
            });
        }
    }

    private void registerTranslations(Map<String, String> translations, Locale locale, String source, TranslationStore<MessageFormat> translationStore) {
        translations.forEach((key, value) -> {
            if (translationStore.contains(key, locale)) {
                return;
            }
            try {
                translationStore.register(key, locale, messageFormat(value, locale));
            } catch (IllegalArgumentException exception) {
                logger.warning("Failed to register translation " + key + " from " + source + " (in " + locale + ")", exception);
            }
        });
    }

    protected Map<String, String> getFromProperties(URL url) throws IOException {
        Map<String, String> translations = new HashMap<>();

        Properties properties = new Properties();
        try (InputStream inputStream = url.openStream()) {
            properties.load(inputStream);
        }

        properties.forEach((k, v) -> translations.put((String) k, (String) v));
        return translations;
    }

    protected Map<String, String> getFromJson(URL url) throws IOException {
        try (InputStream inputStream = url.openStream()) {
            return getFromJson(inputStream);
        }
    }

    protected Map<String, String> getFromJson(InputStream inputStream) throws IOException {
        Map<String, String> translations = new HashMap<>();

        JsonNode node = discordSRV.json().readTree(inputStream);
        node.fields().forEachRemaining(entry -> translations.put(entry.getKey(), entry.getValue().textValue()));

        return translations;
    }

    private static final Pattern PACK_PLACEHOLDER_PATTERN = Pattern.compile("%(?:s|([0-9]+)\\$s)");

    protected MessageFormat messageFormat(String value, Locale locale) {
        // Adventure wants a MessageFormat while Minecraft language files are not that
        // https://minecraft.wiki/w/Resource_pack#Language

        if (value == null) return new MessageFormat("", locale);
        Matcher matcher = PACK_PLACEHOLDER_PATTERN.matcher(value);
        StringBuffer replacement = new StringBuffer(value.length());
        int lastEnd = -1;
        int index = 0;
        while (matcher.find()) {
            lastEnd = matcher.end();
            index++;
            int number;
            try {
                number = Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException ignored) {
                number = index;
            }

            // Change to 0 indexed
            matcher.appendReplacement(replacement, Matcher.quoteReplacement("{" + (number - 1) + "}"));
        }
        if (lastEnd != -1) {
            // If we found any placeholders, use the replaced output
            replacement.append(value, lastEnd, value.length());
            value = replacement.toString();
        }

        // Unescape %
        value = value.replace("%%", "%");

        // Escape unmatched braces and literal apostrophes for MessageFormat.
        boolean[] escape = new boolean[value.length()];
        int[] openBraces = new int[value.length()];
        int openCount = 0;

        for (int i = 0; i < value.length(); i++) {
            switch (value.charAt(i)) {
                case '{' -> openBraces[openCount++] = i;
                case '}' -> {
                    if (openCount == 0) {
                        escape[i] = true;
                    } else {
                        openCount--;
                    }
                }
                default -> { }
            }
        }

        while (openCount > 0) {
            escape[openBraces[--openCount]] = true;
        }

        StringBuilder pattern = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\'') {
                pattern.append("''");
            } else if (escape[i]) {
                pattern.append(c == '{' ? "'{'" : "'}'");
            } else {
                pattern.append(c);
            }
        }

        return new MessageFormat(pattern.toString(), locale);
    }
}
