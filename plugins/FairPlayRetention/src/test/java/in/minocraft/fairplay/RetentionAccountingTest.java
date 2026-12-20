package in.minocraft.fairplay;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RetentionAccountingTest {
    private static final long GRACE_MILLIS = 3L * 86_400_000L;
    private static final long DAILY_LIMIT_SECONDS = 2_700L;

    @Test void exemptAndRestrictedFollowGracePassAndDailyLimitPrecedence() {
        long now = 1_800_000_000_000L;

        PlayerState inGraceOverLimit = new PlayerState(now - 1_000L, 0L, DAILY_LIMIT_SECONDS);
        assertTrue(RetentionAccounting.isExempt(inGraceOverLimit, now, GRACE_MILLIS));
        assertFalse(RetentionAccounting.isRestricted(inGraceOverLimit, now, GRACE_MILLIS, DAILY_LIMIT_SECONDS));

        PlayerState activePassOverLimit = new PlayerState(now - GRACE_MILLIS, now + 60_000L, DAILY_LIMIT_SECONDS + 300L);
        assertTrue(RetentionAccounting.isExempt(activePassOverLimit, now, GRACE_MILLIS));
        assertFalse(RetentionAccounting.isRestricted(activePassOverLimit, now, GRACE_MILLIS, DAILY_LIMIT_SECONDS));

        PlayerState freeUnderLimit = new PlayerState(now - GRACE_MILLIS, now, DAILY_LIMIT_SECONDS - 1L);
        assertFalse(RetentionAccounting.isExempt(freeUnderLimit, now, GRACE_MILLIS));
        assertFalse(RetentionAccounting.isRestricted(freeUnderLimit, now, GRACE_MILLIS, DAILY_LIMIT_SECONDS));

        PlayerState freeAtLimit = new PlayerState(now - GRACE_MILLIS, now - 1L, DAILY_LIMIT_SECONDS);
        assertFalse(RetentionAccounting.isExempt(freeAtLimit, now, GRACE_MILLIS));
        assertTrue(RetentionAccounting.isRestricted(freeAtLimit, now, GRACE_MILLIS, DAILY_LIMIT_SECONDS));
    }

    @Test void eligibleStartUsesLatestOfFromMillisGraceEndAndPassExpiry() {
        long firstJoin = 1_800_000_000_000L;
        long graceEnd = firstJoin + GRACE_MILLIS;

        PlayerState graceDominates = new PlayerState(firstJoin, graceEnd - 10_000L, 0L);
        assertEquals(graceEnd, RetentionAccounting.eligibleStartMillis(graceDominates, firstJoin + 5_000L, GRACE_MILLIS));

        PlayerState passDominates = new PlayerState(firstJoin, graceEnd + 60_000L, 0L);
        assertEquals(graceEnd + 60_000L, RetentionAccounting.eligibleStartMillis(passDominates, graceEnd + 5_000L, GRACE_MILLIS));

        PlayerState fromMillisDominates = new PlayerState(firstJoin, graceEnd + 60_000L, 0L);
        assertEquals(graceEnd + 120_000L, RetentionAccounting.eligibleStartMillis(fromMillisDominates, graceEnd + 120_000L, GRACE_MILLIS));
    }

    @Test void elapsedSecondsTruncatesSubSecondsAndClampsNegativeDeltas() {
        assertEquals(0L, RetentionAccounting.elapsedSeconds(10_000L, 9_500L));
        assertEquals(0L, RetentionAccounting.elapsedSeconds(10_000L, 10_999L));
        assertEquals(5L, RetentionAccounting.elapsedSeconds(10_000L, 15_999L));
    }

    @Test void splitAcrossIstMidnightKeepsSameIstDayEvenWhenUtcDateDiffers() {
        long from = ZonedDateTime.of(2026, 12, 5, 1, 30, 0, 0, IndiaClock.ZONE).toInstant().toEpochMilli();
        long to = ZonedDateTime.of(2026, 12, 5, 2, 30, 0, 0, IndiaClock.ZONE).toInstant().toEpochMilli();

        List<RetentionAccounting.DailySlice> slices = RetentionAccounting.splitAcrossIstMidnight(from, to, 3_600L);
        assertEquals(List.of(new RetentionAccounting.DailySlice(LocalDate.of(2026, 12, 5), 3_600L)), slices);
    }

    @Test void splitAcrossIstMidnightSplitsSecondsAcrossDayBoundary() {
        long from = ZonedDateTime.of(2026, 12, 4, 23, 59, 30, 0, IndiaClock.ZONE).toInstant().toEpochMilli();
        long to = ZonedDateTime.of(2026, 12, 5, 0, 0, 30, 0, IndiaClock.ZONE).toInstant().toEpochMilli();

        List<RetentionAccounting.DailySlice> slices = RetentionAccounting.splitAcrossIstMidnight(from, to, 60L);
        assertEquals(List.of(
                new RetentionAccounting.DailySlice(LocalDate.of(2026, 12, 4), 30L),
                new RetentionAccounting.DailySlice(LocalDate.of(2026, 12, 5), 30L)
        ), slices);
    }

    @Test void splitAcrossIstMidnightHandlesZeroElapsedAndSingleSidedBoundaries() {
        long beforeMidnight = ZonedDateTime.of(2026, 12, 4, 23, 59, 59, 500_000_000, IndiaClock.ZONE).toInstant().toEpochMilli();
        long afterMidnight = ZonedDateTime.of(2026, 12, 5, 0, 0, 10, 500_000_000, IndiaClock.ZONE).toInstant().toEpochMilli();

        assertTrue(RetentionAccounting.splitAcrossIstMidnight(beforeMidnight, afterMidnight, 0L).isEmpty());
        assertTrue(RetentionAccounting.splitAcrossIstMidnight(beforeMidnight, afterMidnight, -5L).isEmpty());

        List<RetentionAccounting.DailySlice> onlyNextDay = RetentionAccounting.splitAcrossIstMidnight(beforeMidnight, afterMidnight, 11L);
        assertEquals(List.of(new RetentionAccounting.DailySlice(LocalDate.of(2026, 12, 5), 11L)), onlyNextDay);

        long early = ZonedDateTime.of(2026, 12, 4, 23, 58, 0, 0, IndiaClock.ZONE).toInstant().toEpochMilli();
        long justAfter = ZonedDateTime.of(2026, 12, 5, 0, 0, 0, 0, IndiaClock.ZONE).toInstant().toEpochMilli();
        List<RetentionAccounting.DailySlice> onlyPrevDay = RetentionAccounting.splitAcrossIstMidnight(early, justAfter, 120L);
        assertEquals(List.of(new RetentionAccounting.DailySlice(LocalDate.of(2026, 12, 4), 120L)), onlyPrevDay);
    }
}
