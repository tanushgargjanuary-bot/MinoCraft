# Plugin configuration policy

These files are templates, fragments and integration notes, not guaranteed drop-in configuration for every plugin build. First-run the exact pinned plugin release in isolated staging, inspect its generated config, merge only the relevant overrides, restart and verify the effective values.

## Secrets

Never commit tokens, database credentials, webhook URLs, AuthMe salts, owner IDs or private age identities. Use private panel configuration or a server-root/plugin-data secrets file with restrictive permissions. Example files must contain placeholders only.

FairPlayRetention has a specific secrets lookup order documented in [its README](../../plugins/FairPlayRetention/README.md): `configs/plugins/FairPlayRetention/secrets.yml` relative to the server root is checked first, then the plugin data folder. Do not keep conflicting copies.

## Storage

Use external MySQL/MariaDB for LuckPerms and AuthMe where supported and operationally appropriate. FairPlayRetention supports persistent H2 by default and optional MySQL through its private secrets file. Verify each plugin's storage and backup/recovery independently.

Verify the selected PvP plugin's own ELO/kit storage independently; do not assume it shares the AuthMe, LuckPerms or FairPlayRetention database.
