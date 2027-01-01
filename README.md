<p align="center">
  <img src="icon-512.png" width="128" height="128" alt="Nitro pixel-art lightning bolt with speed trails">
</p>

<h1 align="center">Nitro</h1>

<p align="center">
  <b>Faster loading for Minecraft modpacks with hundreds of mods.</b><br />
  A NeoForge 1.21.1 performance mod that cuts startup time and world join time on very large packs.
</p>

<p align="center">
  <a href="https://www.curseforge.com/minecraft/mc-mods/nitro-performance"><b>CurseForge</b></a> ·
  <a href="https://github.com/TinsleyDevers/Nitro/releases/latest"><b>Download</b></a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="https://discord.gg/CzyVaqb"><b>Discord</b></a> ·
  <a href="https://github.com/TinsleyDevers/Nitro/issues">Report a bug</a>
</p>

<p align="center">
  <a href="https://github.com/TinsleyDevers/Nitro/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/TinsleyDevers/Nitro?label=release&color=f59e0b"></a>
  <img alt="Minecraft 1.21.1" src="https://img.shields.io/badge/Minecraft-1.21.1-f59e0b">
  <img alt="NeoForge 21.1.x" src="https://img.shields.io/badge/NeoForge-21.1.x-f59e0b">
  <img alt="Java 21 or newer" src="https://img.shields.io/badge/Java-21%2B-f59e0b">
  <a href="https://www.curseforge.com/minecraft/mc-mods/zambielib"><img alt="Requires ZambieLib" src="https://img.shields.io/badge/requires-ZambieLib-f59e0b"></a>
  <a href="https://discord.gg/CzyVaqb"><img alt="Discord" src="https://img.shields.io/badge/Discord-join%20us-5865F2?logo=discord&logoColor=white"></a>
  <a href="LICENSE"><img alt="MIT license" src="https://img.shields.io/badge/license-MIT-f59e0b"></a>
</p>

**Nitro** speeds up the parts of loading that get slow once a pack has hundreds of mods: the
minutes of silence before the first mod loads, resource reloads, and the long freeze after you
join a world. It's built for NeoForge 21.1.x on Minecraft 1.21.1, it runs on dedicated servers
too, and it doesn't change how the game looks.

Measured on a 1017-mod pack:

| | Without Nitro | With Nitro |
| --- | --- | --- |
| Launch to world screen | 6:53 | 1:41 |
| World join after that | 3:13 | 2:17 |

![Nitro startup benchmark on a Minecraft modpack with over 1,000 mod jars](images/startup-benchmark.png)

*The cover compares the earlier Java 21 baseline of 6:53 with a tuned Nitro 1.3.0 run on Java 25 at 1:41. With matching Java 25 settings, Nitro 1.3.0 cut the average from 3:57 to 1:51 across two runs per setup.*

![What Nitro speeds up on NeoForge 1.21.1](images/loading-optimizations.png)

*Gallery backgrounds by Xbox México, cropped and shaded. [Taiga](https://commons.wikimedia.org/wiki/File:Minecraft_-_Taiga.jpg) · [Mountains](https://commons.wikimedia.org/wiki/File:Minecraft_-_1.18_mountains.jpg) · [Nether](https://commons.wikimedia.org/wiki/File:Screenshot_from_the_Minecraft_Nether.png) · [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/).*

**Contents:** [Install](#install) ·
[Configuration](#configuration-and-diagnostics) ·
[JVM argument](#do-i-need-a-jvm-argument) ·
[Java setup](#java-setup) ·
[Startup agent](#nitros-startup-agent) ·
[Will it work on my pack](#will-it-work-on-my-pack) ·
[What it fixes](#what-it-fixes-and-why-the-problems-exist) ·
[Measured](#measured-same-pc-same-launcher-same-1017-mods) ·
[Config keys](#config) ·
[Help](#help) ·
[Building](#building)

## Install

1. Download Nitro from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/nitro-performance)
   or the [latest GitHub release](https://github.com/TinsleyDevers/Nitro/releases/latest).
2. Put the jar in your instance's `mods/` folder, next to
   [ZambieLib](https://www.curseforge.com/minecraft/mc-mods/zambielib), which Nitro needs.
3. Start the game. Nitro's startup agent attaches on its own in most setups; if it can't,
   [Do I need a JVM argument?](#do-i-need-a-jvm-argument) walks you through it.

Everything else is optional at runtime (JEI, ModernFix, Puzzles Lib, JAOPCA, MoreCulling,
Elysium API): each fix only activates when the mod it applies to is present, and every fix has
a switch in `config/nitro.properties`. A Modrinth release is coming soon.

## Configuration and diagnostics

Open **Mods → Nitro → Config** to change automatic agent attachment, background JEI startup,
models on demand, the HUD cache, dynamic resolution and diagnostics. Changes apply after a restart. JVM overrides are shown and stay read-only in the screen.
**Copy report** copies the current session's timings and optimization status locally.

**Detailed diagnostics** is off by default. Turn it on and restart to see the slowest
resource reload listeners, model event timings, in-world frame intervals, GC pauses, and heap after
the latest recorded collection. GC details require Java Flight Recorder in the runtime and can arrive
after a short delay. Frame metrics cover the most recent playable frames and exclude menus and focus
changes. Listener work can overlap, so its summed task time differs from reload wall time.

[Release smoke tests and benchmarking](tools/SMOKE-TESTS.md)

## Do I need a JVM argument?

Usually no. Launch once with Nitro and ZambieLib. Open **Mods → Nitro → Config**
and check **This launch**. If the agent attached automatically or loaded by JVM
argument, you're done. Java 21 works. Java 24+ already includes the resolver
improvement, but Nitro's other agent optimizations can still help.

If attachment is unavailable, choose **Copy JVM argument**. In Prism, right-click
the instance → **Edit → Settings → Java**, enable **Java arguments**, append the
copied argument once and restart. Keep your other arguments. If you intentionally
disabled automatic attachment, adding the argument will still enable the agent.

Custom menu hiding Mods? Search the instance's `logs/latest.log` for
`Nitro: agent loaded` or `The explicit JVM argument is`. For the latter, copy
only the argument, including any quotes but excluding the final period.
If neither appears, check that Nitro and ZambieLib loaded before editing Java settings.

Pack authors should leave absolute paths out of exports. Remove a manual argument
before moving the instance or deleting the agent file, or Java may fail to start.

## Java setup

Open **Mods > Nitro > Config > Optimize Minecraft**. The preview compares the current launch with
the next one. Toggle Java 25, Agent and Fixes on or off before pressing **Apply**; hover over Fixes to
see the affected keys. Fixes you turned off yourself stay off unless you turn them back on here.
Cancel leaves everything unchanged.
Nitro does not download a runtime, guess memory limits, change garbage collectors or edit global settings.

On Java 24 and newer the page offers Java arguments in place of the agent, and switching to Java 25 adds
them too: `-XX:MetaspaceSize=1G -XX:ReservedCodeCacheSize=512M`. Java otherwise stops to collect garbage each
time the loaded classes or the compiled code outgrow a small limit. On the 470 mod pack they save about a
second of loading, and the longest freeze in the first half minute in the world was 50 to 80 ms instead of
240 to 300 ms. On Java 25 `-XX:+UseCompactObjectHeaders` comes with them, which makes every object in memory
a little smaller. Values you set yourself are kept. A Prism or
Portal profile that uses the launcher's arguments gets a copy of them, so later changes in the launcher's own
settings no longer reach it. In other launchers, use **Copy JVM argument**.

| Launcher | Automatic options | Manual options |
| --- | --- | --- |
| Portal and Prism | Use an installed Java 25 on Java 21-23. Add Java arguments for a faster start. Append an agent fallback to existing per-instance Java arguments. | If arguments are inherited, copy the argument into Edit > Settings > Java with your existing flags. |
| CurseForge | Append the agent fallback to a recognized minecraftinstance.json javaArgsOverride field, and the faster arguments when that field has some already. | Use Profile Options > Additional Arguments for other layouts. Select Java separately. |
| Modrinth and other launchers | Enable Nitro's own automatic attachment and restore supported Nitro performance defaults. | Use Copy JVM argument or Copy Java 25 path in the instance's Java settings. Nitro leaves shared databases untouched. |

The agent normally attaches automatically. The fallback is offered only when attachment failed.
A CurseForge override can replace inherited launcher flags. If you use custom global flags, skip
the automatic argument and copy your desired flags into Profile Options with the fallback.
Selecting Java 25 on a Prism-format instance disables its Java compatibility check. Keep Java 21
if another mod requires it. Java 25 is optional and is not guaranteed to be faster for every pack.

For queued profile changes quit both the game and launcher fully, including its tray icon.
Check `.nitro/optimizer.status` and `.nitro/optimizer.log` before restarting. The helper waits for Minecraft
to close, however long you play, and then up to 6 hours for the launcher. After restarting, check the actual
runtime and agent state. **Restore previous settings** reverts Nitro's changes and preserves unrelated
edits. If startup fails, close the launcher and recover the changed fields from
`.nitro/instance.cfg.before` or `.nitro/minecraftinstance.json.before`. Do not distribute the
`.nitro` directory or absolute agent paths with a pack.

Minecraft's launcher chooses Java before Nitro loads. With Prism closed, Nitro can select an
installed Java 25 for a single profile and save a backup of that profile's settings:

```text
java -jar nitro-1.6.0.jar --configure-prism "path to the Prism instance folder"
```

Pass the folder containing `instance.cfg` and `mmc-pack.json`. Run the command with Java 21 or
newer, then open Prism and launch the instance normally. The command uses an existing Java
installation. The Modrinth App and CurseForge expose Java selection in their launcher settings.

## Nitro's startup agent

Nitro loads its bundled agent automatically when the runtime allows dynamic attach. A
short-lived helper uses the same Java installation and attaches to the game that started it.
The agent speeds up module resolution on Java 21 to 23, Mixin processing, and jar lookups. Java 24
and later already have the faster module resolver.

Set `autoAttachAgent=false` in `config/nitro.properties` to turn off automatic attach for the
instance. Nitro's startup notice offers **Optimize automatically**. Clicking it saves
the setting and the next launch uses it. `agentNotice=false` hides the notice.

If Java blocks dynamic attach or the runtime lacks the Attach API, Minecraft continues loading.
The notice offers the explicit `-javaagent` argument as a fallback. It also offers Java 25 setup
information on older Java versions. An existing `-javaagent` setup takes priority and continues
working across Nitro updates.

```text
-javaagent:<your instance>/.nitro/nitro-agent.jar
```

Use the path Nitro prints for your launcher. Keep that stub while a launcher points at it,
because Java checks the path before Minecraft starts.

## Will it work on my pack

The launch fixes (module resolver, Mixin, the jar handler, the resource index) do
not care what is installed and help any 1.21.1 NeoForge pack. The rest are fixes for specific mods,
and those reach into those mods' private fields and methods, which is not something a mod version
range can promise. So each one declares the fields and methods it needs and Nitro reads the class
out of the installed jar before Mixin sees it. If the mod has changed, that one fix switches itself
off and says so; the game starts either way. A version range is recorded per mod as well and shown
in the log, but it does not block a fix on its own, because the class check is what actually decides
whether a fix can work. `strictVersions=true` goes back to only running fixes on tested versions.

Nitro prints one table when loading finishes listing every fix, whether it is running, and why not
when it is not, so "is this mod doing anything on my pack" is one search in the log.

## What it fixes, and why the problems exist

### Launch: the loader itself

1. **JDK module resolver, `makeGraph`.** Every mod jar without a `module-info` is an automatic
   module. JDK 21 propagates their read edges with three nested loops: minutes of silence before any
   mod class loads (2:16 to 6:04 on this pack). JDK 25 fixed it with a one-line guard. Nitro's
   JVM agent (from the `-javaagent` argument above) retransforms the method to the JDK 25
   algorithm. 0.4 s now.
2. **JDK module resolver, `checkExportSuppliers`.** The split-package check builds a
   package-to-exporter map per module by walking every module it reads: ~1000 x 200k insertions,
   another 3 s. Replaced with an equivalent linear check (same exception on a real split package;
   verified against synthetic 1300-module layers).
3. **Mixin 0.8.7 opcode names.** Mixin describes every instruction of every applied mixin method
   for its activity stack and looks opcode names up with reflection over `Opcodes` each time
   (~5 CPU-seconds). Patched to a cached table.
4. **Mixin config scan.** Every class load asks all 600+ mixin configs "do you target this class".
   A target index answers it; the original loops run over the few configs that can say yes. Up to
   1.5.0 this failed on every class without saying so, and Mixin went on asking all of them. A part of
   Nitro that fails like that is in the log now.
5. **Secure Jar Handler resource lookups.** A resource outside any known package (native library
   folders, `META-INF/services`, root files) is searched by probing all ~1160 module jars. WaterMedia's
   JavaCPP bootstrap alone did hundreds of such lookups (13 s in one constructor). A per-layer jar
   directory index (built once from the zip central directories, ~100 ms) narrows each lookup to the
   jars that contain the directory, or for a file outside any directory, such as a mixin config, to the jars
   that have one of that name. Fallback to full probing for anything that cannot be indexed.
   With or without the agent, WaterMedia's FFmpeg load (about 10 s) also runs on a background
   thread now (`asyncWaterMedia`) instead of holding up the end of mod construction; any WaterMedia
   call that needs FFmpeg waits for it.

6. **Transformed-class cache (experimental, off by default).** Every class the game loads passes through ModLauncher's
   transformer pipeline: launch plugins, Mixin (600+ configs here), coremods, access transformers,
   dist cleaning and stack-map frame computation. With the same mods, configs and launch arguments
   the output is identical on every launch, so Nitro keeps it in `.nitro/classcache` and hands the
   stored bytes back on the next launch. Safety comes from two checks: a fingerprint of the mod
   jars, config files (by content, since mods rewrite them on every launch), launch arguments and
   versions guards the whole cache and wipes it on any change; an MD5 of the untransformed class
   guards every entry, so a changed class is always re-transformed even inside a valid fingerprint.
   Two consecutive launches that never reach "load complete" discard the cache in case a cached
   class was involved. Entries are appended to segment files on a background thread and read back
   memory-mapped, so nothing is copied that is not used.

   It is off by default since 1.2.0, behind `experimentalClassCache`. The premise that the output
   is identical on every launch rests on every transformer being a pure function of its input,
   and mixin config plugins are not: they decide what to apply while classes go through the
   pipeline, and some keep state between decisions. A class served from the cache skips that, and
   neither the fingerprint nor the per-class hash can tell whether a plugin would have decided the
   same way. With a gain of a few seconds, that is not a trade to make by default.

All six are applied through `java.lang.instrument` retransformation from Nitro's ModLauncher
transformation service, i.e. before the game module layer exists, and all six need the agent. Class shapes are unchanged;
only method bodies are swapped for delegations to hook classes on the bootstrap class path.

**Mod jars opened in parallel (1.6.0).** FML opens the jars in the mods folder one after another.
Nitro opens all of them on up to eight threads, most of it while the startup agent is still loading, and
hands each one over when its turn comes. FML still picks the jars and their order, and a jar that will not
open goes back to FML so its error message is the usual one. Jars inside of jars are opened along with them.
FML gets the first one when the last one is open: Java's file systems for jars are not safe to read while
another thread adds one. The gain is largest on the first launch after a reboot, when nothing is in the disk
cache. This one needs the agent too.

**Mixin reads ahead (1.6.0).** Before the first class of the game can load, Mixin reads every mixin and
every class one is meant for, 10,000 files one after another. Several threads read them ahead of it now.

**Classes of the last launch (1.6.0).** Most of a launch happens on one thread, and much of that is loading
classes. Nitro keeps a list of the classes a launch used (`.nitro/class-list.gz`) and loads them on idle
cores the next time (`classPreload`). Only classes without mixins, and only once everything they extend
is there, so that these threads never wait for the game or the other way round. Loading a class does not
run any of its code.

**Java 24 and newer (1.6.0).** The split-package check of item 2 came back in another form in newer
versions of Java, and is replaced there as well. Connector opened every jar once more to see if it is a
Fabric mod; it gets the answer from the first time.

### Launch: resource reload

**Models on demand (1.6.0).** ModernFix can bake a model when it is first shown instead of baking
all of them at startup, but leaves that off. Nitro turns it on (`lazyModels`) unless
`modernfix-mixins.properties` says otherwise. Mods that expect every model to exist up front can
end up with missing ones; if that happens, set `lazyModels=false`.

**One bake per model (1.6.0).** For packs that do load every model: each block state is registered
as its own model, 4.77 million of them on a 470-mod pack, though states of one block often share a model
object. Minecraft baked, resolved and collected dependencies for every one. Nitro does it once per
object (`fastModels`). Matching variants such as `facing=north,open=true` to block states is
arithmetic now rather than a test of every state against every variant, and Athena's per-block
lookup is no longer repeated for each state of the block.

**Voxel shapes (1.6.0).** Merging boxes into one shape walks every voxel through three nested
callbacks, and mods with detailed blocks build thousands of such shapes while registering. Nitro
merges a row of up to 64 voxels with one bit operation (`fastShapes`): 3.6 times faster on a set of
random shapes, with the same result.

**Scans over every block and item (1.6.0).** Some mods go through the whole registry or all 4.35 million block
states while the loading screen waits. MoreCulling's shapes are marked as out of date with one counter instead
of a visit to each state, Moonlight tells names without a color apart before it tries all colors on them, the
Create submarine mod asks each block once whether it glows, and Resourceful Lib's block outlines are worked out
next to the rest. Easy Anvils, Easy Magic, Visual Workbench and Diagonal Blocks skip the other states of a block
they have nothing to do with. Moonlight's generated resource packs use all cores, and FancyMenu's intro and
ExtraSounds' list are read ahead. Moonlight could also mix up a generated tag for blocks with the one for items,
which made Every Compat's beams count as planks in some launches; they are kept apart now.

7. **Resource misses.** Every mod jar is a resource pack; a lookup for a file that does not exist
   asks every pack owning the namespace and each probes a zip file system. Nitro answers misses from
   an in-memory index (ModernFix's file tree when present, a walk otherwise) with a per-namespace
   top-level directory pre-check. Without ModernFix each index costs one walk of the pack, so they
   are built for every pack at once on several threads when a reload starts, rather than one at a
   time on the reload thread as each pack is first missed.
8. **Model visibility.** ModernFix loads models lazily, but a handler that walks the whole model
   registry forces every model to load on one thread. Handlers verified to touch only their own
   models (DragonLib, VanillaBackport, Goety, Alex's Mobs) get ModernFix's SELF_AND_DEPS view, and
   that view is now a small materialised set from a per-reload namespace index instead of a filter
   over all 4.36 million locations.
9. **Model universe reuse.** ModernFix rebuilds the list of every model location twice per reload
   (one per model event) and Puzzles Lib rebuilt it once per callback pass. It is now built once and
   shared: the second ModernFix helper takes it over, Puzzles Lib iterates a filtered snapshot.
10. **JAOPCA remaps** walked the full registry once per remap target (5.7 s). Direct lookups now.
11. **MoreCulling shape cache.** MoreCulling computed a culling shape for all 4.35 million block
    states at reload, which loaded most block models on the render thread (30+ s of the apply
    phase). The cache is lazy: computed on first use during chunk meshing, same values.
12. **Elysium API condition probes** rebuilt the `_condition.json` location per pack per lookup;
    now remembered per thread while the same asset is probed across packs.
13. **ModernFix attribute interning** hashed every Puffish Attributes template (base value NaN) into
    one bucket where nothing is ever equal: quadratic, 4.5 s of the serial setup chain. NaN
    templates hash by identity now (they were never de-duplicated anyway).

### In game

**Leaves inside trees (1.6.0).** A leaf face with two or more leaves in front of it is left out of
the chunk mesh (`leafCulling`), in vanilla and Sodium alike. Two layers stay, so trees do not look
hollow. Off when MoreCulling or Cull Leaves is installed.

**The HUD as a picture (1.6.0).** With many mods adding bars, maps and tooltips, the HUD can cost more
than the world. It is drawn 60 times per second (`hudRefreshRate`) and the picture reused in the
frames between. The crosshair, camera overlays and any layer Nitro sees blending with the world are
still drawn every frame (`hudCache`). Only matters above about 80 FPS.

**Shadows for more than one frame (1.6.0).** For its shadows a shader pack draws the world a second time
from the sun, mobs and your own character included. With Iris, Nitro does that at most 90 times per second
(`shadowRefreshRate`) and uses the picture for the frames between. It moves along with the camera, so
shadows of the ground stay exactly where they are; the shadow of something that moves can be one refresh
late. 30 to 45 helps a PC where shadows take most of a frame. Packs whose coloured block light spreads
with each shadow pass keep drawing it in every frame.

**Mobs and machines behind walls (1.6.0).** A background thread follows lines through the blocks to
each mob and block entity, and hidden ones are not drawn (`hiddenEntities`). Off when Entity Culling
is installed.

**Particles (1.6.0).** Light is looked up once per tick instead of once per frame, and particles in
empty air skip the search for blocks (`fastParticles`). Off when Particle Core is installed.

**Frame pacing (1.6.0).** An FPS limit ends each frame on time instead of a few milliseconds off
(`preciseLimiter`). In the background the game draws 30 FPS (`backgroundFps`), and without ModernFix
worker threads give way to the render thread (`workerPriority`). The inventory opens on the next frame
instead of the next tick (`instantInventory`), and screenshots no longer stop the game
(`asyncScreenshots`).

**Dynamic resolution (1.6.0, off by default).** While the graphics card cannot reach
`dynamicResolutionFps`, the world is drawn with fewer pixels and sharpened back to full size. The hand,
HUD and menus stay at full size. Not used with shader packs or Fabulous graphics.

**Shader packs that crash (1.6.0).** If the game dies while Iris is loading a shader pack, the next
start has shaders off instead of crashing again (`shaderCrashGuard`). The pack stays selected.

**Checked on your PC.** After half a minute in a world Nitro compares frame times with `hudCache`,
`shadowRefreshRate`, `hiddenEntities` and `fastParticles` on and off for a few seconds each. One that makes frames slower is
turned off until the next start; the log has the numbers (`selfCheck`). `/nitro benchmark` measures 20
seconds and says whether the processor or the graphics card is the limit, `/nitro benchmark compare`
does it with those features on and off in turns.

Terrain itself is left to Sodium, which Nitro runs next to.

### World join (client and dedicated server)

14. **Async JEI.** JEI's startup ran 3.5 minutes on the render thread after joining ("inventory
    freeze", 10 FPS). Only the parts that must touch client state stay on the render thread
    (~10 s); recipe registration and the search index build on a low-priority background thread,
    with a fallback to the stock startup. This one re-implements `JeiStarter.start()` rather than
    calling JEI's public API, so it applies to a JEI version range (`jeiVersions`, default 19.53
    through 19.70.0.469). Nitro detects differences in JEI's config and loader APIs when the first
    world is joined, and Nitro checks that everything it touches is present before it takes the
    startup over. When something does not fit, JEI starts normally and Nitro says why in the log.
15. **Directory packs in memory.** Packs that are folders on disk (`datapacks/`, KubeJS, Moonlight's
    `dynamic-*-pack-cache`, where the Sawmill mod keeps ~27,000 recipe files) were opened file by
    file on every data pack reload; each open costs milliseconds when antivirus inspects it (70 s
    of an otherwise idle reload was measured). Each such pack is now read once into memory with all
    cores and served from there; when Moonlight regenerates a pack, the bytes it writes are reused
    directly. Vanilla directory packs and Moonlight's own pack class are both covered. Reading
    with all cores still took 11 to 13 s for Sawmill's pack on most world joins, so large folder
    packs also keep a compressed snapshot in `.nitro/packs`: a file whose size and modification time
    are unchanged comes from it, and only changed files are opened. Sawmill's pack now loads in
    83 ms.
16. **Farmer's Delight tool-ability ingredients** ("any knife") resolved their item list by making a
    stack for every one of 100k items, once per recipe using them, and the recipe pipeline (KubeJS,
    JEI, Almost Unified) asked each of them. Resolved once per ability and shared.
17. **Sable physics block properties** were applied to every block state once per dimension
    constructed (46 dimensions, ~0.3 s each, all on the server thread while the world opens). The
    properties live on the global block states, so they are applied once per data pack load.
18. **Hexerei woodcutter recipes** were derived by scanning all crafting recipes once per log item
    and the full recipe list once per plank item. The scan is pre-filtered to wood-result crafting
    recipes; every original check still runs on that short list.
19. **MEGA Cells compression discovery** compared every compression recipe against every
    decompression recipe; reverse candidates are indexed first.
20. **Relics creative tabs** streamed the entire item registry for every creative tab built (~100
    tabs per world join, on both sides). Only Relics' own items are scanned.
21. **Failed mob spawns.** Some mods query a mob's equipment while it is still being constructed
    (Forbidden Arcanus hook, hit by the Spawn mod's clams); the lists are not assigned yet, the
    query throws, the mob never spawns and the server retries every tick with a stack trace each
    time (600 per few minutes here). Such early queries now answer with an empty stack, which is
    what the mob holds at that moment.
22. **Creative tabs built three times per join (1.6.0).** ComputerCraft builds all of them when the
    server starts so that scripts can ask which tabs an item is in, JEI builds them for its list, and
    Copycats+ builds them again because ComputerCraft left them marked as the server's. ComputerCraft's
    build now waits until a script asks. Every Compat made each build slow: all of its block sets did
    their work for every tab in the pack and threw it away for all but one. They only run for their own
    tab now.
23. **Composter Compatibilities (1.6.0)** went through every recipe once per compostable item, 13,000
    times here. Recipes are sorted by result once.
24. **Unlocking recipes (1.6.0).** Every recipe has an advancement waiting for it, and each unlocked
    recipe asked all of them. Quark unlocks all recipes for a new player, which froze the server for
    about four seconds. Only the advancements waiting for that recipe are asked now.
25. **Registration from several threads (1.6.0).** Mods fill the dispenser, fire and item property
    tables during parallel setup without waiting for each other, which can lose entries or crash. They
    take turns now (`safeRegistries`).
26. **KubeJS (1.6.0)** reads every recipe a second time for its scripts. All cores read them together:
    55,000 recipes in 0.3 s.
27. **Sawmill (1.6.0)** worked out which items can be made from wood by going through all recipes until
    nothing changed any more. Following each recipe from its ingredients takes one pass.
28. **Work the server does not have to wait for (1.6.0).** Composter Compatibilities' list of what can be
    composted and Zeta's sorting of all recipes by ingredient held up the first tick. Both run next to the
    server now; the result is handed over on the server thread, and everything that needs it waits for it.
29. **One pass instead of many (1.6.0).** FramedBlocks looks at a block's type before its shape, Field
    Guide finds entries by name instead of comparing every name, Chisels & Bits keeps its list of all
    blocks, and Sable's properties are applied on all cores.
30. **Registries (1.6.0).** Minecraft looks through all packs for biomes, then for structures, and so on. The
    searches run at the same time; loading stays in order.
31. **Packets in single-player (1.6.0).** NeoForge writes each packet out to measure it and cuts large ones up,
    which a real connection needs. Single-player packets never leave the game and go straight through.
32. **While the world opens (1.6.0)**, the creative tabs JEI needs are filled once in the background, and
    Iris prepares the shader pack for the dimension you are in.
33. **World data read ahead (1.6.0).** Recipes, advancements, loot tables, tags and data maps are found and read
    by all cores while Minecraft is still loading registries, each in its turn, and loot tables are decoded on
    several threads. Which file wins and the order of the results stay the same.
34. **Ingredients (1.6.0).** The recipe book asks every ingredient which items fit it, just before the world
    appears. Idle cores do that while the server starts, and the answers are kept as usual.
35. **(Experimental, off)** parallel recipe decoding: no measured gain on this pack.

## Measured (same PC, same launcher, same 1017 mods)

| Launch to world screen | |
|---|---|
| Original | 6:53 |
| Round 1 (resolver, async JEI) | 4:36 |
| Round 2 (resource index, DragonLib visibility, Puzzles cache) | 3:22 |
| Round 3 (loader patches, MoreCulling, shared model universe; two runs) | 1:58, 2:02 |
| Round 5, class cache cold (six runs) | 1:38 - 1:55 |
| Round 5, class cache warm (two runs) | 1:35, 1:47 |

| World join (quick play, existing world) | before round 4 | after |
|---|---|---|
| Client resource reload start to player joined | 3:13 | 2:29 - 2:38 (round 4), 2:02 - 2:08 (round 5: Moonlight cache packs read with 16 threads and staged bytes; warm class cache verified on a world join) |
| Data pack apply on the render thread | 49 s | 32 s |
| Server start to player joined (46 dimensions) | 95 s | 55 - 61 s |
| Failed mob spawns in the first minutes | 605 | 0 |

Dedicated server (the `server-pack` copy, 767 mods, run locally with Nitro): 105 s to "Done", then
1024 chunks force-loaded with all 16 worker threads busy in world-gen noise and 20 TPS held. What
holds the server thread after "Done" is mods' server-started work (creative tab builds, recipe
availability scans, Terrablender biome lists), about a minute on this pack.

Launch phase B (ModLauncher start to Nitro's service loading) varies between 2.5 and 14 s with the
state of the OS file cache and antivirus scanning of the 1017 jars; it runs before any Nitro code.

Launch-to-menu times on this PC scatter by about 15 s between identical runs, so the class cache's
gain (about 5-10 s on the critical path; the transformer work it removes mostly ran on parallel
class-loading threads) is at the edge of what two runs can resolve, and it is no longer on by default
(see item 6). Under one minute to the menu is
not reachable by a mod on this pack: after all patches the launch is ~14 s of jar opening and
discovery, ~15 s of bootstrap class loading, ~38 s of the mods' own constructors and setup, ~28 s
of resource reload and ~15 s of the final apply, and the middle three are the mods' own code.

### 1.5.0 and 1.6.0

A later pack with about 470 jars in the mods folder, on Java 25 with 16 GB of memory and a shader pack. 1.5.0
was launched once, the others are averages of four and two launches right after one another.

| | 1.5.0 | 1.6.0 | 1.6.0 after Optimize |
|---|---|---|---|
| Start to usable menu | 132 s | 35 s | 34 s |
| Menu to playable world | 99 s | 15 s | 14 s |
| Together | 3:51 | 0:50 | 0:48 |
| FPS standing in the world | 201 | 227 | 228 |

The first launch after doing something else with the PC takes up to 10 seconds longer, because the files have
to come from the disk again. Much of the difference at startup is `lazyModels`, so a pack that already had
ModernFix's dynamic resources on gains less there. The FPS depend on what is on screen. In the world Nitro
measured 2.5 ms per frame with the HUD cache and 3.0 ms without, and 2.5 ms with shadows used for more than
one frame and 3.1 ms without.

## World generation and tick lag (measured, not yet fixed)

Profiling a world join and a dedicated-server boot on this pack shows where the server thread and
the CPU go while chunks generate:

- **Moog's Paths** runs `max(2, cores/4)` path-finding threads (4 here) at full load for minutes
  after a world opens. Each A* step samples a complete terrain-noise column
  (`NoiseBasedChunkGenerator.getBaseHeight`), so those threads were the busiest threads in the whole
  recording, ahead of every chunk worker. On a host with few cores this is CPU the server thread
  needs. `pathfindThreads` caps the pool.
- **Thread oversubscription on the client**: Smooth Boot raises the vanilla worker pool to 15
  threads, C2ME adds 7, Moog's Paths 4, plus render and integrated-server threads, on 16 logical
  CPUs.
- **Server heap**: the dedicated server pack ran out of memory once on its 5 GB heap during data
  pack loading and boots reliably with 8 GB; a heap at its limit spends its time in garbage
  collection, which shows up as "Can't keep up" and frozen mobs.
- **World start** (integrated and dedicated): recipe matching through BCLib's recipe sorting,
  Relics creative-tab rebuilds, TerraBlender's deferred biome list evaluated once per dimension
  (46 here) and per Moonlight fake level, each a few seconds of server thread before the first tick.
- **Joining a dedicated server** with the updated pack failed outright: Krypton FNP overwrites the
  packet frame decoder with a hard 2 MB limit, defeating Packet Fixer, and the registry/tag sync of
  1000+ mods exceeds it. Removed on both sides.

## Config

`config/nitro.properties` (created on first launch; missing keys are appended on upgrade):

| key | default | meaning |
|---|---|---|
| `resolverPatch` | true | JDK module-resolver hot patches (makeGraph, checkExportSuppliers) |
| `loaderPatches` | true | Mixin opcode table, Mixin config index, SecureJarHandler directory index |
| `classPreload` | true | load the classes the last launch used on idle cores, ahead of the game (needs `loaderPatches`) |
| `parallelJars` | true | open the mods folder's jars on several threads (part of `loaderPatches`) |
| `lazyModels` | true | switch on ModernFix's dynamic resources unless its own config sets it |
| `fastModels` | true | bake each blockstate model once, look up variant states directly |
| `fastShapes` | true | merge voxel shapes 64 voxels at a time |
| `leafCulling` | true | skip leaf faces behind two or more leaves |
| `hudCache` | true | reuse the HUD's picture between redraws |
| `hudRefreshRate` | 60 | HUD redraws per second |
| `shadowRefreshRate` | 90 | shadow redraws per second with an Iris shader pack; 0 draws them in every frame |
| `hiddenEntities` | true | do not draw mobs and block entities behind solid blocks |
| `fastParticles` | true | particle light once per tick, no collision search in empty air |
| `preciseLimiter` | true | end frames on time when an FPS limit is set |
| `backgroundFps` | 30 | highest FPS while another window has focus, 0 = no limit |
| `workerPriority` | true | background threads give way to the render thread (without ModernFix) |
| `instantInventory` | true | open the inventory on the next frame |
| `asyncScreenshots` | true | take screenshots without stopping the game |
| `dynamicResolution` | false | draw the world smaller while the graphics card cannot keep up |
| `dynamicResolutionFps` | 60 | FPS `dynamicResolution` aims for |
| `dynamicResolutionMinimum` | 50 | smallest world size in percent of the window's width |
| `selfCheck` | true | measure the switchable features in the world, turn off what is slower |
| `shaderCrashGuard` | true | start with shaders off after a crash while a pack was loading |
| `safeRegistries` | true | mods register dispenser, fire and item property entries one at a time |
| `asyncJei` | true | JEI startup off the render thread (only for the tested JEI build) |
| `asyncJeiPriority` | 3 | thread priority of the JEI startup thread (1-10) |
| `parallelRecipes` | false | experimental parallel recipe JSON decoding |
| `resourceIndex` | true | answer resource-pack misses from an in-memory index |
| `directoryPackCache` | true | read folder-based data packs (datapacks/, KubeJS, Moonlight caches) into memory per reload |
| `directoryPackSnapshot` | true | keep a compressed copy of large folder packs in `.nitro/packs`; unchanged files come from it instead of being opened |
| `asyncWaterMedia` | true | load WaterMedia's FFmpeg libraries on a background thread instead of in its mod constructor |
| `modelVisibilityBuiltin` | true | apply the built-in verified list (dragonlib, vanillabackport, goety, alexsmobs) |
| `modelVisibilityRestrict` | dragonlib | additional mod ids limited to own+dependency models |
| `modelLocationCache` | true | share the model universe between the two model events / Puzzles Lib |
| `jaopcaRemapFix` | true | direct lookups instead of a registry walk |
| `lazyCullingShapes` | true | MoreCulling culling shapes computed on first use |
| `worldLoadFixes` | true | Sable once per data pack load, Hexerei pre-filter, Farmer's Delight ingredient cache, Relics tab scan, MEGA Cells index, Every Compat and ComputerCraft creative tabs, Composter Compatibilities, recipe unlocks, KubeJS, Sawmill, Zeta, FramedBlocks, Field Guide, Chisels & Bits, registry loading, single-player packets, recipes, tags and loot tables read ahead, creative tabs and shaders ahead of time |
| `spawnFixes` | true | empty stack for equipment queries during mob construction |
| `experimentalClassCache` | false | experimental: keep transformed class bytes in `.nitro/classcache` and reuse them while mods and configs are unchanged; can mis-patch packs whose mixin plugins track state (see item 6) |
| `compatFixes` | true | load-order fix for Create Ore Excavation's KubeJS plugin; faster startup scans in Moonlight, Every Compat, Resourceful Lib, ExtraSounds, Easy Anvils, Easy Magic, Visual Workbench, Diagonal Blocks and the Create submarine mod |
| `pathfindThreads` | 0 | cap Moog's Paths' background path-finding pool (0 = the mod's max(2, cores/4)); suggested 1 on a small dedicated server |
| `startupReport` | true | log readiness milestones and the fix table |
| `detailedDiagnostics` | false | time reload listeners and model events, and record playable frame and GC measurements |
| `strictVersions` | false | only apply a mod-specific fix when that mod's version is one Nitro was tested against, on top of the class check that always runs |
| `startupProfiler` | true | sample the loading threads and report where launch time went, including time spent waiting on the network |
| `jeiVersions` | `[19.53,19.70.0.469]` | JEI version range the async startup applies to |
| `autoAttachAgent` | true | load Nitro's bundled agent automatically during startup |
| `agentNotice` | true | offer agent setup from the main menu |

Any key also works as a JVM argument: `-Dnitro.config.<key>=<value>` wins over the file, which is
what you want when one launch script drives several servers, or when bisecting a problem without
editing the file. Keys in the file that this build does not use are reported in the log and left
alone.

## What Nitro cannot fix, and what does

The startup profiler exists because most of what is left after the launch patches is not Nitro's to
fix. It samples the loading threads a few times a second and reports which mods the time went to,
marking entries that are not mods, and it counts time spent blocking on the network separately.
That last one is worth calling out: mods fetching supporter lists, update checks and cosmetics while
the game loads can add minutes on a bad connection, and no amount of patching from the inside makes
a socket read faster. [Save My Shaky Network](https://modrinth.com/mod/smsn) blocks those calls per
mod without changing what the mods do. For worldgen speed, which Nitro does not touch,
[Fast Noise](https://modrinth.com/mod/zfastnoise) and C2ME are the answer; for recipe matching,
[FastSuite](https://modrinth.com/mod/fastsuite) (Nitro's experimental `parallelRecipes` stands down
when it is installed).
Just Enough Threads takes over JEI's startup the same way Nitro's async JEI does, so Nitro leaves
JEI to it when both are installed.

`tools/MixinSweep.java` is a check for pack authors: it reads a mods folder and lists mods whose
patches on other mods no longer fit (a method that was renamed, a call that moved), so a mass update
can be checked before the game is started rather than one crash at a time. `tools/LinkSweep.java` is the
other half: it finds ordinary calls between mods that no longer resolve, and can try a jar swap on
paper (`--without`, `--with`) before you make it.

## Help

Questions, or want to share your pack's numbers? Join [ZambieD's Discord](https://discord.gg/CzyVaqb).
Found a bug or a fix that misbehaves on your pack? Open a
[GitHub issue](https://github.com/TinsleyDevers/Nitro/issues) and paste the output of **Copy report**
from **Mods → Nitro → Config**, plus your `logs/latest.log` if the game didn't start.

## Building

Requires JDK 21 (a toolchain is auto-detected/provisioned) and ZambieLib in the local maven repo
(`gradlew publishToMavenLocal` in the ZambieLib project first).

```
gradlew build
```

Output: `build/libs/nitro-<version>.jar` (distributable). `build/embedded/nitro-mod-<version>.jar`
(inner mod jar), `agent/build/embedded/nitro-agent.jar` (the agent) and
`agent/build/embedded/nitro-agent-stub*.jar` (the loader players point `-javaagent` at) are what
it embeds.

## License

Nitro is released under the [MIT License](LICENSE).

Opening jars in parallel, turning on ModernFix's dynamic resources and speeding up shape merging were
prompted by [SwiftBoot](https://github.com/Coldobird/swiftboot). The code here is Nitro's own.

## Layout

- `agent/` - the JVM agent: `stub.NitroAgentStub` (the `-javaagent` entry point; finds the Nitro jar
  in the mods folder and loads its agent onto the bootstrap class path), `NitroAgent`,
  `boot.ResolverPatch` (+ `FastGraph`,
  `FastExports` = the fast algorithms), `boot.NitroBoot` (hands the Instrumentation to the
  launcher), `boot.NitroHooks` (call targets for the loader patches), `boot.NitroProfiler` (the
  startup sampler; it is on the bootstrap class path so it can run before the game layer exists).
- `launcher/` - the service-layer half: `NitroTransformationService` -> `AgentLoader` ->
  `LoaderPatches` (Mixin / SecureJarHandler retransformations), `ResourceIndexFilter`,
  `MixinConfigIndexer`, and `NitroDependencyLocator` (registers the embedded mod jar with FML,
  needed because FML refuses to load a service-layer jar as a mod a second time).
- `src/` - the mod: `jei` (async startup), `resources.PackIndex` / `DirectoryPackCache`,
  `client.ModelUniverse` / `NamespaceIndex` / `PuzzlesModelView`, `compat.ModTargets` (what each fix
  needs from the mod it patches, and the decision) and `compat.NitroReport` (the table), and the
  mixins under `mixin/` (modernfix, puzzles, jaopca, moreculling, elysium, resources, sable,
  hexerei, farmersdelight, relics, megacells, spawn, random, telemetry), gated by
  `NitroMixinPlugin`.
- `common/` - `NitroSettings`, compiled into both halves (relocated for the launcher half, since two
  modules may not export the same package).

## Notes

- Files extracted at runtime live in `<instance>/.nitro/` and are safe to delete, except
  `nitro-agent.jar` while the JVM argument points at it. Nitro deletes `.nitro/classcache`
  itself while the experimental class cache is off.
- Automatic attach runs a short-lived local Java helper. Its diagnostic output is in `.nitro/attach.log`.
- Every patch logs one line when applied and one warning when skipped; nothing is silent.
