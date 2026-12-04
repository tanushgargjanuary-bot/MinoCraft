# Phase 1 architecture

Single 1.8.8-compatible server instance for 5–15 typical concurrent players, hard cap 30. Void-oriented worlds and conservative chunk/entity limits.

## Compatibility gate
"PandaSpigot 1.8.8 build 226 + Java 17" is the pinned runtime. Verify the server checksum and test every plugin against that exact build; compatibility is not generic across all Paper-derived 1.8.8 forks.

## Memory
The launch script and staging compose configuration use a 1300 MiB heap. A 2 GiB container also needs metaspace, direct buffers, thread stacks and OS memory. Monitor RSS and OOM events. This heap cap does not guarantee 20 TPS; load-test at realistic player counts and tune based on MSPT, heap and RSS.

## Cracked mode
online-mode=false requires AuthMe. Username identity is not trusted until authenticated. Protect staff accounts and never grant privileged access by username alone.

## Future
Phase 1 remains single-node. Keep service boundaries clean for a future Velocity/Redis migration without adding proxy complexity now.
