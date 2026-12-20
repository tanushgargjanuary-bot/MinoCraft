package in.minocraft.fairplay;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "MINOCRAFT_TEST_MYSQL_JDBC_URL", matches = ".+")
class MysqlIntegrationTest {
    private static final String ENV_URL = "MINOCRAFT_TEST_MYSQL_JDBC_URL";
    private static final String ENV_HOST = "MINOCRAFT_TEST_MYSQL_HOST";
    private static final String ENV_PORT = "MINOCRAFT_TEST_MYSQL_PORT";
    private static final String ENV_DATABASE = "MINOCRAFT_TEST_MYSQL_DATABASE";
    private static final String ENV_USER = "MINOCRAFT_TEST_MYSQL_USERNAME";
    private static final String ENV_PASS = "MINOCRAFT_TEST_MYSQL_PASSWORD";

    @TempDir Path temp;
    private final List<UUID> createdPlayers = Collections.synchronizedList(new ArrayList<>());

    @AfterEach
    void cleanupTestRows() throws SQLException {
        if (createdPlayers.isEmpty()) return;
        try (Connection c = openDirectConnection()) {
            try (PreparedStatement deleteDaily = c.prepareStatement("DELETE FROM fpr_daily WHERE uuid=?")) {
                for (UUID id : createdPlayers) {
                    deleteDaily.setString(1, id.toString());
                    deleteDaily.addBatch();
                }
                deleteDaily.executeBatch();
            }
            try (PreparedStatement deletePlayers = c.prepareStatement("DELETE FROM fpr_players WHERE uuid=?")) {
                for (UUID id : createdPlayers) {
                    deletePlayers.setString(1, id.toString());
                    deletePlayers.addBatch();
                }
                deletePlayers.executeBatch();
            }
        } finally {
            createdPlayers.clear();
        }
    }

    @Test
    void schemaInitTargetsRealMysql84WithMysqlConnectorJ() throws Exception {
        try (UsageStore ignored = openViaUrl()) {
            try (Connection c = openDirectConnection()) {
                DatabaseMetaData meta = c.getMetaData();
                String product = meta.getDatabaseProductName();
                String version = meta.getDatabaseProductVersion();
                String driver = meta.getDriverName();
                String driverVersion = meta.getDriverVersion();
                System.out.println("Verified DB=" + product + " " + version + ", driver=" + driver + " " + driverVersion);

                assertTrue(product.toLowerCase(Locale.ROOT).contains("mysql"),
                        "Expected MySQL server, got: " + product);
                assertTrue(version.startsWith("8.4."),
                        "Expected MySQL 8.4.x server, got: " + version);
                assertTrue(driver.toLowerCase(Locale.ROOT).contains("mysql"),
                        "Expected mysql-connector-j driver, got: " + driver);

                assertEquals(Set.of("uuid", "first_join_ms", "pass_expiry_ms"), tableColumns(c, "fpr_players"));
                assertEquals(Set.of("uuid", "day_key", "seconds"), tableColumns(c, "fpr_daily"));
            }
        }
    }

    @Test
    void openWithUrlPersistsUpsertReadAndUpdateAcrossPoolRestart() throws Exception {
        UUID player = track(UUID.randomUUID());
        UUID offlineGranted = track(UUID.randomUUID());
        LocalDate dayOne = LocalDate.of(2026, 12, 4);
        LocalDate dayTwo = dayOne.plusDays(1);
        long firstJoin = 1_800_000_000_000L;
        long passExpiry = 1_900_000_000_000L;

        try (UsageStore first = openViaUrl()) {
            assertNull(first.load(player, dayOne));

            PlayerState created = first.loadOrCreate(player, firstJoin, dayOne);
            assertEquals(firstJoin, created.firstJoinMillis());
            assertEquals(0L, created.passExpiryMillis());
            assertEquals(0L, created.dailySeconds());

            // Existing first_join_ms must not be overwritten on subsequent loadOrCreate.
            PlayerState reloaded = first.loadOrCreate(player, firstJoin + 99_999L, dayOne);
            assertEquals(firstJoin, reloaded.firstJoinMillis());

            first.addDailySeconds(player, dayOne, 600L);
            first.addDailySeconds(player, dayOne, 450L);
            first.addDailySeconds(player, dayTwo, 120L);
            first.setPassExpiry(player, passExpiry);

            // Offline grant before first join must upsert a new row in fpr_players.
            first.setPassExpiry(offlineGranted, passExpiry + 86_400_000L);
        }

        try (UsageStore recovered = openViaUrl()) {
            PlayerState dayOneState = recovered.load(player, dayOne);
            assertNotNull(dayOneState);
            assertEquals(firstJoin, dayOneState.firstJoinMillis());
            assertEquals(passExpiry, dayOneState.passExpiryMillis());
            assertEquals(1_050L, dayOneState.dailySeconds());

            PlayerState dayTwoState = recovered.load(player, dayTwo);
            assertNotNull(dayTwoState);
            assertEquals(120L, dayTwoState.dailySeconds());

            PlayerState offlineState = recovered.load(offlineGranted, dayOne);
            assertNotNull(offlineState);
            assertEquals(passExpiry + 86_400_000L, offlineState.passExpiryMillis());
            assertEquals(0L, offlineState.dailySeconds());
        }
    }

    @Test
    void openWithHostPortDefaultsAndReusesHikariPoolConcurrently() throws Exception {
        String host = requireEnv(ENV_HOST);
        int port = Integer.parseInt(envOrDefault(ENV_PORT, "3306"));
        String database = requireEnv(ENV_DATABASE);
        String username = requireEnv(ENV_USER);
        String password = requireEnv(ENV_PASS);
        LocalDate day = LocalDate.of(2026, 12, 15);

        // Blank parameters exercises UsageStore's default serverTimezone=Asia/Kolkata path.
        try (UsageStore store = UsageStore.open(temp, "data/unused-h2", host, port, database, username, password, "")) {
            List<UUID> players = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                players.add(track(UUID.randomUUID()));
            }

            ExecutorService pool = Executors.newFixedThreadPool(8);
            try {
                List<Callable<Void>> tasks = new ArrayList<>();
                for (int i = 0; i < players.size(); i++) {
                    UUID id = players.get(i);
                    long added = (i + 1) * 30L;
                    tasks.add(() -> {
                        store.loadOrCreate(id, 1_800_000_000_000L, day);
                        store.addDailySeconds(id, day, added);
                        PlayerState check = store.load(id, day);
                        assertNotNull(check);
                        assertEquals(added, check.dailySeconds());
                        return null;
                    });
                }
                List<Future<Void>> futures = pool.invokeAll(tasks, 30, TimeUnit.SECONDS);
                for (Future<Void> future : futures) {
                    assertFalse(future.isCancelled(), "Concurrent pool task timed out");
                    future.get();
                }
            } finally {
                pool.shutdownNow();
            }
        }
    }

    @Test
    void pruneDailyBeforeDeletesOnlyStrictlyOlderBuckets() throws Exception {
        UUID player = track(UUID.randomUUID());
        LocalDate cutoff = LocalDate.of(2026, 12, 20);
        try (UsageStore store = openViaUrl()) {
            store.loadOrCreate(player, 1_800_000_000_000L, cutoff);
            store.addDailySeconds(player, cutoff.minusDays(3), 100L);
            store.addDailySeconds(player, cutoff.minusDays(1), 200L);
            store.addDailySeconds(player, cutoff, 300L);
            store.addDailySeconds(player, cutoff.plusDays(1), 400L);

            int deleted = store.pruneDailyBefore(cutoff);
            assertEquals(2, deleted);
            assertEquals(0L, store.load(player, cutoff.minusDays(3)).dailySeconds());
            assertEquals(0L, store.load(player, cutoff.minusDays(1)).dailySeconds());
            assertEquals(300L, store.load(player, cutoff).dailySeconds());
            assertEquals(400L, store.load(player, cutoff.plusDays(1)).dailySeconds());
        }
    }

    @Test
    void sqlSafetyGuardsRejectInvalidUrlsNonPositiveWritesAndOverflow() throws Exception {
        assertThrows(SQLException.class,
                () -> UsageStore.openWithUrl(temp, "data/unused-h2", "jdbc:h2:mem:disallowed", "", ""));
        assertThrows(SQLException.class,
                () -> UsageStore.openWithUrl(temp, "data/unused-h2", "jdbc:postgresql://127.0.0.1:5432/minocraft", "", ""));

        UUID player = track(UUID.randomUUID());
        LocalDate day = LocalDate.of(2026, 12, 18);
        try (UsageStore store = openViaUrl()) {
            store.loadOrCreate(player, 1_800_000_000_000L, day);
            store.addDailySeconds(player, day, 0L);
            store.addDailySeconds(player, day, -120L);
            assertEquals(0L, store.load(player, day).dailySeconds());

            store.addDailySeconds(player, day, Long.MAX_VALUE);
            SQLException overflow = assertThrows(SQLException.class,
                    () -> store.addDailySeconds(player, day, 1L));
            assertTrue(overflow.getMessage().toLowerCase(Locale.ROOT).contains("overflow"),
                    "Expected overflow message, got: " + overflow.getMessage());
            assertEquals(Long.MAX_VALUE, store.load(player, day).dailySeconds());

            assertThrows(NullPointerException.class, () -> store.pruneDailyBefore(null));
        }
    }

    private UUID track(UUID id) {
        createdPlayers.add(id);
        return id;
    }

    private UsageStore openViaUrl() throws Exception {
        return UsageStore.openWithUrl(temp, "data/unused-h2",
                requireEnv(ENV_URL),
                requireEnv(ENV_USER),
                requireEnv(ENV_PASS));
    }

    private Connection openDirectConnection() throws SQLException {
        return DriverManager.getConnection(
                requireEnv(ENV_URL),
                requireEnv(ENV_USER),
                requireEnv(ENV_PASS));
    }

    private static Set<String> tableColumns(Connection c, String tableName) throws SQLException {
        DatabaseMetaData meta = c.getMetaData();
        Set<String> cols = new HashSet<>();
        try (ResultSet rs = meta.getColumns(c.getCatalog(), null, tableName, null)) {
            while (rs.next()) {
                cols.add(rs.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
            }
        }
        return cols;
    }

    private static String requireEnv(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required environment variable: " + key);
        }
        return value;
    }

    private static String envOrDefault(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
