import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordingFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Local reporting for startup recordings and matched benchmark runs. Run with JDK 21 or newer. */
class LaunchReport {
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("ddMMMyyyy HH:mm:ss.SSS", Locale.ENGLISH);
    private static final Pattern RELOAD = Pattern.compile("^\\[([^]]+)] .*Reloading ResourceManager:");
    private static final Pattern MENU = Pattern.compile("Nitro diagnostics: Main menu ready at (\\d+) ms");
    private static final Pattern MODERNFIX_MENU = Pattern.compile("Game took ([0-9.]+) seconds to start");
    private static final Pattern WORLD = Pattern.compile("Nitro diagnostics: World ready for input at (\\d+) ms .*?\\((\\d+) ms since phase start\\)");
    private static final Pattern JEI = Pattern.compile("Nitro diagnostics: JEI ready at (\\d+) ms");

    public static void main(String[] args) throws Exception {
        if (args.length == 3 && args[0].equals("profile")) {
            profile(Path.of(args[1]), Path.of(args[2]));
        } else if (args.length >= 11 && args.length % 2 == 1 && args[0].equals("compare")) {
            compare(args);
        } else {
            throw new IllegalArgumentException("Use profile recording.jfr latest.log or compare baseline1.log candidate1.log ... (five or more pairs)");
        }
    }

    private static void profile(Path recording, Path log) throws Exception {
        Instant reload;
        try (var lines = Files.lines(log)) {
            reload = lines.map(RELOAD::matcher).filter(m -> m.find()).map(m ->
                LocalDateTime.parse(m.group(1), LOG_TIME).atZone(ZoneId.systemDefault()).toInstant())
                .findFirst().orElseThrow(() -> new IllegalArgumentException("The log has no client resource reload timestamp"));
        }
        Map<String, Long> samples = new HashMap<>();
        Map<String, Long> waits = new HashMap<>();
        try (var file = new RecordingFile(recording)) {
            while (file.hasMoreEvents()) {
                var event = file.readEvent();
                if (!event.getStartTime().isBefore(reload) || event.getStackTrace() == null) {
                    continue;
                }
                var frames = event.getStackTrace().getFrames();
                if (frames.isEmpty() || idle(frames)) {
                    continue;
                }
                switch (event.getEventType().getName()) {
                    case "jdk.ExecutionSample", "jdk.NativeMethodSample" -> samples.merge(site(frames), 1L, Long::sum);
                    case "jdk.ThreadPark", "jdk.JavaMonitorEnter", "jdk.FileRead", "jdk.SocketRead" -> {
                        if (event.getThread() != null) {
                            Instant end = event.getEndTime().isBefore(reload) ? event.getEndTime() : reload;
                            long nanos = Duration.between(event.getStartTime(), end).toNanos();
                            if (nanos > 0) {
                                waits.merge(event.getThread().getJavaName() + " / " + site(frames), nanos, Long::sum);
                            }
                        }
                    }
                    default -> {}
                }
            }
        }
        if (samples.isEmpty()) {
            throw new IllegalArgumentException("No execution samples before client reload. Check that the recording and log are from the same launch.");
        }
        System.out.println("Before first resource reload");
        System.out.println("Sampled execution sites");
        top(samples).forEach(e -> System.out.printf("%8d  %s%n", e.getValue(), e.getKey()));
        System.out.println("Recorded waits and I/O (thread-seconds, concurrent across threads)");
        top(waits).forEach(e -> System.out.printf(Locale.ROOT, "%8.2f  %s%n", e.getValue() / 1e9, e.getKey()));
    }

    private static boolean idle(List<RecordedFrame> frames) {
        return frames.stream().anyMatch(f -> {
            String method = f.getMethod().getName();
            String owner = f.getMethod().getType().getName();
            return method.equals("getTask") && owner.equals("java.util.concurrent.ThreadPoolExecutor")
                || method.equals("awaitWork") && owner.equals("java.util.concurrent.ForkJoinPool")
                || method.equals("mainLoop") && owner.equals("java.util.TimerThread")
                || method.equals("takeTask") && owner.startsWith("io.netty.")
                || method.equals("GetQueuedCompletionStatus0") && owner.equals("sun.nio.fs.WindowsNativeDispatcher")
                || method.equals("eventLoop") && owner.equals("sun.awt.windows.WToolkit")
                || method.equals("wait") && owner.equals("sun.nio.ch.WEPoll")
                || owner.contains("WatchService") || owner.contains("FileWatcher")
                || method.startsWith("remove") && owner.equals("java.lang.ref.ReferenceQueue")
                || method.equals("take") && owner.equals("java.util.concurrent.LinkedBlockingQueue")
                || method.equals("waitForTasks") && owner.equals("net.minecraft.client.sounds.SoundEngineExecutor");
        });
    }

    private static String site(List<RecordedFrame> frames) {
        String category = "other";
        String ownerSite = null;
        for (RecordedFrame frame : frames) {
            String owner = frame.getMethod().getType().getName();
            String method = frame.getMethod().getName();
            if (ownerSite == null && !owner.startsWith("java.") && !owner.startsWith("jdk.")
                && !owner.startsWith("sun.") && !owner.startsWith("org.slf4j.")) {
                ownerSite = owner + "." + method;
            }
            if (owner.startsWith("org.spongepowered.asm.") || owner.contains("ClassTransformer")) {
                category = "class transformation";
                break;
            }
            if (owner.contains(".moddiscovery.") || owner.startsWith("java.lang.module.")) {
                category = "discovery/module resolution";
                break;
            }
            if (owner.endsWith("DeferredRegister") || owner.endsWith("MappedRegistry") || owner.endsWith("RegisterEvent")) {
                category = "registry work";
                break;
            }
        }
        return category + " / " + (ownerSite != null ? ownerSite :
            frames.getFirst().getMethod().getType().getName() + "." + frames.getFirst().getMethod().getName());
    }

    private static List<Map.Entry<String, Long>> top(Map<String, Long> totals) {
        return totals.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
            .thenComparing(Map.Entry.comparingByKey())).limit(15).toList();
    }

    private record Run(long menu, long world, long jeiAfterWorld) {}

    private static Run readRun(Path log) throws Exception {
        long menu = -1, fallbackMenu = -1, world = -1, worldReady = -1, jei = -1;
        try (var reader = Files.newBufferedReader(log)) {
            for (String line; (line = reader.readLine()) != null;) {
                var menuMarker = MENU.matcher(line);
                if (menu < 0 && menuMarker.find()) menu = Long.parseLong(menuMarker.group(1));
                var fallback = MODERNFIX_MENU.matcher(line);
                if (fallbackMenu < 0 && fallback.find()) fallbackMenu = Math.round(Double.parseDouble(fallback.group(1)) * 1000);
                var worldMarker = WORLD.matcher(line);
                if (world < 0 && worldMarker.find()) {
                    worldReady = Long.parseLong(worldMarker.group(1));
                    world = Long.parseLong(worldMarker.group(2));
                }
                var jeiMarker = JEI.matcher(line);
                if (jei < 0 && jeiMarker.find()) jei = Long.parseLong(jeiMarker.group(1));
            }
        }
        if (menu < 0) menu = fallbackMenu;
        if (menu < 0) throw new IllegalArgumentException("No main menu milestone in " + log.getFileName());
        return new Run(menu, world, jei >= 0 && worldReady >= 0 ? Math.max(0, jei - worldReady) : -1);
    }

    private static void compare(String[] args) throws Exception {
        List<Run> baseline = new ArrayList<>();
        List<Run> candidate = new ArrayList<>();
        var uniqueLogs = new java.util.HashSet<Path>();
        for (int i = 1; i < args.length; i += 2) {
            Path first = Path.of(args[i]).toRealPath();
            Path second = Path.of(args[i + 1]).toRealPath();
            if (!uniqueLogs.add(first) || !uniqueLogs.add(second)) {
                throw new IllegalArgumentException("Each benchmark run must have a separate log");
            }
            baseline.add(readRun(first));
            candidate.add(readRun(second));
        }
        print("Main menu", baseline.stream().map(Run::menu).toList(), candidate.stream().map(Run::menu).toList());
        print("Select save to player input", baseline.stream().map(Run::world).toList(), candidate.stream().map(Run::world).toList());
        print("Player input to JEI", baseline.stream().map(Run::jeiAfterWorld).toList(), candidate.stream().map(Run::jeiAfterWorld).toList());
    }

    private static void print(String name, List<Long> baseline, List<Long> candidate) {
        var deltas = new ArrayList<Long>();
        for (int i = 0; i < baseline.size(); i++) {
            if (baseline.get(i) >= 0 && candidate.get(i) >= 0) {
                deltas.add(candidate.get(i) - baseline.get(i));
            }
        }
        System.out.println(name);
        System.out.println("  Baseline   " + describe(baseline));
        System.out.println("  Candidate  " + describe(candidate));
        if (!deltas.isEmpty()) {
            deltas.sort(null);
            System.out.printf(Locale.ROOT, "  Paired     %+.2f s median change (%d/%d pairs)%n",
                median(deltas) / 1000, deltas.size(), baseline.size());
        }
    }

    private static String describe(List<Long> results) {
        var times = results.stream().filter(v -> v >= 0).sorted().toList();
        if (times.isEmpty()) return "no recorded runs";
        return String.format(Locale.ROOT, "%.2f s median (%.2f to %.2f s, %d/%d recorded)",
            median(times) / 1000, times.getFirst() / 1000.0, times.getLast() / 1000.0, times.size(), results.size());
    }

    private static double median(List<Long> sorted) {
        return (sorted.get((sorted.size() - 1) / 2) + (double) sorted.get(sorted.size() / 2)) / 2;
    }
}
