# DiscordSRV account linking

DiscordSRV's normal account-link feature (the /discord link flow) is available without enabling
the separate RequireLink-for-gameplay module. Use that flow to verify staff Discord identities,
then grant staff permissions only after an owner checks the linked Discord account.

Do not set `modules/linking.yml` `Enabled: true` merely to verify staff: that option is the
RequireLink-for-gameplay gate and applies to ordinary players too. It would turn Discord linking
into a global join requirement, not a staff-only check. Keep that gate disabled unless a separate
all-player linking policy is explicitly approved.

Do not treat a Minecraft username or a Discord display name as proof of identity. Verify the
Discord account ID through DiscordSRV's linked-account data before granting LuckPerms staff nodes.
