# AuthMeReloaded storage and cracked-mode safety

Set MySQL in the generated config for the exact AuthMeReloaded release. Merge `security-overrides.yml` into the generated config: `settings.restrictions.maxRegPerIp: 2`, `ProtectInventoryBeforeLogIn: true`, and `settings.sessions.enabled: true` with `sessionExpireOnIpChange: true`. Inventory protection requires the compatible PacketEvents dependency. IP changes intentionally force a fresh login; mobile users may be prompted again when carrier NAT changes their address.

Cracked mode requires online-mode=false and makes account identity spoofable without authentication. Require registration/login before gameplay, use a unique random AuthMe salt and strong DB credentials. Never prune AuthMe accounts by directly deleting guessed SQL rows.
