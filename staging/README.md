# Local staging

1. Place exact, checksum-verified production plugin JARs in staging/plugins (at minimum LuckPerms and FairPlayRetention; add every live plugin).
2. Copy matching server configuration into staging/server as needed.
3. Run docker compose -f docker-compose.staging.yml up -d.
4. Run ./scripts/check-staging-logs.ps1 in PowerShell.
5. Stop with docker compose -f docker-compose.staging.yml down.

The compose file uses the PandaSpigot 1.8.8 latest-build endpoint, not an immutable artifact. Hash the downloaded server JAR and replace the URL with a pinned internal artifact before treating staging as reproducible. An empty plugin mount only proves server startup, not production plugin compatibility. Full-stack verification requires exact plugin JARs to be present.
