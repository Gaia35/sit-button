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
  only stands you up. Only a new press of the jump key counts: the space press
  you used to jump does not stand you up when you sit down.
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
  the seat moves with you. On the ground the client runs this move itself
  every tick, so the motion is smooth on every frame. Let go of the keys and
  you stop. Walls block you.
- **Falling:** if you sit while falling, you keep falling with gravity, at
  the same speed. When you land while sitting, normal fall damage applies:
  a fall that would kill you standing kills you sitting. If you stand up in
  mid-air, you keep falling and take normal fall damage when you land.
  Shuffling off a ledge makes you fall too. In the air you keep falling; the
  movement keys only move you on the ground. A fall while seated moves the
  same as a fall standing up: the client runs the fall itself every tick, so
  the move stays smooth from the first tick to the ground.
- On the ground with no key pressed you stay put and do not slide.
- Water: the seat floats, so you do not sink to the bottom.
- **Logging out while seated:** if you leave the game or leave the world while
  sitting, sitting ends. The seat is removed, and when you log back in you are
  standing. This also works on a ship.
- **Valkyrien Skies 2 ships:** if you stand on the deck of a ship, sit down
  and the seat rides that ship. You move with the ship, you stay on the deck,
  and you can stand up again as usual. This uses VS2's own ship-carry function
  and was written against VS2 2.4.205 on Minecraft 1.21.11. It also works with
  Eureka Armada: Eureka moves the ship with ship physics, and the seat follows
  the ship's movement every tick. The seated player also stays steady on a
  moving ship: VS2 places the camera and the player model from the ship's
  smooth render position every frame, the same way it does for its own helm
  seats. VS2 is optional: the mod runs and sits normally without it.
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
and landing damage continue. This falling code is unchanged from 1.0.3.

For a sit press, the client sends your position, your speed, and whether you
are on the ground along with the key press. The server starts the seat at that
position with that speed (after clamping the values to small limits). So a
press in mid-air starts the seat where you are right now, not at the server's
older copy of your position, and the jump's forward speed (sprint included)
and upward speed go into the seat. For the vertical speed, the server takes
the more downward of your value and its own last value, so a fall never starts
with zero speed. On the ground the seat starts still, as in 1.0.3.

For the slow shuffle, the client sends the direction of the movement keys to
the server every tick while you are seated (the direction you look in). The
seated player's own ground flag is not used: a passenger does not collide
with blocks, so that flag can stay false on the ground and on a ship. The
server checks the values, then moves the seat slowly with normal block
collision only while the seat is on the ground (also when the seat rests on a
ship deck); in the air the shuffle input is ignored and the seat keeps
falling. The player stays a passenger, so the seated pose and the fall rules
do not change. The client seat gets the same input: on the ground (not on a
VS2 ship, not in water) it runs the same slow step every tick itself, so the
seat moves on every client tick and its drawn position is even on every
frame. Server updates still win when they disagree (a wall, a push, or a
teleport). When you let go of the keys, the client seat holds the spot it
reached until the server has caught up there, so it does not jump back.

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

One VS2 rule matters here: VS2 treats an entity as a "shipyard entity" when
its class name has "SeatEntity" or its id has the word "seat" or "chair".
VS2 does not drag shipyard entities with a ship. Our entity is called
`SeatEntity` with the id `sitbutton:seat`, so at first VS2 did not drag it
and the ship sailed away from the seat. Sit Button now tells VS2 that the
seat is a normal world entity (the same handling a player or a mob uses):
the mod ships the data file `data/sitbutton/vs_entities/seat.json` with
`{"handler": "valkyrienskies:default"}`, which is VS2's own data pack setting
for entity handlers, and it also makes the same pairing at startup on the
client and the server. The ship check under the seat's feet also accepts the
ship when the seat is a little above the deck (inside the ship's hull box in
ship space), so a small settle after sitting or a jump landing keeps the
carry.

Smooth sitting on a ship: VS2 draws a ship with the ship's render position,
which VS2 updates every frame. A player riding a VS2 seat (for example a helm)
gets the same smooth motion, because that seat tells VS2 where the rider sits
on the ship (VS2's ShipMountedToDataProvider) and VS2 then places the camera
and the player model from the ship's render position every frame. Sit
Button's seat does the same on the client: with VS2 installed, the client seat
is a small subclass (Vs2ClientSeat) that tells VS2 the ship and the spot where
the rider sits in ship space. Without it, the sitting player moved only when
server updates arrived while the ship was drawn smoothly, so the player looked
like a lower frame rate and jumped to the right spot. The server seat is
unchanged. The two VS2 types this needs are compile-only copies in src/vs2stub;
they are not in the jar, and the real VS2 classes are used at run time.

VS2 turns a ship-mounted camera by the ship's render rotation on top of the
player's yaw, and it keeps the player's yaw in ship space while mounted. The
player model is still drawn in world space, so on a ship whose yaw is not zero
the model was at a fixed angle (the ship's yaw) from the camera: it snapped by
that angle when you sat down, and turning the camera never changed it. This
did not happen in 1.0.3 because the seat did not tell VS2 where the rider sits
on the ship then, so VS2 did not ship-mount the rider. Now the model render
adds the ship's render yaw to the player's body yaw while the player is seated
on a ship, so the model turns with the camera again, smoothly, at any angle.
This is done by a small client mixin (PlayerEntityRendererMixin) on the
player renderer; on land the added yaw is zero and nothing changes. VS2's own
helm seats are shipyard entities, so their models are already drawn with the
ship rotation; our seat is a normal world entity, so the mod adds the yaw
itself.

That spot must match vanilla riding: vanilla puts a passenger at the vehicle's
riding position minus the passenger's own vehicle attachment point (for a
player that point is 0.6 blocks up). So on land the seated player sits 0.6
blocks below the seat's origin, and the camera too. VS2 places the rider
exactly at the spot the seat reports and does not subtract that point, so the
mod subtracts it itself before it changes the point into ship space. Without
that, the sitting player and camera on a ship were 0.6 blocks too high while
sitting on land was right.

Falling while seated: the seat is moved by the server, so a seated fall used
to move only when a server update arrived, and the faster the fall, the bigger
each step. Standing up is smooth because the client runs the fall itself every
tick. Now the client does the same for the seat while it is in the air: it
runs the same gravity, block move, and air drag as the server, so a seated
fall moves smoothly like a normal fall. The server is still in charge when
the seat is on the ground, in water, on a VS2 ship, or when the server moves
the seat sideways (a push or a correction).

Leaving and joining: when a player leaves the game, sitting ends and the seat
is removed. A seat also removes itself as soon as its last passenger leaves,
and a seat is never written into the world save. Vanilla player data can
hold a "root vehicle" (the thing you ride), so a save made during a crash
could still point at a seat. On login, Sit Button clears any seat riding:
the player stands and the seat is removed. If the mod is removed and a player
save still points at a seat, the game finds no seat entity for it and the
player simply stands.

The key press is sent to the server as a small packet, and the server decides
whether to sit or stand. This keeps singleplayer, LAN, and servers in sync.

The seat has an empty client renderer, so it draws nothing. A custom entity
type needs a renderer: without one, the game crashes when it tries to draw
the seat.

Because the player is a passenger, the server treats movement as vehicle
movement and does not apply normal walking checks. This means no false
"moved too quickly" kicks.

## Requirements

- Minecraft 1.21.11
- Fabric Loader 0.17.3 or newer (Fabric API 0.141.3 needs it)
- Fabric API 0.141.3+1.21.11 or newer
- Java 21
- Optional: Valkyrien Skies 2 (2.4.205 on 1.21.11 was used to write the ship
  support), with or without Eureka Armada. Without VS2, all other features
  work the same.

## Download and install on the client

Get the files from the [v1.1.5 release](../../releases/tag/v1.1.5):

- `sitbutton-1.1.5.jar` - the mod jar. Put this in your `mods` folder.
- `sitbutton-1.1.5.jar.txt` - the exact same file, only named `.txt` so it
  can be sent and downloaded through Messenger. **Rename it back to
  `sitbutton-1.1.5.jar` before you put it in your `mods` folder.**
- Remove any older `sitbutton` jar from your `mods` folder first.

Steps:

1. Install Fabric Loader for Minecraft 1.21.11.
2. Put `fabric-api-0.141.3+1.21.11.jar` in your `mods` folder.
3. Put `sitbutton-1.1.5.jar` in your `mods` folder.
4. Start the game with the Fabric profile.

## If the game crashes

Send the newest file in your Minecraft `crash-reports` folder (file names look
like `crash-2026-12-30_12.00.00-client.txt`). If there is no crash report,
send `logs/latest.log` from your Minecraft folder instead.

## Changes

### 1.1.5

- **Fixed third-person character rotation while seated on a VS2/Eureka ship.**
  Turning the camera now turns the seated character smoothly to any angle
  again, as in 1.0.3, instead of the character staying at a fixed angle.
  Cause: 1.1.2 made the seat tell VS2 where the rider sits on the ship
  (ShipMountedToDataProvider). Since then VS2 ship-mounts the seated player:
  it turns the camera by the ship's render rotation and keeps the player's yaw
  in ship space. But the player model is drawn in world space with only the
  player's yaw. On a ship whose yaw is not zero, the model was therefore at a
  fixed angle (the ship's yaw) from the camera: it snapped by that angle when
  you sat down, and turning the camera never changed it. In 1.0.3 the seat did
  not give VS2 that data, so VS2 did not ship-mount the rider and the camera
  and character turned together. 1.1.5 adds the ship's render yaw to the
  player's model yaw while seated on a ship, so the model turns with the
  camera again. On land nothing changes. All other features stay: smooth
  sitting on moving ships, sitting height on ships, ship carry, smooth fall
  and ground shuffle, VS2/Eureka ships and submarines, jump-sit and sprint
  jumps, crouch and space stand-up, fall damage, key UI/config, relogin.
- 1.1.4 stays: smooth slow shuffle every tick on the ground, and all 1.0.3
  features (beds, slabs, stairs, thin trapdoors, water floating, slow shuffle).

### 1.1.4

- **Smooth slow shuffle: moving while seated now updates every tick on the
  client, so the motion is smooth on every frame.** Before, the seat was
  moved by the server, so the seat and the camera moved only when a server
  update arrived. Server updates come in at 20 per second and do not line up
  with the client's ticks, so some ticks got no update and some got two, and
  the move looked choppy. Now the client seat runs the same slow step as the
  server every tick from the movement keys, like the client already does for
  a seated fall. The server still owns the seat, and its updates win when
  they disagree (walls, pushes, teleports). When you let go of the keys, the
  seat waits at the spot it reached until the server catches up, so it does
  not jump back. Shuffle on a VS2 ship is unchanged (VS2 places the rider
  every frame there).
- 1.1.3 stays: sitting height on VS2 ships, shuffle on land and on ships,
  smooth seated falls, smooth sitting on moving VS2 ships, jump and sit,
  space to stand up, logout and login, beds/slabs/stairs, Eureka Armada.

### 1.1.3

- **Fixed sitting height on a VS2 ship: the seated player is now 0.6 blocks
  lower, on the same spot as on land.** Vanilla puts a riding player at the
  seat's riding position minus the player's own vehicle attachment point
  (0.6 blocks up), so on land the seated player and camera are 0.6 blocks
  below the seat's origin. VS2's ship path places the rider exactly at the
  spot the seat reports and does not subtract that point. The 1.1.2 ship
  mount reported the seat's origin, so the player sat 0.6 blocks too high on
  ships (about one block) while land was right. The mount point now subtracts
  the passenger's vehicle attachment point first, the same math vanilla
  riding uses.
- **Fixed the slow shuffle: W, A, S, D work again while seated, on land and
  on a ship.** 1.1.2 sent the shuffle packet only when the seated player's
  own ground flag was true. A player riding a vehicle does not collide with
  blocks, so that flag can stay false, and the shuffle packet was almost
  never sent. The client now sends the shuffle direction every tick while you
  are seated, as in 1.1.1. The server still uses it only when the seat is on
  the ground (also on a ship deck) and ignores it in the air.
- 1.1.2 stays: a seated fall runs on the client every tick (smooth like a
  standing fall), and sitting on a moving VS2 ship is smooth (VS2 places the
  camera and player model from the ship's render position every frame).
- 1.1.0 and 1.1.1 stay: sitting in the air keeps falling (1.0.3 code), jump
  and sit keeps momentum, space stands you up, logout and login leave you
  standing, beds/slabs/stairs, slow shuffle, Eureka Armada ships.

### 1.1.2

- **Falling while seated now moves like a normal fall.** The seat is moved by
  the server, so a seated fall used to move only when a server update arrived,
  and the faster the fall, the bigger each step was. Now the client runs the
  same gravity, block move, and air drag for the seat itself while it is in
  the air. The server still owns the seat on the ground, in water, on a VS2
  ship, and when it moves the seat sideways. The client also no longer sends
  the slow shuffle packet while in the air (the server ignores it there).
- **Sitting on a moving VS2 ship is now smooth.** VS2 draws the ship every
  frame with the ship's render position, and it does the same for a rider of
  its own seats (the camera and the player model follow the ship's render
  position every frame). Sit Button's seat now gives VS2 the same data on the
  client (a small client-only `Vs2ClientSeat` subclass that implements VS2's
  `ShipMountedToDataProvider`). Before, the sitting player moved only on server
  updates, so the ship looked smooth while the sitting player jumped to the
  right spot a few times a second.
- No change to the sit path or to the 1.1.1 ship fix (VS2 now drags the seat
  with the ship).
- 1.1.0 and 1.1.1 stay: sitting in the air keeps falling (1.0.3 code), jump
  and sit keeps momentum, space stands you up, logout and login leave you
  standing, beds/slabs/stairs, slow shuffle, Eureka Armada ships.

### 1.1.1

- **Fixed sitting on Valkyrien Skies 2 ships: the seat now goes with the
  ship.** The cause was a VS2 rule, not the drag call: VS2 treats any entity
  whose class name has "SeatEntity" or whose id has the word "seat" or
  "chair" as a "shipyard entity", and VS2 never drags shipyard entities with
  a ship. Our entity was `SeatEntity` with the id `sitbutton:seat`, so the
  drag call did nothing and the ship sailed away from the seat. Sit Button
  now pairs the seat with VS2's normal world entity handler (what players and
  mobs use): with the data file `data/sitbutton/vs_entities/seat.json` (VS2's
  own data pack setting) and the same pairing at startup on the client and
  the server. VS2 now drags the seat with the ship.
- The ship check under the seat's feet now also accepts the ship when the
  seat is a little above the deck (feet inside the ship's hull box in ship
  space). A small settle after sitting, or landing from a jump, no longer
  drops the ship carry.
- No change to the sit path: a small drop onto the seat (for example sitting
  on a slab) does not stand the player up. The mod stands you up only on the
  sit key, a new press of the jump key while seated, or sneak.
- 1.1.0 stays: falling while sitting is the 1.0.3 code, jump and sit keeps
  momentum, space stands you up, logout and login leave you standing, beds,
  slabs, stairs, slow shuffle, Eureka Armada ships.

### 1.1.0

This version is built from the 1.0.3 code, because 1.0.3 was the last version
where falling while sitting worked well for you. 1.0.4 and 1.0.5 are replaced
by this version.

- **Fixed the bug that broke sitting in the air.** 1.0.4 and 1.0.5 checked the
  jump key with the game's "was pressed" queue to stand you up. That queue
  keeps the space press you used to jump, so when you sat down after a jump
  the old space press stood you straight back up. That is why you saw a spike,
  sat, got stood up again, and could not fall while sitting. Now the mod
  watches the jump key itself and stands you up only on a new space press
  while you are seated.
- Space (jump) still stands you up while seated, on the ground and in the air.
- Jump and sit: press the sit key in the air while jumping or sprint jumping.
  The seat starts where you pressed the key and takes your speed, so you keep
  the jump's forward and upward speed, fly through the air seated, and land
  sitting. You stay seated until you press the key again (or sneak or space).
  Pressing the key again in the air stands you up and you fall normally.
- The sit press sends your current position, speed, and ground state, so the
  seat starts exactly at your spot and no longer pulls you back to the
  server's older position. For a fall, the seat starts with the faster of
  your vertical speed and the server's last value, so a fall is never lost.
- Falling while sitting is the 1.0.3 code: sit in the air keeps falling at
  your speed, fall damage applies, a lethal fall kills, standing up in the air
  keeps the fall.
- Logging out while seated: leaving the game or the world ends sitting and
  removes the seat. When you log back in you are standing, also after sitting
  on a VS2 ship. On login, any leftover seat riding is cleared.
- The seat is never written into the world save, and it removes itself when
  its last passenger leaves. If the mod is removed later, a player save that
  points at a seat finds no seat and the player stands.
- Valkyrien Skies 2 ships: the seat rides the ship through VS2's own
  `vs$dragImmediately(Ship)` helper, the same as 1.0.4. Eureka Armada moves
  ships with VS2 ship physics, so the seat follows a ship steered with the
  Eureka helm. VS2 stays optional.
- 1.0.3 behavior stays: beds, slabs, stairs, thin trapdoors, slow shuffle,
  water floating.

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

The jar is written to `build/libs/sitbutton-1.1.5.jar`. GitHub Actions also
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
