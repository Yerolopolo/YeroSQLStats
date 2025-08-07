package com.yero.yerosqlstats;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.*;
import java.nio.file.*;

public class Config {
    private static final Path CONFIG_PATH = Paths.get("config", "config.json");

    public String dbUrl = "jdbc:mysql://localhost:3306/minecraft_stats";
    public String dbUser = "";
    public String dbPassword = "";
    public int intervalSeconds = 300;

    public static Config load() {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();

        try {
            if (!Files.exists(CONFIG_PATH)) {
                Files.createDirectories(CONFIG_PATH.getParent());
                Config defaultConfig = new Config();
                Files.writeString(CONFIG_PATH, gson.toJson(defaultConfig));
                return defaultConfig;
            }

            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                return gson.fromJson(reader, Config.class);
            }
        } catch (IOException e) {
            e.printStackTrace();
            return new Config();
        }
    }
}

