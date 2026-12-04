# AuthMeReloaded storage and cracked-mode safety

Set MySQL in the generated config for the exact AuthMeReloaded release. Merge `security-overrides.yml` into the generated config: `settings.restrictions.maxRegPerIp: 2`, `ProtectInventoryBeforeLogIn: true`, and `settings.sessions.enabled: false`. Disabling reusable sessions forces a password login on every connection; this is intentional for a cracked server because an IP-bound session can be reused by another person behind the same NAT. Keep `sessionExpireOnIpChange: true` as defense-in-depth if sessions are ever explicitly re-enabled.

Inventory protection requires the compatible PacketEvents dependency. Verify the exact AuthMe 5.6.0 generated key paths in staging before merging the fragment; do not replace the generated config with this partial file.

Cracked mode (`online-mode=false`) makes Minecraft usernames spoofable until AuthMe authenticates them. Require registration/login before gameplay and protect inventory, movement, commands and chat before authentication. Use a unique random AuthMe salt, strong unique passwords and strong database credentials. Do not share staff passwords or sessions. Never prune AuthMe accounts by directly deleting guessed SQL rows.
