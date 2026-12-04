package in.minocraft.fairplay;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FpCommandSupportTest {
    @Test void grantIsAllowedOnlyForConsoleOrAdmin() {
        assertTrue(FpCommandSupport.mayGrant(true, false));
        assertTrue(FpCommandSupport.mayGrant(false, true));
        assertFalse(FpCommandSupport.mayGrant(false, false));
    }

    @Test void grantDaysMustBePositiveAndBounded() {
        assertFalse(FpCommandSupport.validDays(0));
        assertTrue(FpCommandSupport.validDays(1));
        assertTrue(FpCommandSupport.validDays(3650));
        assertFalse(FpCommandSupport.validDays(3651));
    }

    @Test void statusReportsGraceFreeAllowanceAndPassExpiry() {
        long now = 1_800_000_000_000L;
        long grace = 72L * 3_600_000L;
        PlayerState trial = new PlayerState(now, 0, 0);
        assertTrue(FpCommandSupport.status("Alex", trial, now, grace, 2700).contains("grace remaining: 72h 0m"));
        PlayerState free = new PlayerState(now - grace, 0, 600);
        assertTrue(FpCommandSupport.status("Alex", free, now, grace, 2700).contains("free Ranked time remaining today: 35m 0s"));
        PlayerState pass = new PlayerState(now - grace, now + 86_400_000L, 2700);
        assertTrue(FpCommandSupport.status("Alex", pass, now, grace, 2700).contains("paid pass expires:"));
    }
}
