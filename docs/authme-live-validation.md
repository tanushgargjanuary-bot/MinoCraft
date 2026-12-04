# AuthMe live staging validation

This procedure validates the AuthMe 5.6.0 legacy security boundary on the actual PandaSpigot 1.8.8 / Java 17 staging stack. CI plugin-load checks are not a substitute.

## Preconditions

- Use an isolated, disposable staging instance. Do not run abuse tests on production or with real player accounts.
- Install the exact pinned PandaSpigot, AuthMe 5.6.0 legacy, and ProtocolLib 5.4.0 artifacts. Verify the ProtocolLib SHA-256 against the pin in `scripts/e2e-staging-test.sh`.
- Install the complete intended production plugin set, or record every omitted plugin and integration.
- Start AuthMe once so it generates its version-specific `plugins/AuthMe/config.yml`. Merge `configs/plugins/AuthMe/security-overrides.yml` into that generated file; do not replace the generated file with the fragment.
- Before testing, inspect the effective on-disk config and record these values: `sessions.enabled=false`, `restrictions.allowChat=false`, `restrictions.allowMovement=false`, `restrictions.ForceSingleSession=true`, `restrictions.maxRegPerIp=2`, `restrictions.ProtectInventoryBeforeLogIn=true`, `restrictions.DenyTabCompleteBeforeLogin=true`, and `registration.force=true`.
- Restart the server after config changes. Confirm AuthMe and ProtocolLib enable without errors. Keep RCON private and collect `latest.log`.
- Prepare two Minecraft clients on the same public egress IP, plus disposable account names. Do not share passwords or include them in evidence.

## Test matrix

| ID | Test | Expected result | Evidence |
|---|---|---|---|
| A1 | Join with a fresh, unauthenticated account | Player remains unauthenticated; login/register flow is available | Client recording or screenshots and server log |
| A2 | Attempt movement, chat, and ordinary gameplay commands before login | Movement and chat are blocked; non-auth commands are denied | Record each action/result |
| A3 | Attempt tab completion before login | Protected command/player suggestions are not exposed | Client recording |
| A4 | Attempt item pickup, inventory interaction, opening a player inventory, and opening/interacting with a chest/container before login | Protected inventory and container actions are blocked | Client recording |
| A5 | Register and authenticate, then repeat A2–A4 | Normal allowed gameplay resumes after successful authentication | Client recording and server log |
| A6 | Disconnect and reconnect the same account | No reusable IP session silently authenticates the player; a fresh login is required | Client recording and AuthMe log |
| A7 | Authenticate account A on client 1, then attempt account A on client 2 | Only one active authenticated session for account A remains; record which client is disconnected/retained | Both client recordings and server log |
| A8 | From the same public IP, register two distinct disposable accounts | Both registrations should succeed under the configured cap | Both client results |
| A9 | From the same public IP, attempt a third distinct registration | Registration should be denied by the per-IP cap | Client result and AuthMe log |
| A10 | Log in to two distinct accounts from the same public IP | Sessions remain separate; one account must not inherit the other's authenticated state | Both client recordings |

## Pass/fail rules

- Any unauthenticated movement, chat, command execution outside the explicitly allowed AuthMe command set, tab-completion disclosure, pickup, inventory access, or container interaction is a **fail**.
- Any reconnect that bypasses the required login is a **fail**.
- If two clients can remain authenticated as the same account concurrently, the session-isolation test is a **fail**.
- A distinct account on the same public IP must not inherit another account's session. A failure here is a **fail**.
- The third registration denial is expected with `maxRegPerIp=2`, but this policy can reject legitimate users behind household, school, or carrier-grade NAT. If the server's audience commonly shares public IPs, revisit the cap before launch rather than treating the denial as an AuthMe defect.
- Any missing ProtocolLib, missing/ignored config key, plugin exception, or inconclusive client observation is **not passed**. Repeat after correcting the setup.

## Evidence record

Record the staging build and plugin versions/hashes, effective AuthMe config (redact secrets), public-IP test topology (do not publish the IP), test account aliases, timestamps in IST, each test result, relevant log excerpts, and tester. Delete disposable accounts and reset the staging world/data after testing.

Do not mark the production-readiness checklist complete until all applicable tests have explicit pass evidence. This procedure is a test plan, not evidence that testing has already occurred.
