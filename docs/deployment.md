# Owner deployment procedure

This document describes a future production deployment. It is not authorization to deploy. Complete every gate in [production-readiness.md](production-readiness.md) and obtain an explicit owner go-ahead first.

## 1. Prepare the host

- Confirm the panel allocation, Java 17 runtime, 2 GiB memory limit, storage quota and supported startup command.
- Use the PandaSpigot 1.8.8 build 226 artifact. `scripts/production-start.sh` downloads it if absent and verifies the pinned SHA-256 before execution.
- Keep JVM heap at 1,300 MiB until real RSS/heap measurements justify a change.
- Configure backups to a separate/off-node filesystem. A second directory on the same 5 GB node is not an independent backup.

## 2. Install server and plugins

- Upload the repository's reviewed server templates as appropriate; do not blindly overwrite generated files from the exact PandaSpigot build.
- First-run each exact plugin artifact to generate its own configuration.
- Install the intended production plugin set with verified platform variants and checksums. Do not assume the CI smoke plugin set equals the final production set.
- FastAsyncWorldEdit legacy is setup-only. Remove it before production startup.
- Keep plugin JARs and generated data under the panel's server root, normally `/home/container`.

## 3. Configure authentication and permissions

- Install AuthMeReloaded 5.6.0 legacy and ProtocolLib 5.4.0.
- Merge `configs/plugins/AuthMe/security-overrides.yml` into the generated `plugins/AuthMe/config.yml`. The fragment is not a full config. Restart and inspect the effective file.
- Configure AuthMe storage and strong random salt/password policy privately.
- Configure LuckPerms storage and execute `configs/plugins/LuckPerms/setup-commands.txt` from console only after reviewing nodes against the actual installed plugins.
- Keep the owner as the only operator. Staff use individual AuthMe accounts and owner-verified Discord account IDs before receiving LuckPerms staff groups.
- Do not enable DiscordSRV's global RequireLink-for-gameplay module as a staff-only verification shortcut.

## 4. Configure FairPlayRetention

- Build the plugin with Java 17 using Maven or retrieve the CI artifact from a verified workflow run on the exact commit.
- Copy `configs/plugins/FairPlayRetention/secrets.example.yml` to the private live data path `plugins/FairPlayRetention/secrets.yml`; replace placeholders and restrict permissions (e.g. mode 600). Never commit the real file.
- Configure either a blank `mysql-url` for persistent H2 or a valid private MySQL JDBC URL. A nonblank but unreachable URL is a startup failure, not an automatic H2 fallback.
- Review `plugins/FairPlayRetention/config.yml` against the desired grace, daily allowance, group names, command labels, combat rules and funding display.
- Integrate payment verification out-of-band before calling the pass-expiry API. Do not trust an unverified client callback.

## 5. Configure Discord

- Merge DiscordSRV fragments into the exact generated config, preserving unrelated channel mappings.
- Use private, separate owner-report, staff-audit, staff-link and console channels as appropriate.
- Keep real bot tokens and webhook URLs in private config/secrets only.
- FairPlayRetention webhook delivery is best-effort; preserve local server/database evidence.

## 6. Startup and maintenance

- Set the panel startup command to `bash /home/container/scripts/production-start.sh` after verifying the script is present and executable.
- Configure routine log maintenance with `bash /home/container/scripts/cron-maintenance.sh`. It rotates logs and preserves `latest.log`; it does not delete backups.
- Do not schedule `scripts/backup-encrypted.sh` while the server is running. Run it only after a verified clean stop, with `SERVER_STOPPED=true`, a separate filesystem, `AGE_RECIPIENT`, and an off-node private age identity.
- Never rely on `scripts/cleanup.sh` as a database or backup retention tool.

## 7. Staging and release

- Use [staging/README.md](../staging/README.md) for local Docker staging.
- Use [docs/authme-live-validation.md](authme-live-validation.md) for actual AuthMe client tests.
- Complete every applicable item in [production-readiness.md](production-readiness.md).
- Perform a real encrypted backup and isolated decrypt/restore.
- Obtain owner review of accounts, permissions, RCON, secrets, recovery and resource limits.
- Merge and deploy are separate decisions. Neither is implied by CI success.
