package in.minocraft.fairplay;

public record PlayerState(long firstJoinMillis, long passExpiryMillis, long dailySeconds) {
    public boolean inGrace(long nowMillis, long graceMillis) {
        return nowMillis < firstJoinMillis + graceMillis;
    }
    public boolean hasPass(long nowMillis) {
        return passExpiryMillis > nowMillis;
    }
    public boolean dailyLimitReached(long limitSeconds) {
        return dailySeconds >= limitSeconds;
    }
}
