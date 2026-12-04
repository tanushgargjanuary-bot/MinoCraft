# Production readiness gates

- [ ] Pin exact PandaSpigot binary hash; verify Java 17 startup.
- [ ] Pin plugin release files and checksums; confirm each is the Bukkit/Spigot artifact, not a Fabric/Velocity artifact.
- [ ] Build FairPlayRetention with Java 17 and run mvn clean verify.
- [ ] Confirm CI reports green for the current PR head SHA and artifact exists.
- [ ] Test H2 cold start, stop/restart recovery, corrupt-file handling and backup/restore.
- [ ] Test MySQL connection, invalid credentials, disconnect/reconnect and schema permissions.
- [ ] Verify first-join timestamp persists and trial_vip expires at exactly 72 hours.
- [ ] Verify free allowance starts after grace, accumulates online time only and resets at 00:00 IST.
- [ ] Verify daily limit changes LuckPerms group to restricted without kicking.
- [ ] Verify /ranked, /rematch and /spectate blocked only after the allowance is exhausted.
- [ ] Verify trial_vip/pass command permission nodes and operator bypass are configured correctly.
- [ ] Verify pass expiry through the trusted payment/admin integration.
- [ ] Test five-minute lockout for melee and projectile combat; test /freeze, /mute, /warn and /kick.
- [ ] Verify staff audit and player reports arrive in the correct Discord channels asynchronously.
- [ ] Test report cooldown, invalid inputs and Discord outage handling.
- [ ] Verify /howitworks customization and funding placeholders.
- [ ] Test 1.8.8/1.8.9 clients and supported ViaVersion client matrix.
- [ ] Load test 5, 15 and 30 players; record TPS, MSPT, heap and RSS.
- [ ] Test backup/restore before database maintenance.
- [ ] Confirm container memory exceeds the 1300 MiB heap plus JVM/native overhead.

## Phase 3: operational security

- [ ] Verify the pinned ProtocolLib 5.4.0 release asset (SHA256 ee2e7ab9b5386f2d103081c4d108e61b1035df2ca692b53d6e2409fb1f5caccf) loads on PandaSpigot 1.8.8/Java 17 with AuthMe 5.6.0 legacy. The official Spigot resource lists Minecraft 1.8 among tested major versions; MinoCraft CI smoke and Docker staging must pass before production use.
- [ ] Merge AuthMe overrides into the generated 5.6.0 config; confirm reusable sessions are disabled, ForceSingleSession is enabled, and inventory/tab-completion protection is active.
- [ ] Verify unauthenticated players cannot move, chat, execute non-auth commands, tab-complete, pick up items, open inventories or interact with containers.
- [ ] Test two clients behind the same public IP; confirm a second client cannot inherit an authenticated session.
- [ ] Confirm AuthMe registration throttles and max registrations per IP behave as expected on the exact release; evaluate shared-NAT false positives from the cap of two.
- [ ] Verify staff Discord accounts are linked and owner-verified before LuckPerms staff nodes are granted.
- [ ] Keep only the owner as operator; grant helpers/moderators least-privilege LuckPerms nodes and test punishment caps with real command aliases.
- [ ] Verify staff accounts use unique high-entropy AuthMe passwords, no shared credentials, and an out-of-band recovery procedure.
- [ ] Confirm Discord console forwarding excludes INFO/WARN and join/leave noise; test HTTP 429, 5xx, timeout and invalid webhook behavior.
- [ ] Verify Discord reports and audit events are intentionally dropped during backoff rather than retried in a burst; staff know that delivery is best-effort.
- [ ] Configure a separate off-node backup volume and an AGE recipient; keep the age identity/private key outside the game node.
- [ ] Stop the server cleanly before running scripts/backup-encrypted.sh; verify the archive can be decrypted and restored in an isolated staging directory.
- [ ] Confirm routine cron never deletes backups; retention runs only after a new encrypted backup is published.
- [ ] Test the 5 GB quota with a nearly full disk; verify backup preflight fails safely and does not delete the last known-good backup.
- [ ] Confirm logs rotate while preserving latest.log; monitor disk use and alert before the node reaches its hard quota.
- [ ] Verify staging RCON password is generated privately and is not the compose default; never expose RCON publicly.
- [ ] Confirm staging uses the pinned PandaSpigot build and exact production plugin JARs; empty-plugin boot is not a production compatibility test.
