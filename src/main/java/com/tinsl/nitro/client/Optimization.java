package com.tinsl.nitro.client;

import com.tinsl.nitro.common.JavaArguments;
import com.tinsl.nitro.common.JavaFinder;
import com.tinsl.nitro.common.LauncherHint;
import com.tinsl.nitro.common.NitroSettings;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/** A preview is read-only. Only the Apply and Restore actions write anything. */
final class Optimization {
    final Path game, dir;
    final LauncherHint hint;
    final boolean active, prism, curse, manual, canAttach, canWriteArg, canSpeedUp, backup, profileBackup;
    /** Java 24 and later ship the resolver fix, which is most of what the agent buys, so it is only offered below that. */
    final boolean agentWorthwhile = Runtime.version().feature() < 24;
    /** The {@link JavaArguments} this launch does without. */
    final String arguments;
    final String java25, state;
    final Map<String,String> fixes = new LinkedHashMap<>();
    private static final String BACKUP = "optimizer.properties.bak";
    private static final Pattern OWN_ARGUMENTS = Pattern.compile("(?im)^OverrideJavaArgs=true\\s*$");
    private static final Pattern OWN_CURSE_ARGUMENTS = Pattern.compile("\"javaArgsOverride\"\\s*:\\s*\"\\s*[^\"\\s]");

    Optimization(Path game, NitroSettings settings) throws IOException {
        this.game = game.toAbsolutePath().normalize();
        dir = this.game.resolve(".nitro");
        hint = LauncherHint.detect(this.game, System.getProperty("sun.java.command"), System.getProperty("minecraft.launcher.brand"));
        active = Boolean.getBoolean("nitro.agentLoaded");
        Path parent = this.game.getParent();
        Path cfg = parent.resolve("instance.cfg");
        prism = Set.of("Prism Launcher", "Portal Launcher").contains(hint.launcher())
            && Files.isRegularFile(cfg) && Files.isRegularFile(parent.resolve("mmc-pack.json"))
            && Set.of("minecraft", ".minecraft").contains(this.game.getFileName().toString());
        Path cf = this.game.resolve("minecraftinstance.json");
        curse = hint.launcher().equals("the CurseForge app") && Files.isRegularFile(cf);
        backup = Files.isRegularFile(dir.resolve(BACKUP));
        profileBackup = Files.isRegularFile(dir.resolve(curse ? "minecraftinstance.json.after" : "instance.cfg.after"));
        Path status = dir.resolve("optimizer.status");
        String last = Files.isRegularFile(status) ? Files.readString(status).trim() : "";
        // "Queued <pid>": still queued while that helper runs, failed if it died without reporting.
        state = last.startsWith("Queued") ? (helperAlive(last) ? "Queued" : "Failed") : last;
        var saved = NitroSettings.readSaved(this.game);
        canAttach = !active && !locked(settings, "autoAttachAgent")
            && !Boolean.parseBoolean(saved.getProperty("autoAttachAgent", Boolean.toString(settings.autoAttachAgent)));
        manual = !active && !canAttach && settings.autoAttachAgent && hint.argument(this.game).equals(System.getProperty("nitro.agentArgument"))
            && Files.isRegularFile(hint.agentFile()) && Files.isReadable(hint.agentFile());
        canWriteArg = manual && !profileBackup && ((curse && Files.readString(cf).contains("\"javaArgsOverride\""))
            || (prism && OWN_ARGUMENTS.matcher(Files.readString(cfg)).find()));
        int version = Runtime.version().feature();
        arguments = JavaArguments.missing(String.join(" ", ManagementFactory.getRuntimeMXBean().getInputArguments()), version);
        canSpeedUp = !agentWorthwhile && !arguments.isEmpty() && takesArguments(parent, prism ? cfg : curse ? cf : null, version);
        java25 = Runtime.version().feature() < 24 ? JavaFinder.find(this.game).stream()
            .filter(j -> !j.home().startsWith(parent) && Files.isExecutable(j.executable())
                && !j.executable().toString().contains("\n") && !j.executable().toString().contains("\r"))
            .map(j -> j.executable().toString()).findFirst().orElse("") : "";
        for (String key : List.of("loaderPatches", "resolverPatch", "resourceIndex", "modelLocationCache",
                "directoryPackCache", "asyncJei", "fastModels", "fastShapes")) {
            if (!locked(settings, key) && "false".equalsIgnoreCase(saved.getProperty(key))) fixes.put(key, "true");
        }
    }

    /** A profile has to have Java arguments of its own, or the launcher's have to be known to copy them into it. */
    private static boolean takesArguments(Path instance, Path profile, int version) throws IOException {
        if (profile == null) return false;
        String text = Files.readString(profile);
        if (JavaArguments.missing(text, version).isEmpty()) return false;
        if (profile.endsWith("minecraftinstance.json")) return OWN_CURSE_ARGUMENTS.matcher(text).find();
        Path launcher = instance.getParent() == null ? null : instance.getParent().getParent();
        return OWN_ARGUMENTS.matcher(text).find() || launcher != null
            && (Files.isRegularFile(launcher.resolve("portallauncher.cfg")) || Files.isRegularFile(launcher.resolve("prismlauncher.cfg")));
    }

    private static boolean helperAlive(String status) {
        try {
            return ProcessHandle.of(Long.parseLong(status.substring("Queued".length()).trim()))
                .map(ProcessHandle::isAlive).orElse(false);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    static boolean locked(NitroSettings settings, String key) {
        return settings.overriddenKeys.stream().anyMatch(k -> k.startsWith(key + "="));
    }

    void save(boolean agent, boolean tune) throws IOException {
        Map<String,String> changes = new LinkedHashMap<>();
        if (agent && canAttach) changes.put("autoAttachAgent", "true");
        if (tune) changes.putAll(fixes);
        if (changes.isEmpty()) return;
        Files.createDirectories(dir);
        var old = NitroSettings.readSaved(game);
        var undo = new Properties();
        Path target = dir.resolve(BACKUP);
        if (Files.exists(target)) try (var in = Files.newInputStream(target)) { undo.load(in); }
        changes.forEach((key,value) -> undo.putIfAbsent(key, old.getProperty(key, "false")));
        Path tmp = Files.createTempFile(dir, "nitro-", ".bak");
        try {
            try (var out = Files.newOutputStream(tmp)) { undo.store(out, "Previous Nitro settings"); }
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
        NitroSettings.save(game, changes);
    }

    void restore() throws IOException {
        if (!backup) return;
        Properties undo = new Properties();
        try (var in = Files.newInputStream(dir.resolve(BACKUP))) { undo.load(in); }
        var changes = new LinkedHashMap<String,String>();
        for (String key : List.of("autoAttachAgent", "loaderPatches", "resolverPatch", "resourceIndex",
                "modelLocationCache", "directoryPackCache", "asyncJei", "fastModels", "fastShapes")) {
            if ("false".equalsIgnoreCase(undo.getProperty(key))) changes.put(key, "false");
        }
        NitroSettings.save(game, changes);
        Files.delete(dir.resolve(BACKUP));
    }

    void queue(String mode) throws IOException {
        if (mode.isEmpty()) return;
        if ((!prism && !curse) || (mode.contains("java") && (!prism || java25.isEmpty()))
                || (mode.contains("agent") && !canWriteArg) || (mode.contains("args") && !canSpeedUp)) throw new IOException("Unsupported profile change");
        Files.createDirectories(dir);
        if (Files.isSymbolicLink(dir)) throw new IOException("Unexpected linked optimizer directory");
        // Helpers from earlier runs have exited by now; a running one keeps its jar locked and stays.
        try (var old = Files.newDirectoryStream(dir, "nitro-profile-*.jar")) {
            for (Path jar : old) {
                try { Files.deleteIfExists(jar); } catch (IOException inUse) { }
            }
        }
        Path helper = Files.createTempFile(dir, "nitro-profile-", ".jar");
        try (var input = Optimization.class.getResourceAsStream("/META-INF/nitro/optimizer/nitro-java-setup.jar")) {
            if (input == null) throw new IOException("Setup helper missing");
            Files.copy(input, helper, StandardCopyOption.REPLACE_EXISTING);
        }
        boolean win = System.getProperty("os.name").startsWith("Windows");
        Path exe = Path.of(System.getProperty("java.home"), "bin", win ? "javaw.exe" : "java");
        Path status = dir.resolve("optimizer.status");
        try {
            Process process = new ProcessBuilder(exe.toString(), "-cp", helper.toString(), "com.tinsl.nitro.launch.ProfileSetup",
                game.toString(), curse ? "curse" : "prism", mode, java25.isEmpty() ? "-" : java25,
                Long.toString(ProcessHandle.current().pid())).redirectErrorStream(true)
                .redirectOutput(dir.resolve("optimizer.log").toFile()).start();
            Files.writeString(status, "Queued " + process.pid());
        } catch (IOException e) {
            Files.writeString(status, "Failed");
            throw e;
        }
    }
}
