# AuthMeReloaded storage and cracked-mode safety

Set storage in the generated config for the exact AuthMeReloaded release. Merge [security-overrides.yml](AuthMe/security-overrides.yml) into the generated config; it is not a complete replacement.

The Phase 3 fragment explicitly disables reusable sessions, blocks unauthenticated chat and movement, enforces one active session per username, caps registrations at two per source IP, protects inventory, denies tab completion and requires authentication before gameplay.

The schema was checked against the upstream AuthMeReloaded 5.6.0 tagged generated config. For this exact legacy release, `ProtectInventoryBeforeLogIn` and `DenyTabCompleteBeforeLogin` require **ProtocolLib**, not PacketEvents. The 5.6.0 generated config does not define `sessionExpireOnIpChange`; do not add that unsupported key. `ForceSingleSession` is a separate same-account concurrent-session control and is explicitly enabled. Reusable IP sessions remain disabled, so each connection must authenticate.

`maxRegPerIp: 2` is a deliberate anti-abuse cap, but it is per source IP. Households, schools, mobile carriers and other shared-NAT groups can hit it collectively. Review the cap against the expected player base before launch.

Cracked mode (`online-mode=false`) makes Minecraft usernames spoofable until AuthMe authenticates them. Keep registration/login enforcement enabled. Validate on the exact 5.6.0 legacy JAR that unauthenticated players cannot move, chat, use non-auth commands, tab-complete, access inventory, pick up items, open inventories or interact with containers. Use unique random AuthMe salts, strong unique passwords and strong database credentials. Do not share staff passwords or sessions. Never prune AuthMe accounts by directly deleting guessed SQL rows.

Use [the live AuthMe test plan](../../docs/authme-live-validation.md). CI plugin-load success does not prove these behaviours.
