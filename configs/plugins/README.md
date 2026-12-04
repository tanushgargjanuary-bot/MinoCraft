# Plugin configuration policy

These are templates and integration notes, not guaranteed drop-in YAML for every plugin build. First-run the exact pinned plugin release in staging and validate generated config keys before production.

Never commit tokens, database credentials, webhook URLs, AuthMe salts or owner IDs. Inject secrets through private panel configuration.

Use external MySQL/MariaDB for LuckPerms and AuthMe where supported. Verify the selected PvP plugin's own ELO/kit storage independently; do not assume it shares either database.
