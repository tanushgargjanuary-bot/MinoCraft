# Quantum-readiness review

## Finding: outbound TLS in the Java 17 staging runtime

**Disposition: affected; no safe in-repository runtime remediation is established.**

The staging service explicitly uses `itzg/minecraft-server:java17` and sets `JAVA_VERSION: "17"` in `docker-compose.staging.yml`. CI also builds and runs the server with Temurin 17 in `.github/workflows/build.yml`. The plugin uses Java's `HttpClient` (`FairPlayRetention.java`) to send report and moderation webhook requests to configured HTTPS endpoints. Those requests therefore use the Java runtime's TLS implementation; this repository does not configure a hybrid post-quantum TLS key exchange or provide a custom JDK/crypto-provider build.

Changing a compose tag alone would not establish quantum-safe TLS. The pinned PandaSpigot 1.8.8 server and plugin set are validated against Java 17, and this repository contains no compatibility evidence for a different runtime or an alternative TLS provider. A runtime/provider change could break server or plugin startup and would still need confirmation that the actual outbound TLS connections negotiate a hybrid post-quantum key exchange. Consequently, this review makes no runtime or TLS configuration change.

Before claiming remediation, validate an alternative runtime/provider against the pinned server and complete plugin set, then verify the negotiated key exchange for the actual outbound endpoints. Until then, treat outbound TLS confidentiality as not post-quantum-ready. This finding is about outbound TLS; it does not assess the separate Minecraft 1.8.8 login protocol.
