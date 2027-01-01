package com.tinsl.nitro.frame;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

import java.util.Locale;

/**
 * {@code /nitro benchmark}: turns the camera around once and reports what the frames cost, and
 * {@code /nitro benchmark compare}: does so with Nitro's switchable features on and off in turns.
 */
final class Benchmark {
    private static final long SETTLE = 2_000_000_000L;
    private static final long LENGTH = 20_000_000_000L;
    private static final long TURN = 1_000_000_000L;

    private static final class Side {
        final FrameTimes frames = new FrameTimes();
        final FrameTimes cpu = new FrameTimes();
        final FrameTimes gpu = new FrameTimes();
    }

    private static boolean running;
    private static boolean compare;
    private static long start;
    private static long previous;
    private static float yaw;
    private static Side with;
    private static Side without;

    private Benchmark() {}

    static void registerCommand(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("nitro").then(Commands.literal("benchmark")
            .executes(context -> begin(false))
            .then(Commands.literal("compare").executes(context -> begin(true)))));
    }

    static boolean running() {
        return running;
    }

    private static int begin(boolean comparing) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (running || player == null) {
            return 0;
        }
        running = true;
        compare = comparing;
        start = System.nanoTime();
        previous = 0;
        yaw = player.getYRot();
        with = new Side();
        without = new Side();
        say(Component.translatable("nitro.benchmark.start", (SETTLE + LENGTH) / TURN));
        return 1;
    }

    static void frame(long began, long cpu, double gpuMillis) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            stop();
            return;
        }
        long time = began - start - SETTLE;
        boolean on = !compare || time < 0 || turnIsOn(time);
        if (time >= 0 && previous != 0) {
            Side side = on ? with : without;
            side.frames.add(began - previous);
            side.cpu.add(cpu);
            side.gpu.add((long) (gpuMillis * 1e6));
        }
        previous = began;
        if (time >= LENGTH) {
            stop();
            report();
            return;
        }
        for (Feature feature : Feature.values()) {
            feature.enable(on);
        }
        float angle = yaw + (time < 0 ? 0 : 360F * time / LENGTH);
        player.setYRot(angle);
        player.yRotO = angle;
    }

    /** On, off, off, on: neither side gets the better half of the view. */
    private static boolean turnIsOn(long time) {
        long turn = time / TURN % 4;
        return turn == 0 || turn == 3;
    }

    private static void stop() {
        running = false;
        for (Feature feature : Feature.values()) {
            feature.enable(true);
        }
    }

    private static void report() {
        say(line(compare ? "nitro.benchmark.on" : "nitro.benchmark.result", with));
        if (compare) {
            say(line("nitro.benchmark.off", without));
        }
        double frame = with.frames.averageMillis();
        String limit = with.gpu.averageMillis() > frame * 0.85 ? "gpu" : with.cpu.averageMillis() > frame * 0.6 ? "cpu" : "other";
        say(Component.translatable("nitro.benchmark.limit." + limit));
    }

    private static Component line(String key, Side side) {
        return Component.translatable(key, number(1000 / side.frames.averageMillis()), number(1000 / side.frames.millis(0.99)),
            number(side.cpu.averageMillis()), number(side.gpu.averageMillis()));
    }

    private static String number(double value) {
        return Double.isFinite(value) ? String.format(Locale.ROOT, "%.1f", value) : "?";
    }

    private static void say(Component text) {
        Minecraft.getInstance().gui.getChat().addMessage(text);
    }
}
