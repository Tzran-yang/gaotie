package com.gaotie.db;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

public class Db {
    public static class Config {
        public String host = "localhost";
        public String port = "3306";
        public String database = "gaotie_booking";
        public String user = "root";
        public String password = "";
    }

    private final File configFile;
    private Config config;

    public Db() {
        this.configFile = new File(System.getProperty("user.home"), ".gaotie-booking/db.properties");
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("未找到 MySQL JDBC 驱动", e);
        }
        this.config = loadConfig();
    }

    public Config getConfig() {
        return config == null ? new Config() : config;
    }

    public void saveConfig(Config cfg) throws Exception {
        File dir = configFile.getParentFile();
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("无法创建配置目录: " + dir);
        }
        Properties p = new Properties();
        p.setProperty("host", cfg.host);
        p.setProperty("port", cfg.port);
        p.setProperty("database", cfg.database);
        p.setProperty("user", cfg.user);
        p.setProperty("password", cfg.password == null ? "" : cfg.password);
        try (FileOutputStream out = new FileOutputStream(configFile)) {
            p.store(out, "Gaotie booking database config");
        }
        this.config = cfg;
    }

    private Config loadConfig() {
        if (!configFile.exists()) {
            return null;
        }
        try (FileInputStream in = new FileInputStream(configFile)) {
            Properties p = new Properties();
            p.load(in);
            Config cfg = new Config();
            cfg.host = p.getProperty("host", cfg.host);
            cfg.port = p.getProperty("port", cfg.port);
            cfg.database = p.getProperty("database", cfg.database);
            cfg.user = p.getProperty("user", cfg.user);
            cfg.password = p.getProperty("password", cfg.password);
            return cfg;
        } catch (Exception e) {
            return null;
        }
    }

    public boolean hasConfig() {
        return config != null;
    }

    public Connection connect() throws SQLException {
        return DriverManager.getConnection(databaseUrl(config), config.user, config.password);
    }

    public void initialize(Config cfg) throws Exception {
        try (Connection server = DriverManager.getConnection(serverUrl(cfg), cfg.user, cfg.password);
             Statement st = server.createStatement()) {
            st.executeUpdate("CREATE DATABASE IF NOT EXISTS `" + cfg.database + "` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }
        this.config = cfg;
        try (Connection conn = connect()) {
            Schema.initialize(conn);
        }
        saveConfig(cfg);
    }

    public boolean canConnect() {
        if (config == null) {
            return false;
        }
        try (Connection conn = connect()) {
            return conn.isValid(3);
        } catch (Exception e) {
            return false;
        }
    }

    private String serverUrl(Config cfg) {
        return "jdbc:mysql://" + cfg.host + ":" + cfg.port
                + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8";
    }

    private String databaseUrl(Config cfg) {
        return "jdbc:mysql://" + cfg.host + ":" + cfg.port + "/" + cfg.database
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8";
    }
}

