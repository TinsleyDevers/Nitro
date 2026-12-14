# Nitro release checks

Run the Gradle build first. Test the packaged JAR alongside the matching NeoForge 1.21.1
ZambieLib release in a clean instance. Use a disposable world for client tests.

| Environment | Java | JEI | Checks |
|---|---|---|---|
| Dedicated server (CI) | 21 and 25 | absent | Ready milestone, data reload report, clean shutdown |
| Prism | 21 | absent | Main menu, two world entries, open inventory on both, config save and restart |
| Prism | 25 | 19.53.0.425 and 19.70.0.469 in separate runs | Inventory, JEI search, recipe display and rejoin |
| Modrinth App | launcher default | 19.70.0.469 | Agent result, inventory, JEI search, recipe display and rejoin |
| CurseForge | launcher default | 19.70.0.469 | Agent result, inventory, JEI search, recipe display and rejoin |

For the client runs, enable **Detailed performance diagnostics** in Nitro's Config screen and
restart. Begin at the main menu. Enter a world and open the inventory. With JEI installed, search
for an item and open a recipe. Leave to the menu and rejoin, then repeat the inventory and JEI
steps. Save the copyable report. Check the UI itself and validate the resulting log with
`python tools/smoke.py client-log /path/to/latest.log --jei`. Omit `--jei` when JEI is absent.
The validator checks screen and readiness markers. Search results and rendering are visual checks.
Pass `--world-phases` on a test world that uses the vanilla recipe-sync packet to require timed
login callbacks, recipe application, and the first terrain render pass in both sessions.

The build workflow's optional dedicated-server jobs use the packaged JAR. Enable
`server_smoke` on a manually dispatched run only if you accept the
[Minecraft EULA](https://www.minecraft.net/eula). They run on disposable GitHub-hosted runners.

## Performance comparisons

For speed comparisons, capture at least three runs per configuration. Alternate configurations
on the same machine and keep the mod list, Java build, heap, GC, settings, and world fixed.
Record cold and warm launches separately. Compare the median and range of **menu ready**,
**world ready for input**, and **JEI ready**. Count background JEI work separately from the
world's input-ready time.

For hitch comparisons, take a fixed route in the same world with the same view distance and
frame limit. Copy the report after following the route. Compare p95 and p99 frame intervals,
longest GC pause, and heap after GC. Reload listener work may overlap. Its summed task time
and elapsed wall time represent different measurements.

### Profile a launch before resource reload

Temporarily add the following JVM argument in the launcher's instance settings. Start at the main
menu and keep a copy of that launch's `latest.log` alongside the JFR recording. Choose a longer
duration for packs that take over three minutes to reach their first resource reload.

```text
-XX:StartFlightRecording=settings=profile,duration=180s,filename=nitro-startup.jfr
```

Analyze them on the machine that recorded the launch with JDK 21 or later.

```text
java tools/LaunchReport.java profile nitro-startup.jfr latest.log
```

The report ranks sampled execution and recorded waits or I/O before the first resource reload.
Worker threads overlap, so recorded thread-seconds can exceed the time a player waited. Keep
profiling off during the timed benchmark.

### Compare the two builds

Save each run's log immediately. Collect five pairs with the baseline and candidate adjacent on
the same machine. Reverse the order within every other pair. Pass baseline logs in the first
argument of each pair regardless of run order. Compare warm and cold groups separately. For a
world and JEI benchmark, enter exactly one world per launch.

```text
java tools/LaunchReport.java compare base1.log new1.log base2.log new2.log base3.log new3.log base4.log new4.log base5.log new5.log
```

For the JEI text reuse experiment, run one matched group with
`experimentalJeiSearchReuse=false` and one with `true`. On each build, compare search results
for normal names, aliased names, and tooltip text, including after a language change and
after leaving and rejoining. The cache holds text and clears on locale change. The current
world still supplies all tooltips, ingredients, and search-index entries.
