# Sit Button

A small Fabric mod for Minecraft 1.21.11.

Press one key to sit down in place. Press it again to stand up. It is a
toggle, not a hold: crouching is not used at all.

## The key

- Default key: **V**
- Category in the Controls menu: **Sit Button** (its own category)

### Change the key in the Controls menu

1. Open Options -> Controls -> Key Binds.
2. Scroll to the **Sit Button** category.
3. Click **Sit / Stand**, then press the key or mouse button you want.
   Press Escape to cancel the change.

### Sit Button settings screen

There is also a small screen just for this mod. Open it in either way:

- Run `/sitbutton config` in chat. This is a client-side command, so it
  works in singleplayer, on LAN, and on servers (with or without the mod).
  `/sitbutton` alone does the same.
- Or click the **Sit Button...** button at the top right of the Key Binds
  screen (Options -> Controls -> Key Binds).

The screen shows the current sit key. Click the key button, then press a new
key or mouse button. Escape cancels the change. **Reset to V** sets the key
back to V. **Done** closes the screen.

The key is saved in `config/sitbutton.json` and is loaded at game start, so it
stays after you close the game. A change made in the vanilla Key Binds menu is
also written to this file. Example file:

```json
{
  "key": "key.keyboard.v"
}
```

## What it does

- Press the key once: you sit down where you stand. You cannot walk fast. Your
  body and your camera use the normal riding pose, the same pose you have in
  a boat or a minecart. Other players see you sitting in that pose in third
  person.
- Press the key again: you stand up and can walk again.
- Pressing sneak while seated also stands you up (normal riding behavior).
- Pressing the jump key (space bar by default) while seated also stands you up,
  on the ground and in the air. The jump key does not jump while you sit; it
  only stands you up.
- **Jump and sit:** you can press the sit key in the air while jumping or
  sprint jumping. You sit right then and keep your forward and upward speed,
  so you fly through the air seated. You land sitting and stay seated until
  you press the key again (or sneak or space). Pressing the sit key again in
  the air stands you up and you fall normally.
- **Non-full blocks:** the seat rests on the top of the block you stand on:
  beds, slabs, stairs, bottom trapdoors, carpets, snow layers, and so on. A
  top trapdoor still works.
- **Slow shuffle:** while seated you can move slowly with the normal movement
  keys (W, A, S, D). The speed is about 1 block per second (0.05 blocks per
  tick); normal walking is about 4.3 blocks per second. You stay seated and
  the seat moves with you. Let go of the keys and you stop. Walls block you.
- **Falling:** if you sit while falling, you keep falling with gravity, at
  the same speed. When you land while sitting, normal fall damage applies:
  a fall that would kill you standing kills you sitting. If you stand up in
  mid-air, you keep falling and take normal fall damage when you land.
  Shuffling off a ledge makes you fall too. In the air you keep falling; the
  movement keys only move you on the ground.
- On the ground with no key pressed you stay put and do not slide.
- Water: the seat floats, so you do not sink to the bottom.
- **Valkyrien Skies 2 ships:** if you stand on the deck of a ship, sit down
  and the seat rides that ship. You move with the ship, you stay on the deck,
  and you can stand up again as usual. This uses VS2's own ship-carry function
  and was written against VS2 2.4.205 on Minecraft 1.21.11. It also works with
  Eureka Armada: Eureka moves the ship with ship physics, and the seat follows
  the ship's movement every tick. VS2 is optional: the mod runs and sits
  normally without it.
- If you die, leave the game, or the seat disappears, you are back on your
  feet cleanly. Seats with nobody in them are removed automatically.

## How it works

The server spawns an invisible "seat" entity at your feet and makes your
player ride it. The game already knows how to sit a passenger on a vehicle,
so the pose, camera, and third-person view come from vanilla riding code.
Standing up removes the seat.

The seat has a small collision box (0.6 wide, 0.4 high). A box with zero
width or zero height is treated as empty by the game's block collision
lookup, and empty boxes are skipped for every block that is not a full cube.
That is why the seat used to fall through beds, slabs, stairs, and bottom
trapdoors. With a real box the seat rests on the top of any block shape under
it, like a player's feet do. The player is still attached at the seat's feet,
so the sitting player sits on the block, not on top of the seat's box.

The seat falls like a player: each tick it gets the same gravity as a player,
moves with block collision, and has the same air drag. The game's normal
movement code counts the fall distance on the seat and, on landing, asks the
seat for fall damage. The seat passes that fall distance to its passenger, so
the player takes the same fall damage (and can die the same way) as if they
had landed standing up. If the player stands up in mid-air, the seat gives
the fall distance and falling speed back to the player, and normal falling
and landing damage continue.

For ships, VS2 keeps a ship's blocks in its own ship space, so the server
world has no blocks at the ship's world position. VS2 carries ordinary
entities that stand on a ship: its player and mob code sets the entity's
"last ship stood on", and VS2's entity dragger moves that entity by the ship's
movement every tick. VS2 adds that ship data to every vanilla entity and
gives it a helper, `vs$dragImmediately(Ship)`. Sit Button finds the ship under
the seat with VS2's own "ships near entity feet" query and checks that a ship
block is just under the seat's feet (in ship space). Then it calls
`vs$dragImmediately(Ship)` on the seat, once when you sit and again every
tick while the seat is on a ship. The player is the seat's passenger, so the
player moves with the seat and with the ship. All VS2 calls are done by
reflection, so the build does not need VS2 and a different VS2 version
cannot stop the mod from loading. If VS2 is loaded but its ship functions are
missing, Sit Button does not spawn a seat on a ship: it sends you a message
instead, and sitting on land still works.

For a sit press, the client sends your position, your speed, and whether you
are on the ground along with the key press. The server starts the seat at that
position with that speed (after clamping the values to small limits). So a
press in mid-air starts the seat where you are right now, not at the server's
older copy of your position, and the jump's forward speed (sprint included)
and upward speed go into the seat. On the ground the seat starts still, as
before. This removes the pull-back that used to happen when sitting in a jump.

For the slow shuffle, the client sends the direction of the movement keys to
the server (the direction you look in). The server checks the values, then
moves the seat slowly with normal block collision while the player is on the
ground. The player stays a passenger, so the seated pose and the fall rules
do not change.

Because the player is a passenger, the server treats movement as vehicle
movement and does not apply normal walking checks. This means no false
"moved too quickly" kicks.

The seat has an empty client renderer, so it draws nothing. A custom entity
type needs a renderer: without one, the game crashes when it tries to draw
the seat.

The key press is sent to the server as a small packet, and the server decides
whether to sit or stand. This keeps singleplayer, LAN, and servers in sync.

## Requirements

- Minecraft 1.21.11
- Fabric Loader 0.17.3 or newer (Fabric API 0.141.3 needs it)
- Fabric API 0.141.3+1.21.11 or newer
- Java 21
- Optional: Valkyrien Skies 2 (2.4.205 on 1.21.11 was used to write the ship
  support), with or without Eureka Armada. Without VS2, all other features
  work the same.

## Download and install on the client

Get the files from the [v1.0.5 release](../../releases/tag/v1.0.5):

- `sitbutton-1.0.5.jar` - the mod jar. Put this in your `mods` folder.
- `sitbutton-1.0.5.jar.txt` - the exact same file, only named `.txt` so it
  can be sent and downloaded through Messenger. **Rename it back to
  `sitbutton-1.0.5.jar` before you put it in your `mods` folder.**
- Remove any older `sitbutton` jar from your `mods` folder first.

Steps:

1. Install Fabric Loader for Minecraft 1.21.11.
2. Put `fabric-api-0.141.3+1.21.11.jar` in your `mods` folder.
3. Put `sitbutton-1.0.5.jar` in your `mods` folder.
4. Start the game with the Fabric profile.

## If the game crashes

Send the newest file in your Minecraft `crash-reports` folder (file names look
like `crash-2026-12-30_12.00.00-client.txt`). If there is no crash report,
send `logs/latest.log` from your Minecraft folder instead.

## Changes

### 1.0.5

- Jump and sit. You can press the sit key in the air while jumping or sprint
  jumping. The seat starts where you pressed the key and takes your speed, so
  you keep the jump's forward and upward momentum, fly through the air seated,
  and land sitting. You stay seated after landing until you press the key
  again (or sneak or space). Pressing the key again in the air stands you up
  and you fall normally.
- Fixed the small lag spike and pull-back when sitting in a jump. The seat
  used to be created on the server at the server's older copy of your
  position, which is behind you by the network delay and one tick. In a jump
  that pulled you back to the old spot every time you pressed the key, so
  pressing sit again and again while jumping snapped you back each time. The
  sit press now carries your current position, speed, and ground state, so the
  seat starts exactly there and the key can be pressed again and again.
- Fast presses are safe: each press is handled in order, two presses in the
  air sit and then stand (no extra seat), and empty seats still remove
  themselves.
- Eureka Armada check: Eureka steers ships with VS2 ship physics, which moves
  the ship; the seat follows the ship's movement each tick, so the 1.0.4 ship
  support also works with Eureka. No Eureka-specific code was needed.
- 1.0.4 behavior stays: jump or space stands you up, non-full blocks, slow
  shuffle, falling and fall damage while sitting, water floating, VS2 ships.

### 1.0.4

- Jump to stand up. Pressing the jump key (space bar by default) while sitting
  now stands you up, the same way sneak does. It works on the ground and in
  the air. The jump key does not jump while you sit.
- Sitting on Valkyrien Skies 2 ships. A seat on a moving ship used to fall
  through the deck, because the ship's blocks are in VS2 ship space and not in
  the server world. The seat now uses VS2's own ship-carry function
  (`vs$dragImmediately(Ship)`) while it stands on a ship block, so it rides
  the ship and you stay on the deck. Written against VS2 2.4.205 on Minecraft
  1.21.11. VS2 stays optional.
- Safe fallback: if VS2 is loaded but the ship functions are missing, no seat
  is spawned while you stand on a ship (you get a short message), so you do
  not fall through the deck.
- 1.0.3 behavior stays: non-full blocks (beds, slabs, stairs, thin trapdoors),
  slow shuffle, falling and fall damage while sitting, water floating.

### 1.0.3

- Fixed sitting on non-full blocks. The seat used to fall through beds, slabs,
  stairs, bottom trapdoors, carpets, and similar blocks and stop on the block
  below. The seat now rests on the top of the block you stand on. The cause
  was the seat's zero-width collision box: the game's block collision lookup
  treats an empty box as "no collision" for every block that is not a full
  cube. The seat now has a small real box (0.6 x 0.4), and the player still
  sits at the seat's feet.
- Added a slow shuffle while seated. You can move slowly with the normal
  movement keys while staying in the seated pose. The speed is about 1 block
  per second. Let go of the keys and you stop. Walls block you. On the ground
  you shuffle; in the air you keep falling as before. Sneaking still stands
  you up.
- 1.0.2 behavior stays: falling while sitting, normal fall damage and death,
  standing up in mid-air keeps the fall, and water floating.

### 1.0.2

- Fixed sitting in mid-air. The seat used to stay where it was spawned, so a
  falling player hung in the air. The seat now falls with the player: it has
  gravity, collides with blocks, and has the same air drag as a player.
- Fall damage now applies while sitting. Landing while seated uses the normal
  landing code and the normal fall damage for the player, including death.
- Standing up in mid-air gives the fall distance and falling speed back to
  the player, so the fall and its damage continue as normal.
- Sitting on the ground is unchanged: you stay put and do not slide.
- In water the seat floats instead of sinking.

### 1.0.1

- Fixed a crash when pressing the sit key. The seat entity had no client
  renderer, and the game crashes when it tries to draw an entity without one.
  The seat is still invisible; it now has an empty renderer that draws
  nothing. The sit method is unchanged.

### 1.0.0

- First release.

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
- No server config is needed. The only setting is the key, and it is kept on
  each client in `config/sitbutton.json`.

## Build

Needs JDK 21 and Gradle 8.14.3:

```
gradle build
```

(If you have the Gradle wrapper files, `./gradlew build` works the same.)

The jar is written to `build/libs/sitbutton-1.0.5.jar`. GitHub Actions also
builds the jar on every push to `main` and uploads it as an artifact.

Build setup is copied from
[MorningMist-Mod](https://github.com/Gaia35/MorningMist-Mod) with the same
Minecraft, Yarn, loader, and Fabric API versions. Two changes were needed:
Loom `1.10-SNAPSHOT` fails on 1.21.11 with "Unsupported unpick version", so
this project uses Loom `1.13.1`, which builds cleanly with Gradle 8.14.3.
Fabric Loader `0.16.10` is too old to run Fabric API `0.141.3` (it needs
`0.17.3`), so the dev setup uses Loader `0.17.3`.

## License

CC0-1.0. Public domain.
