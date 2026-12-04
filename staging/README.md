# Local staging

1. Place exact, checksum-verified production plugin JARs in `staging/plugins` (at minimum LuckPerms and FairPlayRetention; add every live plugin).
2. Copy matching server configuration into `staging/server` as needed.
3. Run `docker compose -f docker-compose.staging.yml up -d`.
4. Run `./scripts/check-staging-logs.ps1` in PowerShell.
5. Stop with `docker compose -f docker-compose.staging.yml down`.

The compose file points to the fixed PandaSpigot 1.8.8 build 226 artifact URL and records its expected SHA256. CI verifies that checksum before its headless smoke boot; independently verify the downloaded JAR against the documented SHA256 before treating a local staging run as reproducible. The compose environment variable alone is not a substitute for checking the file bytes.

An empty plugin mount only proves server startup, not production plugin compatibility. Full-stack verification requires exact, checksum-verified plugin JARs to be present. See the root README and `docs/production-readiness.md` for the pinned runtime and remaining launch gates.
