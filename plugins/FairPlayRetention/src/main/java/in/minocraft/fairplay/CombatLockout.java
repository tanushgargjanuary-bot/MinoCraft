package in.minocraft.fairplay;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class CombatLockout {
    private final Map<UUID, Long> lastCombat = new ConcurrentHashMap<>();
    private final long lockMillis;
    CombatLockout(long lockSeconds) { this.lockMillis = Math.max(1, lockSeconds) * 1000L; }
    void record(UUID player, long nowMillis) { if (player != null) lastCombat.put(player, nowMillis); }
    boolean mayModerate(UUID actor, UUID target, long nowMillis) {
        return !locked(actor, nowMillis) && !locked(target, nowMillis);
    }
    private boolean locked(UUID id, long nowMillis) {
        Long last = id == null ? null : lastCombat.get(id);
        return last != null && nowMillis - last < lockMillis;
    }
}
