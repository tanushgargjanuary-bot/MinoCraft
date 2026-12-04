package in.minocraft.fairplay;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

final class FpCommandSupport {
    private static final DateTimeFormatter EXPIRY = DateTimeFormatter.ofPattern("dd MMM uuuu HH:mm 'IST'")
            .withZone(ZoneId.of("Asia/Kolkata"));
    private FpCommandSupport() {}

    static boolean mayGrant(boolean console, boolean hasAdminPermission) {
        return console || hasAdminPermission;
    }

    static boolean validDays(int days) {
        return days >= 1 && days <= 3650;
    }

    static String status(String name, PlayerState state, long now, long graceMillis, long dailyLimitSeconds) {
        if (state == null) return name + " has no FairPlayRetention record yet.";
        if (state.hasPass(now)) return name + " paid pass expires: " + EXPIRY.format(Instant.ofEpochMilli(state.passExpiryMillis()));
        if (state.inGrace(now, graceMillis)) {
            long left = Math.max(0, state.firstJoinMillis() + graceMillis - now);
            return name + " grace remaining: " + (left / 3_600_000) + "h " + ((left / 60_000) % 60) + "m";
        }
        long remaining = Math.max(0, dailyLimitSeconds - state.dailySeconds());
        return name + " free Ranked time remaining today: " + (remaining / 60) + "m " + (remaining % 60) + "s (IST; resets 00:00)";
    }
}
