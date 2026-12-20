package in.minocraft.fairplay;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UsageStoreTest {
    @TempDir Path temp;

    @Test void embeddedH2PersistsPlayerAndDailyCountersAcrossRestart() throws Exception {
        UUID player = UUID.randomUUID();
        LocalDate day = LocalDate.of(2026, 12, 4);
        try (UsageStore first = UsageStore.open(temp, "data/fairplay-retention", "", 3306, "", "", "", "")) {
            PlayerState created = first.loadOrCreate(player, 1_800_000_000_000L, day);
            assertEquals(1_800_000_000_000L, created.firstJoinMillis());
            first.addDailySeconds(player, day, 600);
            first.setPassExpiry(player, 1_900_000_000_000L);
        }
        try (UsageStore recovered = UsageStore.open(temp, "data/fairplay-retention", "", 3306, "", "", "", "")) {
            PlayerState state = recovered.load(player, day);
            assertNotNull(state);
            assertEquals(600L, state.dailySeconds());
            assertEquals(1_900_000_000_000L, state.passExpiryMillis());
            assertEquals(1_800_000_000_000L, state.firstJoinMillis());
        }
    }

    @Test void dailyCountersAreSeparatedByIndiaLocalDate() throws Exception {
        UUID player = UUID.randomUUID();
        LocalDate dayOne = LocalDate.of(2026, 12, 4);
        try (UsageStore db = UsageStore.open(temp, "data/fairplay-retention", "", 3306, "", "", "", "")) {
            db.loadOrCreate(player, 1_800_000_000_000L, dayOne);
            db.addDailySeconds(player, dayOne, 2700);
            assertEquals(2700L, db.load(player, dayOne).dailySeconds());
            assertEquals(0L, db.load(player, dayOne.plusDays(1)).dailySeconds());
        }
    }
    @Test void missingOrBlankMysqlUrlFallsBackToPersistentH2() throws Exception {
        UUID player = UUID.randomUUID();
        LocalDate day = LocalDate.of(2026, 12, 4);
        try (UsageStore first = UsageStore.openWithUrl(temp, "data/secrets-fallback", null, "", "")) {
            first.loadOrCreate(player, 1_800_000_000_000L, day);
            first.addDailySeconds(player, day, 321);
        }
        try (UsageStore recovered = UsageStore.openWithUrl(temp, "data/secrets-fallback", "   ", "", "")) {
            assertEquals(321L, recovered.load(player, day).dailySeconds());
        }
    }

    @Test void pruneDailyBeforeDeletesOnlyStrictlyOlderBuckets() throws Exception {
        UUID player = UUID.randomUUID();
        LocalDate cutoff = LocalDate.of(2026, 12, 10);
        try (UsageStore db = UsageStore.open(temp, "data/prune-check", "", 3306, "", "", "", "")) {
            db.loadOrCreate(player, 1_800_000_000_000L, cutoff);
            db.addDailySeconds(player, cutoff.minusDays(2), 100);
            db.addDailySeconds(player, cutoff.minusDays(1), 200);
            db.addDailySeconds(player, cutoff, 300);
            db.addDailySeconds(player, cutoff.plusDays(1), 400);

            assertEquals(2, db.pruneDailyBefore(cutoff));
            assertEquals(0L, db.load(player, cutoff.minusDays(2)).dailySeconds());
            assertEquals(0L, db.load(player, cutoff.minusDays(1)).dailySeconds());
            assertEquals(300L, db.load(player, cutoff).dailySeconds());
            assertEquals(400L, db.load(player, cutoff.plusDays(1)).dailySeconds());
            assertThrows(NullPointerException.class, () -> db.pruneDailyBefore(null));
        }
    }

    @Test void openWithUrlRejectsNonMysqlJdbcScheme() {
        assertThrows(java.sql.SQLException.class,
                () -> UsageStore.openWithUrl(temp, "data/rejected", "jdbc:h2:mem:disallowed", "", ""));
    }

}
