# Production readiness gates

- [ ] Pin exact server fork and verify Java 17 startup.
- [ ] Pin plugin releases; record source, checksum and license.
- [ ] Generate config using those builds and validate every option.
- [ ] Test 1.8.8/1.8.9 and supported ViaVersion client matrix.
- [ ] Load test 5, 15 and 30 players; record TPS, MSPT, heap and RSS.
- [ ] Verify AuthMe IP cap, throttling and reconnect edge cases.
- [ ] Verify LuckPerms MySQL and DB recovery.
- [ ] Verify PvP ranked-session API before enabling timer.
- [ ] Integrate staff combat guard into each actual moderation command provider.
- [ ] Test Discord report cooldown, error filters and outage handling.
- [ ] Test backup/restore before DB maintenance.
- [ ] Confirm container memory exceeds heap plus JVM/native overhead.
