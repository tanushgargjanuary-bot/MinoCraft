package in.minocraft.fairplay;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

final class IndiaClock {
    static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private final Clock clock;
    IndiaClock() { this(Clock.system(ZONE)); }
    IndiaClock(Clock clock) { this.clock = clock.withZone(ZONE); }
    LocalDate today() { return LocalDate.now(clock); }
    long millis() { return clock.millis(); }
}
