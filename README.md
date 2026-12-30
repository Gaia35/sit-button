# Sit Button

A small Fabric mod for Minecraft 1.21.11.

Press one key to sit down in place. Press it again to stand up. It is a
toggle, not a hold: crouching is not used at all.

## The key

- Default key: **V**
- Category in the Controls menu: **Sit Button** (its own category)
- Change it in Options -> Controls -> Key Binds -> **Sit Button** -> **Sit / Stand**

## What it does

- Press the key once: you sit down where you stand. You cannot walk. Your
  body and your camera use the normal riding pose, the same pose you have in
  a boat or a minecart. Other players see you sitting in that pose in third
  person.
- Press the key again: you stand up and can walk again.
- Pressing sneak while seated also stands you up (normal riding behavior).
- If you die, leave the game, or the seat disappears, you are back on your
  feet cleanly. Seats with nobody in them are removed automatically.

## How it works

The server spawns an invisible, push-free, gravity-free "seat" entity at the
block you stand on and makes your player ride it. The game already knows how
to sit a passenger on a vehicle, so the pose, camera, and third-person view
come from vanilla riding code. The seat never moves. Standing up removes the
seat.

Because the player is a passenger, the server treats movement as vehicle
movement and does not apply normal walking checks. This means no false
"moved too quickly" kicks.

The key press is sent to the server as a small packet, and the server decides
whether to sit or stand. This keeps singleplayer, LAN, and servers in sync.

## Requirements

- Minecraft 1.21.11
- Fabric Loader 0.16.10 or newer
- Fabric API 0.141.3+1.21.11 or newer
- Java 21

## Install on the client

1. Install Fabric Loader for Minecraft 1.21.11.
2. Put `fabric-api-0.141.3+1.21.11.jar` in your `mods` folder.
3. Put `sitbutton-1.0.0.jar` in your `mods` folder.
4. Start the game with the Fabric profile.

## Singleplayer and LAN

Singleplayer and "Open to LAN" run the mod's server code inside your game,
so the mod only has to be installed on your client.

## Servers

**The mod must be installed on the server too**, along with Fabric API. The
server spawns the seat and owns the sitting state, so a server without the
mod cannot sit players.

- Paper, Spigot, or vanilla servers: not supported. They do not run Fabric
  mods. On such a server the key press is ignored and you stay standing.
- A Fabric server with Sit Button and Fabric API: works for any player who
  also has the mod on their client. Players without the mod can still join
  and play normally, but they cannot sit and will not see a custom seat.
- No config file is needed. The mod has no options besides the key binding.

## Build

Needs JDK 21 and Gradle 8.14.3:

```
gradle build
```

(If you have the Gradle wrapper files, `./gradlew build` works the same.)

The jar is written to `build/libs/sitbutton-1.0.0.jar`. GitHub Actions also
builds the jar on every push to `main` and uploads it as an artifact.

Build setup is copied from
[MorningMist-Mod](https://github.com/Gaia35/MorningMist-Mod) with the same
Minecraft, Yarn, loader, and Fabric API versions. One change was needed:
Loom `1.10-SNAPSHOT` fails on 1.21.11 with "Unsupported unpick version", so
this project uses Loom `1.13.1`, which builds cleanly with Gradle 8.14.3.

## License

CC0-1.0. Public domain.
