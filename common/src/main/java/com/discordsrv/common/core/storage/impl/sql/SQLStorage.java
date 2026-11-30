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

package com.discordsrv.common.core.storage.impl.sql;

import com.discordsrv.common.DiscordSRV;
import com.discordsrv.common.config.connection.MessagingConfig;
import com.discordsrv.common.core.profile.DiscordProfileData;
import com.discordsrv.common.core.profile.GameProfileData;
import com.discordsrv.common.core.profile.PlayerRewardData;
import com.discordsrv.common.core.messaging.MessagingMessage;
import com.discordsrv.common.core.messaging.MessagingBackend;
import com.discordsrv.common.core.messaging.Messenger;
import com.discordsrv.common.core.messaging.MessengerState;
import com.discordsrv.common.core.logging.NamedLogger;
import com.discordsrv.common.core.storage.Storage;
import com.discordsrv.common.exception.StorageException;
import com.discordsrv.common.feature.linking.AccountLink;
import com.discordsrv.common.feature.linking.LinkStore;
import com.discordsrv.common.util.function.CheckedConsumer;
import com.discordsrv.common.util.function.CheckedFunction;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.MustBeInvokedByOverriders;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.sql.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

@SuppressWarnings("SqlSourceToSinkFlow")
public abstract class SQLStorage implements Storage, Messenger {

    protected static final String LINKED_ACCOUNTS_TABLE_NAME = "linked_accounts";
    protected static final String LINKING_CODES_TABLE_NAME = "linking_codes";
    protected static final String GAME_PROFILE_TABLE_NAME = "game_profile";
    protected static final String DISCORD_PROFILE_TABLE_NAME = "discord_profile";
    protected static final String REWARD_TABLE_NAME = "reward";
    protected static final String GAME_GRANTED_REWARDS_TABLE_NAME = "game_granted_rewards";
    protected static final String DISCORD_GRANTED_REWARDS_TABLE_NAME = "discord_granted_rewards";
    protected static final String LINKING_BYPASS_TABLE_NAME = "linking_bypass";
    protected static final String MESSAGING_TABLE_NAME = "messaging";

    protected final DiscordSRV discordSRV;
    private final NamedLogger messagingLogger;
    private final MessengerState messengerState = new MessengerState();
    private Future<?> cleanupTask;
    private Future<?> messagingPollTask;
    private long messageCursor;
    private long messageRecoveryStartTime;
    private final Map<Long, Long> processedMessageIds = new HashMap<>();

    public SQLStorage(DiscordSRV discordSRV) {
        this.discordSRV = discordSRV;
        this.messagingLogger = new NamedLogger(discordSRV, "SQL_MESSAGING");
    }

    @Override
    public DiscordSRV discordSRV() {
        return discordSRV;
    }

    @Override
    public NamedLogger logger() {
        return messagingLogger;
    }

    @Override
    public MessengerState messengerState() {
        return messengerState;
    }

    @Override
    public void publishMessage(@NotNull MessagingMessage message) {
        if (discordSRV.connectionConfig().messaging.backend != MessagingBackend.SQL) {
            throw new IllegalStateException("SQL storage cannot send messages using the "
                    + discordSRV.connectionConfig().messaging.backend + " backend");
        }
        insertMessage(message);
    }

    public abstract Connection getConnection();
    public abstract boolean isAutoCloseConnections();
    public abstract void createTables(Connection connection, String tablePrefix) throws SQLException;

    protected static void createLinkingBypassTableGeneric(Connection connection, String tablePrefix) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "create table if not exists " + tablePrefix + LINKING_BYPASS_TABLE_NAME + " ("
                            + "ID int not null auto_increment,"
                            + "PLAYER_UUID varchar(36),"
                            + "constraint LINKING_BYPASS_PK primary key (ID),"
                            + "constraint LINKING_BYPASS_UQ unique (PLAYER_UUID)"
                            + ");"
            );
        }
    }

    protected static void createMessagingTableGeneric(Connection connection, String tablePrefix) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "create table if not exists " + tablePrefix + MESSAGING_TABLE_NAME + " ("
                            + "ID bigint not null auto_increment,"
                            + "MESSAGE_ID varchar(36) not null,"
                            + "SOURCE_SERVER varchar(128) not null,"
                            + "RECIPIENT_SERVER varchar(128) not null,"
                            + "MESSAGE_TYPE varchar(128) not null,"
                            + "PAYLOAD text not null,"
                            + "CREATED_AT bigint not null,"
                            + "constraint MESSAGING_PK primary key (ID),"
                            + "constraint MESSAGING_MESSAGE_UQ unique (MESSAGE_ID)"
                            + ");"
            );
        }
    }

    protected static void createRewardsTablesGeneric(Connection connection, String tablePrefix) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "create table if not exists " + tablePrefix + GAME_PROFILE_TABLE_NAME + " ("
                            + "ID int not null auto_increment,"
                            + "PLAYER_UUID varchar(36),"
                            + "constraint GAME_PROFILE_PK primary key (ID),"
                            + "constraint GAME_PROFILE_UQ unique (PLAYER_UUID)"
                            + ");"
            );
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "create table if not exists " + tablePrefix + DISCORD_PROFILE_TABLE_NAME + " ("
                            + "ID int not null auto_increment,"
                            + "USER_ID bigint,"
                            + "constraint DISCORD_PROFILE_PK primary key (ID),"
                            + "constraint DISCORD_PROFILE_UQ unique (USER_ID)"
                            + ");"
            );
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "create table if not exists " + tablePrefix + REWARD_TABLE_NAME + " ("
                            + "ID int not null auto_increment,"
                            + "REWARD varchar(32),"
                            + "constraint REWARD_PK primary key (ID),"
                            + "constraint REWARD_UQ unique (REWARD)"
                            + ");"
            );
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "create table if not exists " + tablePrefix + GAME_GRANTED_REWARDS_TABLE_NAME + " ("
                            + "ID int not null auto_increment,"
                            + "PROFILE_ID int,"
                            + "REWARD_ID int,"
                            + "PENDING tinyint default 0,"
                            + "constraint GAME_GRANTED_REWARD_PK primary key (ID),"
                            + "constraint GAME_GRANTED_REWARD_UQ unique (PROFILE_ID, REWARD_ID),"
                            + "foreign key (PROFILE_ID) references " + tablePrefix + GAME_PROFILE_TABLE_NAME + "(ID),"
                            + "foreign key (REWARD_ID) references " + tablePrefix + REWARD_TABLE_NAME + "(ID)"
                            + ");"
            );
        }
        addColumnIfMissing(connection, tablePrefix + GAME_GRANTED_REWARDS_TABLE_NAME, "PENDING", "tinyint default 0");
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "create table if not exists " + tablePrefix + DISCORD_GRANTED_REWARDS_TABLE_NAME + " ("
                            + "ID int not null auto_increment,"
                            + "PROFILE_ID int,"
                            + "REWARD_ID int,"
                            + "PENDING tinyint default 0,"
                            + "constraint DISCORD_GRANTED_REWARD_PK primary key (ID),"
                            + "constraint DISCORD_GRANTED_REWARD_UQ unique (PROFILE_ID, REWARD_ID),"
                            + "foreign key (PROFILE_ID) references " + tablePrefix + DISCORD_PROFILE_TABLE_NAME + "(ID),"
                            + "foreign key (REWARD_ID) references " + tablePrefix + REWARD_TABLE_NAME + "(ID)"
                            + ");"
            );
        }
        addColumnIfMissing(connection, tablePrefix + DISCORD_GRANTED_REWARDS_TABLE_NAME, "PENDING", "tinyint default 0");
    }

    protected static void addColumnIfMissing(Connection connection, String tableName, String columnName, String columnDefinition) throws SQLException {
        if (columnExists(connection, tableName, columnName)) {
            return;
        }
        // NOTE: "add column if not exists" is MariaDB-only syntax and is rejected by MySQL 8,
        // so the existence check above has to happen before issuing the ALTER.
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "alter table " + tableName + " add column " + columnName + " " + columnDefinition
            );
        }
    }

    private static boolean columnExists(Connection connection, String tableName, String columnName) throws SQLException {
        String bareTable = tableName;
        int lastDot = bareTable.lastIndexOf('.');
        if (lastDot != -1) {
            bareTable = bareTable.substring(lastDot + 1);
        }
        try (ResultSet resultSet = connection.getMetaData().getColumns(connection.getCatalog(), null, bareTable, null)) {
            while (resultSet.next()) {
                if (columnName.equalsIgnoreCase(resultSet.getString("COLUMN_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }
    private void useConnection(CheckedConsumer<Connection> connectionConsumer) throws StorageException {
        useConnection(connection -> {
            connectionConsumer.accept(connection);
            return null;
        });
    }

    private <T> T useConnection(CheckedFunction<Connection, T> connectionFunction) throws StorageException {
        try {
            if (isAutoCloseConnections()) {
                try (Connection connection = getConnection()) {
                    return connectionFunction.apply(connection);
                }
            } else {
                return connectionFunction.apply(getConnection());
            }
        } catch (Throwable e) {
            throw new StorageException(e);
        }
    }

    private void expectEffectedRows(int rows, int expect) {
        if (rows != expect) {
            throw new StorageException("Excepted to effect " + expect + " rows, actually effected " + rows);
        }
    }

    protected String tablePrefix() {
        String tablePrefix = discordSRV.connectionConfig().storage.sqlTablePrefix;
        if (!tablePrefix.matches("[\\w_-]*")) {
            throw new IllegalStateException("SQL Table prefix may not contain non alphanumeric characters, dashes and underscores!");
        }

        return tablePrefix;
    }

    @Override
    public void initialize() {
        MessagingConfig config = discordSRV.connectionConfig().messaging;
        useConnection(connection -> {
            createTables(connection, tablePrefix());
            if (config.enabled && config.backend == MessagingBackend.SQL) {
                createMessagingTableGeneric(connection, tablePrefix());
            }
        });

        this.cleanupTask = discordSRV.scheduler().runAtFixedRate(this::cleanupDatabase, Duration.ofMinutes(1), Duration.ofMinutes(30));
    }

    public void initializeMessaging() {
        MessagingConfig config = discordSRV.connectionConfig().messaging;
        if (!config.enabled) {
            return;
        }

        if (config.backend != MessagingBackend.SQL) {
            throw new IllegalStateException("SQL storage cannot initialize the " + config.backend + " messaging backend");
        }
        this.messageRecoveryStartTime = getTimeMS();
        this.messageCursor = getLatestMessageId();
        this.messagingPollTask = discordSRV.scheduler().runAtFixedRate(
                this::pollMessages,
                Duration.ofSeconds(1),
                Duration.ofSeconds(1)
        );

        initializeMessenger();
    }

    @Override
    @MustBeInvokedByOverriders
    public void close() throws StorageException {
        if (messagingPollTask != null) {
            messagingPollTask.cancel(false);
            messagingPollTask = null;
        }
        closeMessenger();
        if (this.cleanupTask != null) {
            this.cleanupTask.cancel(false);
        }
    }

    public void cleanupDatabase() {
        useConnection(connection -> {
            // Cleanup expired linking codes
            try (PreparedStatement statement = connection.prepareStatement("delete from " + tablePrefix() + LINKING_CODES_TABLE_NAME + " WHERE EXPIRY < ?;")) {
                statement.setLong(1, getTimeMS());
                statement.executeUpdate();
            }
            if (discordSRV.connectionConfig().messaging.enabled
                    && discordSRV.connectionConfig().messaging.backend == MessagingBackend.SQL) {
                try (PreparedStatement statement = connection.prepareStatement("delete from " + tablePrefix() + MESSAGING_TABLE_NAME + " WHERE CREATED_AT < ?;")) {
                    statement.setLong(1, getTimeMS() - Duration.ofDays(7).toMillis());
                    statement.executeUpdate();
                }
            }
        });
    }

    private void insertMessage(MessagingMessage message) {
        useConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "insert into " + tablePrefix() + MESSAGING_TABLE_NAME
                            + " (MESSAGE_ID, SOURCE_SERVER, RECIPIENT_SERVER, MESSAGE_TYPE, PAYLOAD, CREATED_AT) values (?, ?, ?, ?, ?, ?);"
            )) {
                statement.setString(1, message.id().toString());
                statement.setString(2, message.source());
                statement.setString(3, message.recipient());
                statement.setString(4, message.type());
                statement.setString(5, message.payload());
                statement.setLong(6, message.createdAt());
                expectEffectedRows(statement.executeUpdate(), 1);
            }
        });
    }

    private long getLatestMessageId() {
        return useConnection(connection -> {
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("select max(ID) from " + tablePrefix() + MESSAGING_TABLE_NAME + ";")) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        });
    }

    private synchronized void pollMessages() {
        long messageRetentionCutoff = getTimeMS() - Duration.ofDays(7).plus(Duration.ofMinutes(30)).toMillis();
        processedMessageIds.entrySet().removeIf(entry -> entry.getValue() < messageRetentionCutoff);

        List<StoredMessage> messages = useConnection(connection -> {
            List<StoredMessage> results = new ArrayList<>();
            // Re-scan messages created since startup to catch lower IDs that commit after higher IDs.
            try (PreparedStatement statement = connection.prepareStatement(
                    "select ID, MESSAGE_ID, SOURCE_SERVER, RECIPIENT_SERVER, MESSAGE_TYPE, PAYLOAD, CREATED_AT from "
                            + tablePrefix() + MESSAGING_TABLE_NAME + " where ID > ? or CREATED_AT >= ? order by ID asc;"
            )) {
                statement.setLong(1, messageCursor);
                statement.setLong(2, messageRecoveryStartTime);
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        results.add(new StoredMessage(
                                resultSet.getLong("ID"),
                                new MessagingMessage(
                                        UUID.fromString(resultSet.getString("MESSAGE_ID")),
                                        resultSet.getString("SOURCE_SERVER"),
                                        resultSet.getString("RECIPIENT_SERVER"),
                                        resultSet.getString("MESSAGE_TYPE"),
                                        resultSet.getString("PAYLOAD"),
                                        resultSet.getLong("CREATED_AT")
                                )
                        ));
                    }
                }
            }
            return results;
        });
        for (StoredMessage message : messages) {
            if (processedMessageIds.containsKey(message.id())) {
                continue;
            }
            receive(message.message());
            processedMessageIds.put(message.id(), message.message().createdAt());
            messageCursor = Math.max(messageCursor, message.id());
        }
    }

    private record StoredMessage(long id, MessagingMessage message) {}

    @Override
    public @Nullable AccountLink getLinkByPlayerUUID(@NotNull UUID playerUUID) {
        return useConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("select USER_ID, CREATED, LASTSEEN from " + tablePrefix() + LINKED_ACCOUNTS_TABLE_NAME + " where PLAYER_UUID = ?;")) {
                statement.setString(1, playerUUID.toString());
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (resultSet.next()) {
                        return getAccountLink(playerUUID, resultSet.getLong("USER_ID"), resultSet);
                    }
                }
            }
            return null;
        });
    }

    @Override
    public @Nullable AccountLink getLinkByUserId(long userId) {
        return useConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("select PLAYER_UUID, CREATED, LASTSEEN from " + tablePrefix() + LINKED_ACCOUNTS_TABLE_NAME + " where USER_ID = ?;")) {
                statement.setLong(1, userId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (resultSet.next()) {
                        String value = resultSet.getString("PLAYER_UUID");
                        if (value == null) {
                            return null;
                        }
                        return getAccountLink(UUID.fromString(value), userId, resultSet);
                    }
                }
            }
            return null;
        });
    }

    private AccountLink getAccountLink(UUID playerUUID, long userId, ResultSet resultSet) throws SQLException {
        LocalDateTime created = resultSet.getObject("CREATED", LocalDateTime.class);
        LocalDateTime used = resultSet.getObject("LASTSEEN", LocalDateTime.class);
        return new AccountLink(playerUUID, userId, created, used);
    }

    @Override
    public void createLink(@NotNull AccountLink link) {
        useConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("insert into " + tablePrefix() + LINKED_ACCOUNTS_TABLE_NAME + " (PLAYER_UUID, USER_ID, CREATED, LASTSEEN) values (?, ?, ?, ?);")) {
                statement.setString(1, link.playerUUID().toString());
                statement.setLong(2, link.userId());
                statement.setObject(3, link.created());
                statement.setObject(4, link.lastSeen());

                expectEffectedRows(statement.executeUpdate(), 1);
            }
        });
    }

    @Override
    public void removeLink(@NotNull UUID playerUUID, long userId) {
        useConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("delete from " + tablePrefix() + LINKED_ACCOUNTS_TABLE_NAME + " where PLAYER_UUID = ?;")) {
                statement.setString(1, playerUUID.toString());
                expectEffectedRows(statement.executeUpdate(), 1);
            }
        });
    }

    @Override
    public int getLinkedAccountCount() {
        return useConnection(connection -> {
            try (Statement statement = connection.createStatement()) {
                try (ResultSet resultSet = statement.executeQuery("select count(*) from " + tablePrefix() + LINKED_ACCOUNTS_TABLE_NAME + ";")) {
                    if (resultSet.next()) {
                        return resultSet.getInt(1);
                    }
                }
            }
            return 0;
        });
    }

    private long getTimeMS() {
        return Calendar.getInstance().getTimeInMillis();
    }

    @Override
    public Pair<UUID, String> getLinkingCode(String code) {
        return useConnection(connection -> {
            // Get the uuid for the code
            try (PreparedStatement statement = connection.prepareStatement("select PLAYERUUID, PLAYERUSERNAME from " + tablePrefix() + LINKING_CODES_TABLE_NAME + " where CODE = ? LIMIT 1;")) {
                statement.setString(1, code);
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (resultSet.next()) {
                        UUID uuid = UUID.fromString(resultSet.getString("PLAYERUUID"));
                        String username = resultSet.getString("PLAYERUSERNAME");
                        return Pair.of(uuid, username);
                    }
                }
            }
            return null;
        });
    }

    @Override
    public void removeLinkingCode(@NotNull UUID playerUUID) {
        useConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("delete from " + tablePrefix() + LINKING_CODES_TABLE_NAME + " WHERE PLAYERUUID = ?;")) {
                statement.setString(1, playerUUID.toString());
                statement.executeUpdate();
            }
        });
    }

    @Override
    public void storeLinkingCode(@NotNull UUID playerUUID, @NotNull String username, String code) {
        useConnection(connection -> {
            // Remove existing code
            try (PreparedStatement statement = connection.prepareStatement("delete from " + tablePrefix() + LINKING_CODES_TABLE_NAME + " where PLAYERUUID = ?;")) {
                statement.setString(1, playerUUID.toString());
                statement.executeUpdate();
            }

            // Insert new code
            try (PreparedStatement statement = connection.prepareStatement("insert into " + tablePrefix() + LINKING_CODES_TABLE_NAME + " (PLAYERUUID, PLAYERUSERNAME, CODE, EXPIRY) VALUES (?, ?, ?, ?);")) {
                statement.setString(1, playerUUID.toString());
                statement.setString(2, username);
                statement.setString(3, code);
                statement.setLong(4, getTimeMS() + LinkStore.LINKING_CODE_EXPIRY_TIME.toMillis());
                expectEffectedRows(statement.executeUpdate(), 1);
            }
        });
    }

    protected abstract void beginTransaction(Connection connection) throws SQLException;

    private Map<String, Integer> getOrCreateRewards(Connection connection, Set<PlayerRewardData> rewards) throws SQLException {
        Map<String, Integer> rewardMap = new HashMap<>();
        connection.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
        beginTransaction(connection);

        try (PreparedStatement statement = connection.prepareStatement("select ID, REWARD from " + tablePrefix() + REWARD_TABLE_NAME + ";")) {
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rewardMap.put(
                            resultSet.getString("REWARD"),
                            resultSet.getInt("ID")
                    );
                }
            }
        }

        Map<String, Integer> rewardIds = new LinkedHashMap<>();
        Set<String> missingRewards = new LinkedHashSet<>();
        for (String reward : rewards.stream().map(PlayerRewardData::getId).collect(Collectors.toSet())) {
            Integer rewardId = rewardMap.get(reward);
            if (rewardId == null) {
                missingRewards.add(reward);
                continue;
            }

            rewardIds.put(reward, rewardId);
        }

        for (String missingReward : missingRewards) {
            try (PreparedStatement statement = connection.prepareStatement("insert into " + tablePrefix() + REWARD_TABLE_NAME + " (REWARD) VALUES (?);")) {
                statement.setString(1, missingReward);
                expectEffectedRows(statement.executeUpdate(), 1);
            }
            try (PreparedStatement statement = connection.prepareStatement("select ID from " + tablePrefix() + REWARD_TABLE_NAME + " where REWARD = ?;")) {
                statement.setString(1, missingReward);
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (!resultSet.next()) {
                        throw new SQLException("Reward not found after insert");
                    }
                    rewardIds.put(missingReward, resultSet.getInt("ID"));
                }
            }
        }

        try (Statement statement = connection.createStatement()) {
            statement.execute("COMMIT;");
        }
        return rewardIds;
    }

    private void alterRewardTable(Connection connection, String tableName, int profileId, Set<PlayerRewardData> rewards) throws SQLException {
        List<PlayerRewardData> currentDatabaseState = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT r.ID, r.REWARD, t.PENDING " +
                        "FROM " + tablePrefix() + tableName + " t " +
                        "INNER JOIN " + tablePrefix() + REWARD_TABLE_NAME + " r ON r.ID = t.REWARD_ID " +
                        "WHERE t.PROFILE_ID = ?"
        )) {
            statement.setInt(1, profileId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    currentDatabaseState.add(new PlayerRewardData(
                            resultSet.getInt("ID"),
                            resultSet.getString("REWARD"),
                            resultSet.getBoolean("PENDING")
                    ));
                }
            }
        }

        List<PlayerRewardData> missingRewards = rewards.stream()
                .filter(reward -> currentDatabaseState.stream().noneMatch(playerReward -> playerReward.getId().equals(reward.getId())))
                .collect(Collectors.toList());

        Map<String, Integer> rewardsToBeAdded = getOrCreateRewards(connection, rewards);
        for (PlayerRewardData rewardData : missingRewards) {
            Integer rewardId = rewardsToBeAdded.get(rewardData.getId());
            if (rewardId == null) {
                continue;
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "insert into " + tablePrefix() + tableName + " (PROFILE_ID, REWARD_ID, PENDING) VALUES (?, ?, ?);"
            )) {
                statement.setInt(1, profileId);
                statement.setInt(2, rewardId);
                statement.setBoolean(3, rewardData.isPending());
                expectEffectedRows(statement.executeUpdate(), 1);
            }
        }

        for (PlayerRewardData databaseReward : currentDatabaseState) {
            PlayerRewardData memoryReward = rewards.stream()
                    .filter(reward -> reward.getId().equals(databaseReward.getId()))
                    .findFirst().orElse(null);
            if (memoryReward == null) {
                // No longer set reward -> remove
                try (PreparedStatement statement = connection.prepareStatement(
                        "delete from " + tablePrefix() + tableName + " where PROFILE_ID = ? and REWARD_ID = ?;"
                )) {
                    statement.setInt(1, profileId);
                    statement.setInt(2, databaseReward.getDatabaseId());
                    expectEffectedRows(statement.executeUpdate(), 1);
                }
                continue;
            }

            if (memoryReward.isPending() == databaseReward.isPending()) {
                // State matches no need to do anything
                continue;
            }

            // Change to reward -> update
            try (PreparedStatement statement = connection.prepareStatement(
                    "update " + tablePrefix() + tableName + " set PENDING = ? where PROFILE_ID = ? and REWARD_ID = ?;"
            )) {
                statement.setBoolean(1, memoryReward.isPending());
                statement.setInt(2, profileId);
                statement.setInt(3, memoryReward.getDatabaseId());
                expectEffectedRows(statement.executeUpdate(), 1);
            }
        }
    }

    private Integer getGameProfile(Connection connection, UUID playerUUID) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "select ID from " + tablePrefix() + GAME_PROFILE_TABLE_NAME + " where PLAYER_UUID = ?")) {
            statement.setString(1, playerUUID.toString());

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt("ID");
                }
            }
        }
        return null;
    }

    @Override
    public GameProfileData getGameProfileData(@NotNull UUID playerUUID) {
        return useConnection(connection -> {
            Integer profileId = getGameProfile(connection, playerUUID);
            if (profileId == null) {
                return null;
            }

            Set<PlayerRewardData> rewards = new HashSet<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "select r.ID, r.REWARD, gr.PENDING from " + tablePrefix() + GAME_GRANTED_REWARDS_TABLE_NAME + " gr"
                            + " inner join " + tablePrefix() + REWARD_TABLE_NAME + " r on r.ID = gr.REWARD_ID"
                            + " where gr.PROFILE_ID = ?"
            )) {
                statement.setInt(1, profileId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        rewards.add(new PlayerRewardData(
                                resultSet.getInt("ID"),
                                resultSet.getString("REWARD"),
                                resultSet.getBoolean("PENDING"))
                        );
                    }
                }
            }
            return new GameProfileData(playerUUID, rewards);
        });
    }

    @Override
    public void saveGameProfileData(@NotNull GameProfileData profile) {
        UUID playerUUID = profile.getPlayerUUID();
        useConnection(connection -> {
            Integer profileId = getGameProfile(connection, playerUUID);
            if (profileId == null) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "insert into " + tablePrefix() + GAME_PROFILE_TABLE_NAME + " (PLAYER_UUID) VALUES (?);"
                )) {
                    statement.setString(1, playerUUID.toString());
                    expectEffectedRows(statement.executeUpdate(), 1);
                }

                profileId = getGameProfile(connection, playerUUID);
                if (profileId == null) {
                    throw new SQLException("Profile not found after insert");
                }
            }

            alterRewardTable(connection, GAME_GRANTED_REWARDS_TABLE_NAME, profileId, profile.getRewards());
        });
    }

    private Integer getDiscordProfile(Connection connection, long userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "select ID from " + tablePrefix() + DISCORD_PROFILE_TABLE_NAME + " where USER_ID = ?")) {
            statement.setLong(1, userId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt("ID");
                }
            }
        }
        return null;
    }

    @Override
    public DiscordProfileData getDiscordProfileData(long userId) {
        return useConnection(connection -> {
            Integer profileId = getDiscordProfile(connection, userId);
            if (profileId == null) {
                return null;
            }

            Set<PlayerRewardData> rewards = new HashSet<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "select r.ID, r.REWARD, dr.PENDING from " + tablePrefix() + DISCORD_GRANTED_REWARDS_TABLE_NAME + " dr"
                            + " inner join " + tablePrefix() + REWARD_TABLE_NAME + " r on r.ID = dr.REWARD_ID"
                            + " where dr.PROFILE_ID = ?"
            )) {
                statement.setInt(1, profileId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        rewards.add(new PlayerRewardData(
                                resultSet.getInt("ID"),
                                resultSet.getString("REWARD"),
                                resultSet.getBoolean("PENDING"))
                        );
                    }
                }
            }

            return new DiscordProfileData(userId, rewards);
        });
    }

    @Override
    public void saveDiscordProfileData(@NotNull DiscordProfileData profile) {
        long userId = profile.getUserId();
        useConnection(connection -> {
            Integer profileId = getDiscordProfile(connection, userId);
            if (profileId == null) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "insert into " + tablePrefix() + DISCORD_PROFILE_TABLE_NAME + " (USER_ID) VALUES (?);"
                )) {
                    statement.setLong(1, userId);
                    expectEffectedRows(statement.executeUpdate(), 1);
                }

                profileId = getDiscordProfile(connection, userId);
                if (profileId == null) {
                    throw new SQLException("Profile not found after insert");
                }
            }

            alterRewardTable(connection, DISCORD_GRANTED_REWARDS_TABLE_NAME, profileId, profile.getRewards());
        });
    }

    @Override
    public void addRequiredLinkingBypass(UUID playerUUID) {
        useConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "insert into " + tablePrefix() + LINKING_BYPASS_TABLE_NAME + " (PLAYER_UUID) values (?);"
            )) {
                statement.setString(1, playerUUID.toString());
                expectEffectedRows(statement.executeUpdate(), 1);
            }
        });
    }

    @Override
    public void removeRequiredLinkingBypass(UUID playerUUID) {
        useConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "delete from " + tablePrefix() + LINKING_BYPASS_TABLE_NAME + " where PLAYER_UUID = ?;"
            )) {
                statement.setString(1, playerUUID.toString());
                expectEffectedRows(statement.executeUpdate(), 1);
            }
        });
    }

    @Override
    public Set<UUID> getRequiredLinkingBypass() {
        return useConnection(connection -> {
            Set<UUID> players = new HashSet<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "select PLAYER_UUID from " + tablePrefix() + LINKING_BYPASS_TABLE_NAME
            )) {
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        players.add(UUID.fromString(resultSet.getString("PLAYER_UUID")));
                    }
                }
            }
            return players;
        });
    }
}
