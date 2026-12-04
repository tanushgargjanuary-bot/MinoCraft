package in.minocraft.fairplay;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class IndiaClockTest {
    @Test void dailyBoundaryUsesMidnightIstNotUtcOrHostTimezone() {
        Clock utc = Clock.fixed(Instant.parse("2026-12-03T18:35:00Z"), ZoneOffset.UTC);
        IndiaClock india = new IndiaClock(utc);
        assertEquals(LocalDate.of(2026, 12, 4), india.today());
    }

    @Test void graceExpiresAtExactlyThreeDays() {
        long first = 1_800_000_000_000L;
        PlayerState state = new PlayerState(first, 0, 0);
        assertTrue(state.inGrace(first + 3 * 86_400_000L - 1, 3 * 86_400_000L));
        assertFalse(state.inGrace(first + 3 * 86_400_000L, 3 * 86_400_000L));
    }
}
