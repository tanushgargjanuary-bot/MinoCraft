# Phase 1 architecture

Single 1.8.8-compatible server instance for 5–15 typical concurrent players, hard cap 30. Void-oriented worlds and conservative chunk/entity limits.

## Compatibility gate
"Paper 1.8.8 + Java 17" is not generic. Pin a maintained fork build, verify its Java 17 startup and test every plugin against that exact build.

## Memory
start.sh uses a 1600 MiB heap. A 2 GiB container also needs metaspace, direct buffers, thread stacks and OS memory. Monitor RSS and OOM events. This heap cap does not guarantee 20 TPS.

## Cracked mode
online-mode=false requires AuthMe. Username identity is not trusted until authenticated. Protect staff accounts and never grant privileged access by username alone.

## Future
Phase 1 remains single-node. Keep service boundaries clean for a future Velocity/Redis migration without adding proxy complexity now.
