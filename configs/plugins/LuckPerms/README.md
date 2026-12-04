# LuckPerms production setup

Target: LuckPerms Bukkit 5.4.145 on PandaSpigot 1.8.8 / Java 17.

Run commands in setup-commands.txt from server console after LuckPerms first starts. This is an ordered console command script, not a LuckPerms database export. Review permission nodes against the exact moderation, vanish, queue, cosmetic and arena plugins installed.

## Access model

- default: 45 minutes of Ranked time per IST day after the 72-hour grace. FairPlayRetention enforces this quota.
- trial_vip: automatically assigned for the first 72 hours; full QoL and ranked command exemptions.
- restricted: assigned after daily allowance is exhausted. Unranked FFA remains available; ranked, rematch and spectate are gated.
- supporter: granted by /fp grant <player> <days>; full QoL, priority queue and cosmetic effects only.
- helper: support/moderation permissions with explicit denials for ban, kick, LuckPerms administration and operator commands.
- mod: helper permissions plus kick, freeze and temporary ban capability. A 24-hour maximum temp-ban duration must also be configured in the punishment plugin; LuckPerms cannot impose duration ceilings. Likewise, set the punishment plugin's maximum mute duration to 30 minutes for helpers; the permission node alone cannot enforce a duration cap.

## Operational notes

1. FairPlayRetention pass-group defaults to supporter.
2. Group weights: default 1, restricted 5, trial_vip 20, supporter 30, helper 50, mod 60.
3. Prefixes are colored and non-P2W. Confirm your chat formatter displays LuckPerms prefixes.
4. Permission namespaces vary by plugin. Replace EssentialsX-style and queue/cosmetic nodes where your installed plugins differ.
5. Never grant fairplayretention.bypass to ordinary ranks. Keep fairplay.admin owner-only.
6. Supporter must not grant stronger weapons, damage, kits or competitive matchmaking advantages.
