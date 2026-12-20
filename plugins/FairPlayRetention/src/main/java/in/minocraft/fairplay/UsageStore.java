package in.minocraft.fairplay;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.sql.*;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

final class UsageStore implements Closeable {
    private final HikariDataSource dataSource;

    private UsageStore(HikariDataSource dataSource) throws SQLException {
        this.dataSource = dataSource;
        initialize();
    }

    static UsageStore open(Path dataFolder, String h2File, String host, int port, String database,
                           String username, String password, String parameters) throws SQLException, IOException {
        HikariConfig cfg = new HikariConfig();
        cfg.setPoolName("MinoCraft-FairPlayRetention");
        cfg.setMaximumPoolSize(4);
        cfg.setMinimumIdle(1);
        cfg.setConnectionTimeout(10000);
        cfg.setValidationTimeout(5000);
        boolean mysql = present(host) && present(database) && present(username) && present(password);
        if (mysql) {
            cfg.setJdbcUrl("jdbc:mysql://" + host.trim() + ":" + port + "/" + database.trim()
                    + "?" + (present(parameters) ? parameters : "serverTimezone=Asia/Kolkata"));
            cfg.setUsername(username);
            cfg.setPassword(password);
            cfg.setDriverClassName("com.mysql.cj.jdbc.Driver");
        } else {
            Path configured = Path.of(h2File == null || h2File.isBlank() ? "data/fairplay-retention" : h2File);
            if (!configured.isAbsolute()) configured = dataFolder.resolve(configured);
            if (configured.getParent() != null) Files.createDirectories(configured.getParent());
            String file = configured.toAbsolutePath().toString().replace("\\", "/");
            cfg.setJdbcUrl("jdbc:h2:file:" + file + ";DB_CLOSE_ON_EXIT=FALSE");
            cfg.setDriverClassName("org.h2.Driver");
        }
        cfg.setAutoCommit(true);
        return new UsageStore(new HikariDataSource(cfg));
    }

    static UsageStore openWithUrl(Path dataFolder, String h2File, String jdbcUrl,
                                   String username, String password) throws SQLException, IOException {
        HikariConfig cfg = new HikariConfig();
        cfg.setPoolName("MinoCraft-FairPlayRetention");
        cfg.setMaximumPoolSize(4);
        cfg.setMinimumIdle(1);
        cfg.setConnectionTimeout(10000);
        cfg.setValidationTimeout(5000);
        if (present(jdbcUrl)) {
            String normalizedUrl = jdbcUrl.trim();
            cfg.setJdbcUrl(normalizedUrl);
            if (present(username)) cfg.setUsername(username);
            if (present(password)) cfg.setPassword(password);
            if (normalizedUrl.startsWith("jdbc:mysql:")) {
                cfg.setDriverClassName("com.mysql.cj.jdbc.Driver");
            } else {
                throw new SQLException("Only jdbc:mysql URLs are supported by secrets.yml; leave mysql-url blank for H2.");
            }
        } else {
            Path configured = Path.of(h2File == null || h2File.isBlank() ? "data/fairplay-retention" : h2File);
            if (!configured.isAbsolute()) configured = dataFolder.resolve(configured);
            if (configured.getParent() != null) Files.createDirectories(configured.getParent());
            String file = configured.toAbsolutePath().toString().replace("\\", "/");
            cfg.setJdbcUrl("jdbc:h2:file:" + file + ";DB_CLOSE_ON_EXIT=FALSE");
            cfg.setDriverClassName("org.h2.Driver");
        }
        cfg.setAutoCommit(true);
        return new UsageStore(new HikariDataSource(cfg));
    }

    private static boolean present(String value) { return value != null && !value.isBlank(); }

    private void initialize() throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS fpr_players (uuid VARCHAR(36) PRIMARY KEY, first_join_ms BIGINT NOT NULL, pass_expiry_ms BIGINT NOT NULL DEFAULT 0)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS fpr_daily (uuid VARCHAR(36) NOT NULL, day_key VARCHAR(10) NOT NULL, seconds BIGINT NOT NULL DEFAULT 0, PRIMARY KEY(uuid, day_key))");
        }
    }

    synchronized PlayerState loadOrCreate(UUID uuid, long nowMillis, LocalDate day) throws SQLException {
        String id = uuid.toString();
        try (Connection c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            try {
                long firstJoin, passExpiry;
                try (PreparedStatement q = c.prepareStatement("SELECT first_join_ms, pass_expiry_ms FROM fpr_players WHERE uuid=?")) {
                    q.setString(1, id);
                    try (ResultSet rs = q.executeQuery()) {
                        if (rs.next()) { firstJoin = rs.getLong(1); passExpiry = rs.getLong(2); }
                        else {
                            firstJoin = nowMillis; passExpiry = 0L;
                            try (PreparedStatement insert = c.prepareStatement("INSERT INTO fpr_players(uuid,first_join_ms,pass_expiry_ms) VALUES(?,?,0)")) {
                                insert.setString(1, id); insert.setLong(2, firstJoin); insert.executeUpdate();
                            }
                        }
                    }
                }
                long seconds = dailySeconds(c, id, day);
                c.commit();
                return new PlayerState(firstJoin, passExpiry, seconds);
            } catch (SQLException ex) { c.rollback(); throw ex; }
        }
    }

    synchronized PlayerState load(UUID uuid, LocalDate day) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            long firstJoin, passExpiry;
            try (PreparedStatement q = c.prepareStatement("SELECT first_join_ms,pass_expiry_ms FROM fpr_players WHERE uuid=?")) {
                q.setString(1, uuid.toString());
                try (ResultSet rs = q.executeQuery()) {
                    if (!rs.next()) return null;
                    firstJoin = rs.getLong(1); passExpiry = rs.getLong(2);
                }
            }
            return new PlayerState(firstJoin, passExpiry, dailySeconds(c, uuid.toString(), day));
        }
    }

    synchronized void addDailySeconds(UUID uuid, LocalDate day, long seconds) throws SQLException {
        if (seconds <= 0) return;
        try (Connection c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            try {
                String id = uuid.toString();
                long old = dailySeconds(c, id, day);
                long next = Math.addExact(old, seconds);
                try (PreparedStatement u = c.prepareStatement("UPDATE fpr_daily SET seconds=? WHERE uuid=? AND day_key=?")) {
                    u.setLong(1, next); u.setString(2, id); u.setString(3, day.toString());
                    if (u.executeUpdate() == 0) {
                        try (PreparedStatement i = c.prepareStatement("INSERT INTO fpr_daily(uuid,day_key,seconds) VALUES(?,?,?)")) {
                            i.setString(1, id); i.setString(2, day.toString()); i.setLong(3, next); i.executeUpdate();
                        }
                    }
                }
                c.commit();
            } catch (SQLException | ArithmeticException ex) {
                c.rollback();
                if (ex instanceof SQLException sql) throw sql;
                throw new SQLException("Daily playtime overflow", ex);
            }
        }
    }

    synchronized void setPassExpiry(UUID uuid, long expiryMillis) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            try (PreparedStatement p = c.prepareStatement("UPDATE fpr_players SET pass_expiry_ms=? WHERE uuid=?")) {
                p.setLong(1, expiryMillis); p.setString(2, uuid.toString());
                if (p.executeUpdate() > 0) return;
            }
            try (PreparedStatement insert = c.prepareStatement(
                    "INSERT INTO fpr_players(uuid,first_join_ms,pass_expiry_ms) VALUES(?,?,?)")) {
                insert.setString(1, uuid.toString());
                insert.setLong(2, System.currentTimeMillis());
                insert.setLong(3, expiryMillis);
                insert.executeUpdate();
            }
        }
    }

    synchronized int pruneDailyBefore(LocalDate cutoffDay) throws SQLException {
        Objects.requireNonNull(cutoffDay, "cutoffDay must not be null");
        try (Connection c = dataSource.getConnection();
             PreparedStatement delete = c.prepareStatement("DELETE FROM fpr_daily WHERE day_key < ?")) {
            delete.setString(1, cutoffDay.toString());
            return delete.executeUpdate();
        }
    }

    private long dailySeconds(Connection c, String id, LocalDate day) throws SQLException {
        try (PreparedStatement q = c.prepareStatement("SELECT seconds FROM fpr_daily WHERE uuid=? AND day_key=?")) {
            q.setString(1, id); q.setString(2, day.toString());
            try (ResultSet rs = q.executeQuery()) { return rs.next() ? rs.getLong(1) : 0L; }
        }
    }

    @Override public void close() { dataSource.close(); }
}
