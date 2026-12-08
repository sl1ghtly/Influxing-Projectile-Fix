# Influxing Projectile Fix V1.1

A targeted Folia workaround for remote player-owned arrow Warden disablers. It bridges the shrieker warning cooldown for remote owners; it is not a general projectile ownership fix.

## Compatibility
Targeted builds: Folia 1.21.11 #14 (Java 21+), 26.1.2 #8, 26.2 #7 beta, 26.3 #30 (Java 25+). Static linkage checked; live startup and gameplay tests pending. Install only one JAR. Universal supports all four; version-specific JARs reject other versions.

## Installation
Place the release JAR in `plugins/` and restart the server. No client mod is required.

## Configuration
- `cosmetic-feedback`: true by default.
- `debug`: false by default.
- `/projectilefix status <player>`: operator diagnostics.

Cosmetic feedback plays both angry Warden sounds after 90 ticks, in Master category, volume 8, pitch 0.5, for players within 32 blocks. Client volume and attenuation still apply. Large-server performance is untested. Arrow despawn settings are not changed.

## Building
Compile `src/ProjectileFix.java` with `javac --release 21 -proc:none` using the patched Folia 1.21.11 server and runtime libraries on the classpath. Package compiled classes and the contents of `resources/` into a JAR.

V1.1 adapts the tracker getter to both Optional and direct return types. All variants are compiled against the 1.21.11 baseline; version-specific variants differ by their version guard, not by gameplay logic. Run `bash build.sh /path/to/folia-1.21.11` to reproduce all five. `check.py` performs a static member-reference check against an extracted server runtime; it is not a runtime test.

## V1.1 Startup Compatibility Verification

Both the universal JAR and the corresponding version-specific
JAR were tested on the following genuine Folia server builds.

| Minecraft version | Folia build | Universal JAR | Version-specific JAR |
|---|---|---|---|
| 1.21.11 | 14 | PASS | PASS |
| 26.1.2 | 8 Stable | PASS | PASS |
| 26.2 | 7 Beta | PASS | PASS |
| 26.3 | 30 Stable | PASS | PASS |

All eight startup tests completed successfully using Java 25,
including plugin initialization and graceful server shutdown.

These results verify startup compatibility. Full in-game
functional regression testing of V1.1 remains pending.

The universal JAR is the recommended download. Version-specific
JARs are provided as alternatives.

Install only one Projectile Fix JAR per server.
