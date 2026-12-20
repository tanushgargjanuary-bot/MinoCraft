package in.minocraft.fairplay;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class RetentionAccounting {
    record DailySlice(LocalDate day, long seconds) {}

    private RetentionAccounting() {}

    static boolean isExempt(PlayerState state, long nowMillis, long graceMillis) {
        return state.inGrace(nowMillis, graceMillis) || state.hasPass(nowMillis);
    }

    static boolean isRestricted(PlayerState state, long nowMillis, long graceMillis, long dailyLimitSeconds) {
        return !isExempt(state, nowMillis, graceMillis) && state.dailyLimitReached(dailyLimitSeconds);
    }

    static long eligibleStartMillis(PlayerState state, long fromMillis, long graceMillis) {
        long eligibleFrom = Math.max(fromMillis, state.firstJoinMillis() + graceMillis);
        if (state.passExpiryMillis() > eligibleFrom) {
            eligibleFrom = state.passExpiryMillis();
        }
        return eligibleFrom;
    }

    static long elapsedSeconds(long eligibleFromMillis, long nowMillis) {
        return Math.max(0L, (nowMillis - eligibleFromMillis) / 1000L);
    }

    static List<DailySlice> splitAcrossIstMidnight(long fromMillis, long toMillis, long elapsedSeconds) {
        if (elapsedSeconds <= 0L) {
            return List.of();
        }
        LocalDate fromDay = Instant.ofEpochMilli(fromMillis).atZone(IndiaClock.ZONE).toLocalDate();
        LocalDate toDay = Instant.ofEpochMilli(toMillis).atZone(IndiaClock.ZONE).toLocalDate();
        if (fromDay.equals(toDay)) {
            return List.of(new DailySlice(fromDay, elapsedSeconds));
        }
        long boundary = fromDay.plusDays(1).atStartOfDay(IndiaClock.ZONE).toInstant().toEpochMilli();
        long beforeMidnight = Math.max(0L, (boundary - fromMillis) / 1000L);
        long afterMidnight = Math.max(0L, elapsedSeconds - beforeMidnight);
        List<DailySlice> slices = new ArrayList<>(2);
        if (beforeMidnight > 0L) {
            slices.add(new DailySlice(fromDay, beforeMidnight));
        }
        if (afterMidnight > 0L) {
            slices.add(new DailySlice(toDay, afterMidnight));
        }
        return Collections.unmodifiableList(slices);
    }
}
