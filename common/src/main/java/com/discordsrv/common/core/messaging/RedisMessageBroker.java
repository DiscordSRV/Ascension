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

package com.discordsrv.common.core.messaging;

import com.discordsrv.common.DiscordSRV;
import com.discordsrv.common.config.connection.MessagingConfig;
import com.discordsrv.common.core.logging.NamedLogger;
import com.discordsrv.common.exception.StorageException;
import com.fasterxml.jackson.core.JsonProcessingException;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import io.lettuce.core.api.StatefulRedisConnection;
import org.jspecify.annotations.NonNull;

import java.time.Duration;
import java.util.Objects;

public class RedisMessageBroker implements Messenger, AutoCloseable {

    private final DiscordSRV discordSRV;
    private final NamedLogger logger;
    private final MessengerState messengerState = new MessengerState();

    private String channel;
    private RedisClient client;
    private StatefulRedisConnection<String, String> publisher;
    private StatefulRedisPubSubConnection<String, String> subscriber;

    public RedisMessageBroker(DiscordSRV discordSRV) {
        this.discordSRV = Objects.requireNonNull(discordSRV, "discordSRV");
        this.logger = new NamedLogger(discordSRV, "REDIS_MESSAGING");
    }

    @Override
    public DiscordSRV discordSRV() {
        return discordSRV;
    }

    @Override
    public NamedLogger logger() {
        return logger;
    }

    @Override
    public MessengerState messengerState() {
        return messengerState;
    }

    @Override
    public void publishMessage(@NonNull MessagingMessage message) {
        try {
            publish(discordSRV.json().writeValueAsString(message));
        } catch (JsonProcessingException | RuntimeException e) {
            throw new StorageException(e);
        }
    }

    public void initialize() {
        if (client != null) {
            throw new IllegalStateException("Redis messaging broker is already initialized");
        }

        MessagingConfig.Redis config = Objects.requireNonNull(
                discordSRV.connectionConfig().messaging.redis,
                "Redis messaging configuration"
        );
        channel = Objects.requireNonNull(config.channel, "Redis messaging channel");
        if (channel.isBlank()) {
            throw new IllegalArgumentException("Redis messaging channel must not be blank");
        }
        RedisURI.Builder uri = RedisURI.Builder.redis(config.host, config.port)
                .withDatabase(config.database)
                .withSsl(config.ssl)
                .withTimeout(Duration.ofSeconds(10));
        if (!config.username.isBlank()) {
            uri.withAuthentication(config.username, config.password.toCharArray());
        } else if (!config.password.isBlank()) {
            uri.withPassword(config.password.toCharArray());
        }

        client = RedisClient.create(uri.build());
        logger.debug("Connecting to Redis messaging channel " + channel);
        try {
            publisher = client.connect(StringCodec.UTF8);
            subscriber = client.connectPubSub(StringCodec.UTF8);
            subscriber.addListener(new RedisPubSubAdapter<>() {
                @Override
                public void message(String receivedChannel, String message) {
                    if (channel.equals(receivedChannel)) {
                        logger.trace("Received a Redis messaging notification");
                        handleMessage(message);
                    }
                }
            });
            subscriber.sync().subscribe(channel);
            initializeMessenger();
            logger.debug("Connected and subscribed to Redis messaging channel " + channel);
        } catch (RuntimeException e) {
            close();
            throw e;
        }
    }

    public void publish(String message) {
        if (publisher == null) {
            throw new IllegalStateException("Redis messaging broker is not initialized");
        }
        logger.trace("Publishing a message to Redis messaging channel " + channel);
        publisher.sync().publish(channel, message);
    }

    private void handleMessage(String redisMessage) {
        discordSRV.scheduler().run(() -> {
            MessagingMessage message;
            try {
                message = discordSRV.json().readValue(redisMessage, MessagingMessage.class);
            } catch (JsonProcessingException e) {
                logger.error("Failed to deserialize a Redis messaging notification", e);
                return;
            }
            if (message.id() == null || message.source() == null || message.recipient() == null
                    || message.type() == null || message.payload() == null) {
                logger.error("Received an incomplete Redis messaging notification");
                return;
            }

            receive(message);
        });
    }

    @Override
    public void closeMessenger() {
        logger.debug("Closing Redis messaging broker");
        Messenger.super.closeMessenger();
        if (subscriber != null) {
            subscriber.close();
            subscriber = null;
        }
        if (publisher != null) {
            publisher.close();
            publisher = null;
        }
        if (client != null) {
            client.shutdown();
            client = null;
        }
    }

    @Override
    public void close() {
        closeMessenger();
    }
}
