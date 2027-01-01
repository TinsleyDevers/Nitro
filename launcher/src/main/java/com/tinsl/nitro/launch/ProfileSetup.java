package com.tinsl.nitro.launch;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Runs once in the extracted helper. No game classes or launcher database access. */
public final class ProfileSetup {
    private ProfileSetup() {}

    private static final Pattern ARG = Pattern.compile(
        "\"javaArgsOverride\"\\s*:\\s*(null|\"(?:[^\"\\\\]++|\\\\.)*+\")(?=\\s*[,}])");
    private static final Set<String> KEYS = Set.of("JavaPath", "AutomaticJava", "OverrideJavaLocation",
        "IgnoreJavaCompatibility", "OverrideJavaArgs", "JvmArgs");

    static boolean running(boolean curse) {
        try (var processes = ProcessHandle.allProcesses()) {
            return processes.flatMap(p -> p.info().command().stream())
                .map(c -> Path.of(c).getFileName().toString().toLowerCase(Locale.ROOT))
                .anyMatch(n -> curse ? n.contains("curseforge")
                    : n.contains("prismlauncher") || n.equals("portal") || n.equals("portal.exe") || n.startsWith("portallauncher") || n.startsWith("portalperf") || n.startsWith("multimc"));
        }
    }

    public static void main(String[] args) throws Exception {
        Path game = Path.of(args[0]).toAbsolutePath().normalize();
        Path state = game.resolve(".nitro/optimizer.status");
        try {
            boolean curse = args[1].equals("curse");
            // Players click Optimize on the title screen and then play for hours, so no time limit here.
            ProcessHandle.of(Long.parseLong(args[4])).ifPresent(p -> p.onExit().join());
            // The launcher has to be closed too, or it writes its own copy of the profile back on exit.
            long limit = System.nanoTime() + TimeUnit.HOURS.toNanos(6);
            while (running(curse)) {
                if (System.nanoTime() > limit) throw new IOException("Launcher still open. Quit it fully and retry.");
                Thread.sleep(2000);
            }
            apply(game, curse, args[2], args[3], true);
            Files.writeString(state, args[2].equals("restore") ? "Restored" : "Applied " + args[2]);
        } catch (Exception failure) {
            Files.writeString(state, "Failed");
            throw failure;
        }
    }

    static void apply(Path game, boolean curse, String mode, String javaPath, boolean checkRunning) throws IOException {
        Path instance = game.getParent();
        Path dir = game.resolve(".nitro");
        Path target = curse ? game.resolve("minecraftinstance.json") : instance.resolve("instance.cfg");
        if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(dir)
                || Files.isSymbolicLink(game) || (curse ? !instance.getFileName().toString().equalsIgnoreCase("Instances")
                : !Files.isRegularFile(instance.resolve("mmc-pack.json"))
                    || !Set.of("minecraft", ".minecraft").contains(game.getFileName().toString()))) {
            throw new IOException("Unrecognized instance layout");
        }
        Path before = dir.resolve(target.getFileName() + ".before");
        Path after = dir.resolve(target.getFileName() + ".after");
        String original = Files.readString(target);
        boolean undo = mode.equals("restore");
        String earlier = !undo && Files.exists(after) ? Files.readString(after) : null;
        String updated;
        if (undo) {
            updated = restore(original, Files.readString(before), Files.readString(after), curse);
        } else {
            if (earlier != null && !sameSettings(original, earlier, curse)) throw new IOException("Restore the previous launcher change first.");
            updated = original;
            if (mode.contains("java")) {
                general(original);
                if (curse) throw new IOException("No per-profile runtime override");
                var chosen = JavaFinder.find(game).stream().filter(j -> j.executable().toString().equals(javaPath)
                    && !j.home().startsWith(instance)).findFirst().orElseThrow(() -> new IOException("Java 25 missing"));
                updated = JavaSetup.withJava(updated, chosen.executable().toString().replace('\\', '/'));
            }
            if (mode.contains("java") || mode.contains("args")) {
                updated = withFasterStart(updated, inheritedArguments(instance), mode.contains("java") ? 25 : Runtime.version().feature(), curse);
            }
            if (mode.contains("agent")) {
                Path stub = dir.resolve("nitro-agent.jar");
                if (!Files.isRegularFile(stub, LinkOption.NOFOLLOW_LINKS) || !Files.isReadable(stub)
                        || Files.size(stub) == 0) throw new IOException("Missing agent file");
                String path = stub.toString().replace('\\', '/');
                if (path.contains("\"") || path.chars().anyMatch(Character::isISOControl))
                    throw new IOException("Unsupported path");
                String arg = "-javaagent:" + (path.contains(" ") ? "\"" + path + "\"" : path);
                updated = append(updated, arg, curse);
            }
        }
        if (updated.equals(original)) throw new IOException("No launcher changes needed");
        Path tmp = Files.createTempFile(target.getParent(), "nitro-", ".tmp");
        try {
            Files.writeString(tmp, updated);
            if ((checkRunning && running(curse)) || !Files.readString(target).equals(original))
                throw new IOException("Launcher reopened or profile changed");
            if (!undo) {
                if (earlier == null) {
                    Files.deleteIfExists(before);
                    Files.writeString(before, original, StandardOpenOption.CREATE_NEW);
                }
                Files.writeString(after, updated);
            }
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException failure) {
                if (earlier != null) Files.writeString(after, earlier);
                else if (!undo) Files.deleteIfExists(after);
                throw failure;
            }
            if (undo) Files.delete(after);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** Adds {@link JavaArguments} to the profile's own. One that uses the launcher's gets a copy of those to add them to. */
    static String withFasterStart(String config, String inherited, int java, boolean curse) throws IOException {
        if (curse) {
            String token = token(config);
            String own = token.equals("null") ? "" : token.substring(1, token.length() - 1);
            // Arguments of its own would replace the app's, and those can't be read here.
            String missing = own.isBlank() ? "" : JavaArguments.missing(own, java);
            return missing.isEmpty() ? config : replaceToken(config, '"' + own + ' ' + missing + '"');
        }
        var values = general(config);
        String previous = "true".equalsIgnoreCase(values.get("OverrideJavaArgs")) ? values.getOrDefault("JvmArgs", "") : inherited;
        String missing = previous == null ? "" : JavaArguments.missing(previous, java);
        return missing.isEmpty() ? config : JavaSetup.withSettings(config, Map.of("OverrideJavaArgs", "true",
            "JvmArgs", JavaArguments.append(previous, missing)));
    }

    /** What a Prism or Portal profile without Java arguments of its own is started with, or null if that can't be found. */
    static String inheritedArguments(Path instance) throws IOException {
        Path launcher = instance.getParent() == null ? null : instance.getParent().getParent();
        if (launcher == null) return null;
        for (String name : List.of("portallauncher.cfg", "prismlauncher.cfg")) {
            Path config = launcher.resolve(name);
            if (Files.isRegularFile(config)) return general(Files.readString(config)).getOrDefault("JvmArgs", "");
        }
        return null;
    }

    private static boolean sameSettings(String current, String applied, boolean curse) throws IOException {
        return curse ? token(current).equals(token(applied)) : general(current).equals(general(applied));
    }

    static String append(String original, String arg, boolean curse) throws IOException {
        if (curse) {
            String token = token(original);
            String previous = token.equals("null") ? "" : token.substring(1, token.length() - 1);
            checkDuplicate(previous);
            return replaceToken(original, "\"" + previous + (previous.isBlank() ? "" : " ")
                + arg.replace("\"", "\\\"") + "\"");
        }
        var values = general(original);
        String previous = values.getOrDefault("JvmArgs", "");
        checkDuplicate(previous);
        if (!"true".equalsIgnoreCase(values.get("OverrideJavaArgs")))
            throw new IOException("Inherited JVM arguments. Use Copy JVM argument to preserve launcher defaults.");
        return JavaSetup.withSettings(original, Map.of("JvmArgs", JavaArguments.append(previous, arg)));
    }

    private static void checkDuplicate(String previous) throws IOException {
        if (previous.toLowerCase(Locale.ROOT).contains("nitro-agent.jar"))
            throw new IOException("An agent argument already exists");
    }

    private static String token(String json) throws IOException {
        var matcher = ARG.matcher(json);
        if (!matcher.find()) throw new IOException("Unknown CurseForge profile format");
        String value = matcher.group(1);
        if (matcher.find()) throw new IOException("Ambiguous argument field");
        return value;
    }

    private static String replaceToken(String json, String value) throws IOException {
        token(json);
        var matcher = ARG.matcher(json);
        matcher.find();
        return json.substring(0, matcher.start(1)) + value + json.substring(matcher.end(1));
    }

    private static Map<String,String> general(String config) throws IOException {
        Map<String,String> map = new HashMap<>();
        boolean active = false;
        for (String line : config.split("\\r?\\n")) {
            if (line.startsWith("[")) active = line.equals("[General]");
            int i = line.indexOf('=');
            if (active && i > 0 && KEYS.contains(line.substring(0,i))
                    && map.put(line.substring(0,i), line.substring(i+1)) != null)
                throw new IOException("Duplicate launcher key");
        }
        return map;
    }

    static String restore(String current, String original, String applied, boolean curse) throws IOException {
        if (curse) {
            if (!token(current).equals(token(applied))) throw new IOException("Arguments changed since setup");
            return replaceToken(current, token(original));
        }
        var old = general(original);
        var set = general(applied);
        var now = general(current);
        var changes = new HashMap<String,String>();
        for (var key : KEYS) {
            if (Objects.equals(old.get(key), set.get(key))) continue;
            if (!Objects.equals(now.get(key), set.get(key))) throw new IOException("Changed since setup: " + key);
            changes.put(key, old.get(key));
        }
        return JavaSetup.withSettings(current, changes);
    }
}
