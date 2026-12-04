package in.minocraft.fairplay;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CombatLockoutTest {
    @Test void blocksStaffAgainstEitherRecentlyFoughtParticipantForFiveMinutes() {
        CombatLockout lock = new CombatLockout(300);
        UUID staff = UUID.randomUUID(), target = UUID.randomUUID(), other = UUID.randomUUID();
        long now = 1_800_000_000_000L;
        lock.record(staff, now);
        assertFalse(lock.mayModerate(staff, target, now + 299_999));
        assertTrue(lock.mayModerate(staff, target, now + 300_000));
        lock.record(target, now + 400_000);
        assertFalse(lock.mayModerate(other, target, now + 400_001));
    }
}
