package com.yero.yerosqlstats;

import com.google.gson.*;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

public class YeroSQLStats implements DedicatedServerModInitializer {

    private Config config;
    private Connection connection;
    private int tickCounter = 0;

    @Override
    public void onInitializeServer() {
        System.out.println("[YeroSQLStats] Iniciando...");

        config = Config.load();

        try {
            connectDatabase();
            createTables();
        } catch (SQLException e) {
            throw new RuntimeException("[YeroSQLStats] Error al conectar a la base de datos", e);
        }

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickCounter++;
            int ticksPerSave = config.intervalSeconds * 20;
            if (tickCounter >= ticksPerSave) {
                tickCounter = 0;
                try {
                    Path statsDir = server.getSavePath().resolve("stats");
                    parseAndInsertStats(statsDir);
                } catch (Exception e) {
                    System.err.println("[YeroSQLStats] Error al guardar stats:");
                    e.printStackTrace();
                }
            }
        });
    }

    private void connectDatabase() throws SQLException {
        connection = DriverManager.getConnection(
            config.dbUrl,
            config.dbUser,
            config.dbPassword
        );
    }

    private void createTables() throws SQLException {
        String sql = """
            CREATE TABLE IF NOT EXISTS stats (
                uuid VARCHAR(36),
                category VARCHAR(64),
                stat_key VARCHAR(128),
                value INT,
                PRIMARY KEY(uuid, category, stat_key)
            );
        """;
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(sql);
        }
    }

    private void parseAndInsertStats(Path statsDir) throws IOException, SQLException {
        Gson gson = new Gson();

        if (!Files.exists(statsDir)) {
            System.out.println("[YeroSQLStats] No se encontró el directorio de stats: " + statsDir);
            return;
        }

        Files.list(statsDir)
            .filter(path -> path.toString().endsWith(".json"))
            .forEach(path -> {
                try (Reader reader = Files.newBufferedReader(path)) {
                    JsonObject json = gson.fromJson(reader, JsonObject.class);
                    String uuid = path.getFileName().toString().replace(".json", "");

                    for (Map.Entry<String, JsonElement> category : json.entrySet()) {
                        String categoryName = category.getKey();
                        JsonObject stats = category.getValue().getAsJsonObject();

                        for (Map.Entry<String, JsonElement> stat : stats.entrySet()) {
                            String statKey = stat.getKey();
                            int value = stat.getValue().getAsInt();
                            insertStat(uuid, categoryName, statKey, value);
                        }
                    }
                } catch (Exception e) {
                    System.err.println("[YeroSQLStats] Error al procesar " + path.getFileName());
                    e.printStackTrace();
                }
            });
    }

    private void insertStat(String uuid, String category, String statKey, int value) throws SQLException {
        String sql = "INSERT INTO stats (uuid, category, stat_key, value) VALUES (?, ?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE value = VALUES(value)";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, uuid);
            stmt.setString(2, category);
            stmt.setString(3, statKey);
            stmt.setInt(4, value);
            stmt.executeUpdate();
        }
    }
}