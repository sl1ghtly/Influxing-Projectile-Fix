# Influxing Projectile Fix V1.0

A targeted Folia workaround for remote player-owned arrow Warden disablers. It bridges the shrieker warning cooldown for remote owners; it is not a general projectile ownership fix.

## Compatibility
Folia 1.21.11 build 14; Java 21+. Other versions are untested.

## Installation
Place the release JAR in `plugins/` and restart the server. No client mod is required.

## Configuration
- `cosmetic-feedback`: true by default.
- `debug`: false by default.
- `/projectilefix status <player>`: operator diagnostics.

Cosmetic feedback plays both angry Warden sounds after 90 ticks, in Master category, volume 8, pitch 0.5, for players within 32 blocks. Client volume and attenuation still apply. Large-server performance is untested. Arrow despawn settings are not changed.

## Building
Compile `src/ProjectileFix.java` with `javac --release 21 -proc:none` using the matching patched Folia server and runtime libraries on the classpath. Package compiled classes and the contents of `resources/` into a JAR.
