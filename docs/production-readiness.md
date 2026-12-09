# Production readiness gates

**Rule:** An unchecked item is unverified. Do not mark a gate complete from documentation, a config template, or a plugin-load log alone. Record exact environment, artifact versions, test result, date/time, tester and evidence. If a gate is not applicable, document the reason and owner approval.

## A. Build and artifact integrity

- [x] Maven `clean verify` passes on Java 17 for the current commit.
- [x] Current PR head SHA has green build, server-smoke and staging-e2e jobs.
- [ ] FairPlayRetention artifact is retrieved from the exact tested commit and its checksum recorded in the release record.
- [ ] PandaSpigot 1.8.8 build 226 checksum is verified on the target host.
- [ ] Every production plugin JAR has an exact version, source URL, platform variant and SHA-256 recorded.
- [ ] Full intended production plugin set loads together on the pinned server/Java combination; no unreviewed load exceptions.
- [ ] Any setup-only plugin (including legacy FAWE) is absent from production runtime.

Recorded evidence for the first two A gates (tester: GitHub Actions, ubuntu-latest, Temurin 17, 2026-12-09):

- Workflow [47335769587](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47335769587) on Phase 3 head `5111acf650e5d29c256af52b0b43d8e4d8dec923` (squash-merged to main as `4a533a9`): build (including `mvn clean verify` and `FairPlayRetention.jar` upload), server-smoke and staging-e2e all passed.
- Workflow [48411875763](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/48411875763) on main `4a533a9` after the Phase 3 merge: build, staging-e2e and server-smoke all passed.
- These attest to those exact SHAs only. Any later commit requires a fresh green run before the gates can be claimed for it.

## B. Runtime and capacity

- [ ] Target panel runtime is Java 17 and matches the tested server artifact.
- [ ] Host memory limit is at least 2 GiB; JVM heap remains 1,300 MiB unless measurements justify another value.
- [ ] Load test at 5, 15 and 30 concurrent players; record TPS, MSPT, heap, RSS, CPU and disk.
- [ ] Confirm no OOM kill, prolonged GC pause or sustained tick degradation at the intended player cap.
- [ ] Test 1.8.8 and 1.8.9 clients and explicitly list supported ViaVersion clients.
- [ ] Review view distance, entity/chunk limits and world configuration against the actual map/game modes.

## C. Cracked-mode authentication and staff identity

- [ ] Generate AuthMe config from the exact AuthMe 5.6.0 legacy JAR; merge `configs/plugins/AuthMe/security-overrides.yml` (do not replace the generated config).
- [ ] Inspect the effective AuthMe config after restart: reusable sessions disabled, ForceSingleSession enabled, chat/movement blocked, registration forced, inventory protection enabled, tab-completion denial enabled.
- [ ] Confirm ProtocolLib 5.4.0 is installed and checksum-verified for AuthMe 5.6.0 legacy packet protections.
- [ ] Complete every applicable test in [authme-live-validation.md](authme-live-validation.md) with two disposable clients behind the same public IP.
- [ ] Verify unauthenticated users cannot move, chat, execute non-auth commands, tab-complete, pick up items, access inventory, open containers or interact with protected blocks.
- [ ] Verify reconnect requires authentication and same-account session behaviour matches policy.
- [ ] Review `maxRegPerIp=2` against shared-NAT households, schools and carrier-grade mobile networks; document final policy.
- [ ] Use unique high-entropy passwords for staff AuthMe accounts; no shared accounts/passwords.
- [ ] Keep operator access owner-only; review `ops.json` and panel access.
- [ ] Owner verifies each staff member's linked Discord account ID before LuckPerms staff group assignment.
- [ ] Test helper/moderator permission nodes and actual punishment command aliases/duration syntax.

## D. FairPlayRetention and persistence

- [ ] Verify first-join timestamp persistence and exact 72-hour trial expiry.
- [ ] Verify online-only daily accounting and reset at 00:00 Asia/Kolkata, including IST midnight boundary.
- [ ] Verify 45-minute default allowance and restricted transition without kicking.
- [ ] Verify ranked/rematch/spectate gating and unranked availability using actual registered command labels.
- [ ] Verify pass expiry with a trusted payment/admin integration; payment integration is not supplied by this repository.
- [ ] Test H2 cold start, restart recovery, corrupt-file failure behaviour and isolated restore.
- [ ] If MySQL is used, test valid/invalid credentials, reconnect, schema permissions and database backup/restore.
- [ ] Confirm no silent fallback to H2 when a nonblank MySQL URL is unreachable.

## E. Discord and audit delivery

- [ ] Verify report and staff webhook destinations are separate, private and correctly permissioned.
- [ ] Exercise HTTP 429, 5xx, timeout, transport failure and malformed/invalid webhook response.
- [ ] Verify backoff and drop-on-overload behaviour does not create a request burst or unbounded queue.
- [ ] Confirm local logs/database preserve the evidence needed when Discord delivery fails.
- [ ] Verify DiscordSRV console forwarding excludes INFO/WARN and join/leave noise.
- [ ] Verify staff account linking does not accidentally enable global RequireLink-for-gameplay.

## F. Backups, disk quota and recovery

- [ ] Mount a genuinely separate/off-node backup filesystem; confirm it is not the same device as the server volume.
- [ ] Configure an age recipient; keep the private age identity outside the game node and outside Git.
- [ ] Stop the server cleanly and verify the Java process has exited before setting `SERVER_STOPPED=true`.
- [ ] Create a real age-encrypted backup and record its checksum/size.
- [ ] Decrypt and restore the backup into an isolated staging directory; verify world, plugin, AuthMe and database data.
- [ ] Simulate near-full 5 GB server and backup volumes; verify fail-closed behaviour and preservation of last-known-good backups.
- [ ] Verify routine cron rotates logs, preserves `latest.log`, and never prunes backups.
- [ ] Confirm backup retention occurs only after a new encrypted archive has been successfully published.

## G. Owner release approval

- [ ] Owner reviews AuthMe, LuckPerms, operator list, staff identities, Discord channels, RCON, secrets and recovery access.
- [ ] Owner reviews unresolved risks and accepts any explicitly documented residual risks.
- [ ] Current PR head and CI evidence are rechecked immediately before merge.
- [ ] Explicit owner approval to merge is recorded.
- [ ] Production deployment has a separate explicit owner approval and rollback window.
- [ ] Post-deploy smoke, monitoring and recovery contact are ready.

## Known limitations of existing automation

- CI server smoke proves pinned artifacts load on the headless PandaSpigot instance; it does not prove live player security or capacity.
- Docker staging E2E checks AuthMe/ProtocolLib enablement, H2 startup, RCON and a LuckPerms transition. It currently does not apply the AuthMe override fragment or connect a client.
- `scripts/test-backup-encrypted.sh` uses a fake `age` command. It is a guardrail test, not cryptographic or restore evidence.
- `scripts/backup-encrypted.sh` relies on an operator assertion for clean shutdown and cannot independently prove the server process has stopped.
- Discord delivery is best-effort, not a durable audit queue.
