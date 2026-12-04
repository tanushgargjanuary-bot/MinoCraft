# FairPlayRetention

Java 17 plugin targeting Spigot API 1.8.8 and LuckPerms API 5.4.

Implemented: /howitworks; /report validation and 60-second cooldown; async Discord webhook via FAIRPLAY_DISCORD_WEBHOOK; daily ranked-seconds store; LuckPerms transition to restricted after the configured threshold; public mayModerate(actor,target) guard for a moderation adapter.

Not yet complete:
- Ranked accounting remains disabled until an adapter for the pinned StrikePractice/Duels API exists.
- mayModerate does not intercept third-party commands without their adapter.
- Grace-period assignment, payment verification and staff audit event adapter remain future integration tasks.
- The starter usage store is a local properties file; replace with tested SQL before multi-instance use.

Build with mvn verify. GitHub Actions uploads the JAR artifact. Tag fairplayretention-vX.Y.Z to create a GitHub release.
