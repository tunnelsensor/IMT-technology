# I.M.T Technology

**I.M.T** ("I Am Tunnelsensor") is a pair of AR glasses for Minecraft. Put them on and you get a
HUD with scanners, a drone arsenal, an orbital satellite, rayshields, holograms, remote redstone
and even voice control. Around the glasses grows a whole tech world: power grids, secured bases
with cameras and turrets, guard robots you build and program yourself, and hackable towers and
bunkers to raid.

## Getting started

- **The glasses cannot be crafted.** The only pair in your world lies in the vault at the top of
  a **DLA Tower**, a 110-block skyscraper with a glowing logo and a blue beam
  from its crown that you can see from far away.
- The tower is guarded. A laser hall with rayshields, a detour with hidden switches, security
  turrets, four programmed security drones, and a trap in front of the vault chest stand between
  you and the glasses. Everything runs on power from a hidden power plant...
- ...or you **hack the tower's Security Core** with a Hacking Laptop. Its terminal is a small
  puzzle (port scan, logs, a password memory dump). Win it and the tower, its turrets and its
  drones are yours.
- Craft a **Computer Chip** (copper, gold, redstone, diamond): almost everything else needs one.
  Charge the glasses on a **Charging Station** powered by solar panels or heat generators.

## Features

**The glasses (press G for the round I.M.T menu)**
- HUD with energy, compass and target info; zoom, night vision, ore scan, threat detection.
- Mark targets and send a drone swarm, a single drone, an escort or a spy drone that writes a
  report. Ride a transport drone or fly with the autopilot.
- An orbital satellite with three fire modes (precision missile, bombardment, sweeping laser)
  that you upgrade by sending parts up with drones.
- The glasses think on **your own datacenter**: satellite strikes, ore scans, drone orders, hacking and
  navigation use its CPU/GPU and RAM, and waypoints are stored on its SSDs. A busy or too weak datacenter
  refuses a request (it costs nothing). Above the Nether and End there is no orbit, so only the drones you
  take through the portal can work there. The ore scan waits a minute.
- Waypoints, pings and comms between glasses wearers. Illusions: fake walls, a fake army,
  an invisible field.

**Power and redstone**
- Solar panels, heat generators and drawn power cables (cut them with shears). A power cabinet
  with switches, and screens that show what your grid makes and uses.
- Wireless redstone relays with groups, an emitter, and the Arc Lamp with a light switch.

**Bases and security**
- Camera Monitors that merge into one big screen on your wall (up to 8 x 6): drag each camera to where you want it.
- A Security Core with its own desktop (Security OS): a camera wall, devices, keycards and code
  panels, files and traps, and protected build zones.
- A Router gives the network to up to ten devices within 32 blocks without a cable (routers can
  hang on routers); relays you place now need the network too, but still no power.
- Wire your security with network cables, PoE cables and a network switch; network buttons and
  levers start your diagrams, and you can watch signals and power run along the cables.
- One network per Security Core: device names and groups live on the core, and your glasses see the network of
  the core they connect to. Forward a device to another core with its IP and password (change your IP after a
  hack), even to another dimension with an Interdimensional Transmitter on both cores.
- Rayshields (laser gates in six colours), shield domes, rocket and laser turrets, security
  cameras, remote frags you set off from afar (defuse them with shears), cracks that stay until you repair them.
- Speakers for your base: upload your own sounds (mp4, m4a, mp3, wav or ogg; a video works too) into your Security
  Core's Files, and let a diagram play them, playsound("siren", "all"), or speak with the I.M.T voice, playtext("Alarm armed", "all").
- Server racks with CPU, RAM, SSD, GPU and fans: program your base with redstone diagrams or a
  small Python-like language. Racks heat up, so give every rack a fan. A diagram can also watch your
  security log (`when logged:`) and flag suspicious lines, like a wrong password, so I.M.T warns you.
- SD Cards (8, 32 and 128 GB) to give away or sell your programs and files: slide one into a Security Core or a
  Computer, copy a program onto it open or locked, and install it on another base. A locked program can be used
  (run it, switch it on and off, load it onto a robot or RC Car) but nobody can read or change its code.
- Malware (only in the game): write spyware that sends you a base's IP and passwords, opens a back door for your
  laptop or switches its turrets off for a while. Hide it in a useful program on an SD Card, install it while hacked in,
  or let it spread as a worm. It is slow and leaves lines in the base's log, and a script with `when logged:` can flag
  them.
- Break-ins: hack keycard readers and code panels with the Bypass Kit, or pickpocket a keycard.

**Robots and drones**
- Build guard robots from heads, bodies, arms and legs in four styles, solder modules on a
  circuit board, and program what they see, where they go and when they shoot.
- Programmable security drones with their own dock, squads, and training sessions with lives
  instead of health.
- The RC Car: a little car with a drill and a trunk that mines and builds what you program, from
  scratch: `mine()`, `forward(1)`, `mine_up()` in a loop is a mining tunnel. You write it as an RC
  program on your base's server and load a copy onto your cars. Every function you write is a button
  on its RC Controller. Four drill heads, from iron (slow) to netherite (fast), and an RC
  Robot Arm you add and program (`arm_up()`): without it the car only breaks the block in front of it,
  with it it mines above and below itself and reaches six blocks high.
- A storage system you program yourself: order an item at the Storage Interface and your RC Car drives
  through your chest room to fetch it (`if item("iron_ingot") in chest():`, `take(...)`, `put()`), or
  puts away what you hand in. Chest Sensors show your chests live, and an RC-Charger keeps the car charged.

**Weapons and gear**
- Real firearms you build from six parts that wear and jam: the Glock 19, the MP5, the AK-47, the AWP (bolt
  action) and the Remington 870 (pump action). Real 3D models, magazines you fill round by round, casings that
  fly out, a fire selector with a safety, and a Reloading Bench to press your own rounds.
- Attachments you make and mount at the Gunsmith Table: a Red Dot Sight, a Sniper Scope that zooms from 1x to
  10x, suppressors, grips, a bipod, a tube extension and extended magazines.
- Four laser guns built from parts around a Nether Star, the Ion Blaster, EMP and frag grenades (sticky and
  rolling), smoke grenades, flashbangs, poison grenades that fill a room with gas (wear a gas mask), and remote
  charges. Any grenade also fires from a dispenser.
- A holster, pouches and gun slings with a quickdraw wheel, an armory pegboard, ammo boxes, military backpacks
  with MOLLE pouches, and gun skills you level up.
- Body armor: a Plate Carrier with a front and a back plate (polymer, steel, titanium or netherite) that wear out
  as they stop hits, three magazine pouches, and your own text on the back, like SWAT. Vests and plates are made,
  repaired, dyed and lettered at their own Armor Workbench.
- A secret **DLA** (Dark Locked Affiliation) bunker, hidden under the ground behind a hatch or in a cliff: laser
  doors with keycard readers, a three-factor wing, a laser bridge over lava, a server room and a vault.
- DLA soldiers who guard the bunkers like in a stealth game: they patrol, hear you, call for backup, and
  carry the same guns you do.
- Hold **W** on any item of the mod for a short animation that shows how it works.

**The tech suit**
- Tech Chestplate, Leggings and Boots: flight, a laser cannon in your hand and mini rockets.
  Upgrade them on the suit workbench and recharge on a HomeChargingPad.

**Optional extras (all off until you set them up)**
- **Voice**: I.M.T speaks (Piper) and understands push-to-talk commands (hold Z). Windows
  64-bit only.
- **AI brain**: understand free speech with a local model on your PC (free, offline) or with
  Claude (your own Anthropic API key, costs a little per sentence).
- **Music**: control Spotify ("I.M.T, play Thunderstruck by AC/DC") with your own free
  Spotify developer app. Starting music needs Spotify Premium.

## Controls

**G** opens the round I.M.T menu (scroll for the next tab). Every quick action of the glasses is
in there: ore scan, threat detection, night vision, marking targets, the drone swarm, the three
satellite strikes, navigation, comms and the rest. They have no key by default, so your keyboard
stays free for other mods; bind the ones you use a lot in Options > Controls > I.M.T. Keys that
are bound: **V** zoom (hold), **Z** push-to-talk (hold), **B** open your backpack, **Left Alt**
quickdraw wheel (hold), **F6** gun skills, and **R** / **U** / **H** / **X** reload, unload, inspect
and fire selector while you hold a gun.

## Requirements

- Minecraft **1.21.1** with **NeoForge 21.1.251 or newer**.
- Install the mod on **both the client and the server**.
- Java 21 (the version Minecraft 1.21.1 uses).

## Privacy and downloads

- The mod sends nothing anywhere by itself.
- The voice and local AI parts are **not** in the jar. They are only downloaded when you ask for
  them in G > Systems, from the official GitHub and Hugging Face pages, and every file is checked
  against a fixed SHA-256 fingerprint. Voice control is about 1 GB, the local brain 1.3 to 5.7 GB.
- The microphone is only on **while you hold the push-to-talk key**.
- With the Claude brain, what you say is sent to Anthropic with your own API key, which stays on
  your PC. With Spotify, the mod only talks to Spotify with your own app and login.

## For server owners

- Every number in the mod (costs, damage, power, cooldowns, satellite levels and more, over 300
  of them) is in `config/imttech.toml` and is synced to the players.
- `[rules]` switches: `hackAllowed` (hacking a player lets you read their private messages
  while you can see them), `pickpocketAllowed`, `raidsEnabled` (raid drones come after glasses
  wearers), `teamsAreFriends` (off by default: only the players you add in a security core's
  Access app are friends of your base; turn it on if your players use `/team` for that on purpose.
  Rank and tab-list mods often put everyone in one team). `/gamerule imttechRaidGriefing false`
  stops raid drones from breaking blocks.
- A zone border is only ever shown to the base owner and the friends in its Access app.

## Credits and license

Made by **tunnelsensor**, with the help of Claude Code (an AI coding assistant). The textures,
sounds and buildings are made by the mod's own generator scripts.

License: **All Rights Reserved**. The bundled libraries for the Claude brain keep their own licenses (MIT and
Apache 2.0, see `THIRD-PARTY-LICENSES_imttech.txt` in the jar). The optional voice and AI parts
are by rhasspy (Piper), ggml-org (llama.cpp) and Alibaba Qwen (Qwen models).

Not affiliated with Mojang, Microsoft, Anthropic or Spotify.
