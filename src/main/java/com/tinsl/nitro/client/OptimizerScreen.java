package com.tinsl.nitro.client;

import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.common.NitroSettings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Previews what Nitro can change for this instance and applies the parts the player leaves on. */
final class OptimizerScreen extends Screen {
    // Laid out like Nitro Settings: a 320 wide column centred on the screen with the title on top.
    private static final int WIDTH = 320;
    private static final int HEIGHT = 168;
    private static final int GRAY = 0xa0a0a0;

    private final Screen parent;
    private final NitroSettings settings;
    private Optimization plan;
    private boolean java, agent, arguments, tune, custom, done, started;
    private Component message = Component.translatable("screen.nitro.optimize.checking");
    private int top, left, panel;

    OptimizerScreen(Screen parent, NitroSettings settings) {
        super(Component.translatable("screen.nitro.optimize.title"));
        this.parent = parent;
        this.settings = settings;
    }

    @Override
    protected void init() {
        panel = Math.min(WIDTH, this.width - 16);
        left = (this.width - panel) / 2;
        top = Math.max(4, (height - HEIGHT) / 2);
        if (!started) {
            started = true;
            load();
        }
        int half = (panel - 4) / 2;
        if (plan == null || done) {
            button(Component.translatable("gui.done"), 0, 124, panel, this::onClose);
            return;
        }

        if (custom) {
            int third = (panel - 8) / 3;
            toggle("java", java, javaAvailable(), 0, third, javaValue(), javaTip());
            if (plan.agentWorthwhile) {
                toggle("agent", agent, agentAvailable(), third + 4, third, agentValue(), agentTip());
            } else {
                toggle("arguments", arguments, plan.canSpeedUp, third + 4, third, argumentsValue(), argumentsTip());
            }
            toggle("fixes", tune, !plan.fixes.isEmpty(), 2 * third + 8, panel - 2 * third - 8,
                plan.fixes.isEmpty() ? Component.translatable("screen.nitro.optimize.value.all_on") : null,
                plan.fixes.isEmpty() ? Component.translatable("screen.nitro.optimize.fixes.none")
                    : Component.translatable("screen.nitro.optimize.fixes.tip", String.join(", ", plan.fixes.keySet())));
        } else {
            Button copyArgument = button(Component.translatable("screen.nitro.copy_argument"), 0, 100, half, () -> {
                minecraft.keyboardHandler.setClipboard(copyArguments() ? plan.arguments : plan.hint.argument(plan.game));
                message = Component.translatable("screen.nitro.argument_copied");
            });
            copyArgument.active = plan.manual || copyArguments();
            copyArgument.setTooltip(Tooltip.create(Component.literal(plan.hint.steps())));
            Button copyJava = button(Component.translatable("screen.nitro.optimize.copy_java"), half + 4, 100, panel - half - 4, () -> {
                minecraft.keyboardHandler.setClipboard(plan.java25);
                message = Component.translatable("screen.nitro.optimize.java_copied");
            });
            copyJava.active = !plan.java25.isEmpty();
            copyJava.setTooltip(Tooltip.create(plan.java25.isEmpty()
                ? Component.translatable("screen.nitro.optimize.java.none")
                : Component.literal(plan.java25 + "\n\n" + plan.hint.javaSteps())));
        }

        // One click for most players; Customize swaps the copy buttons for the three toggles.
        int small = 76;
        button(Component.translatable(custom ? "screen.nitro.optimize.apply" : "screen.nitro.optimize.automatic"),
            0, 124, panel - 2 * small - 8, this::apply).active = java || agent || arguments || tune;
        button(Component.translatable(custom ? "screen.nitro.optimize.reset" : "screen.nitro.optimize.customize"),
            panel - 2 * small - 4, 124, small, () -> {
                custom = !custom;
                if (!custom) defaults();
                message = summary();
                rebuildWidgets();
            });
        button(Component.translatable("gui.cancel"), panel - small, 124, small, this::onClose);

        boolean canRestore = plan.backup || plan.profileBackup;
        boolean atStartup = parent instanceof TitleScreen;
        if (canRestore && atStartup) {
            button(Component.translatable("screen.nitro.optimize.restore"), 0, 148, half, this::restore);
            button(Component.translatable("screen.nitro.optimize.hide"), half + 4, 148, panel - half - 4, this::hide);
        } else if (canRestore) {
            button(Component.translatable("screen.nitro.optimize.restore"), 0, 148, panel, this::restore);
        } else if (atStartup) {
            button(Component.translatable("screen.nitro.optimize.hide"), 0, 148, panel, this::hide);
        }
    }

    /** What the Java button shows when it cannot be switched here, or null for plain ON and OFF. */
    private Component javaValue() {
        if (javaAvailable()) return null;
        if (Runtime.version().feature() >= 24) return Component.translatable("screen.nitro.optimize.value.in_use");
        if (plan.java25.isEmpty()) return Component.translatable("screen.nitro.optimize.value.not_found");
        return Component.translatable("screen.nitro.optimize.value.in_launcher");
    }

    private Component javaTip() {
        if (Runtime.version().feature() >= 24) return Component.translatable("screen.nitro.optimize.java.in_use_tip");
        if (plan.java25.isEmpty()) return Component.translatable("screen.nitro.optimize.java.none");
        if (!javaAvailable()) return Component.translatable("screen.nitro.optimize.java.launcher_tip");
        return Component.translatable("screen.nitro.optimize.java.tip", plan.java25);
    }

    private Component agentValue() {
        if (plan.active) return Component.translatable("screen.nitro.optimize.value.in_use");
        if (agentAvailable()) return null;
        return Component.translatable("screen.nitro.optimize.value.manual");
    }

    private Component agentTip() {
        if (plan.active) return Component.translatable("screen.nitro.optimize.agent.active_tip");
        if (plan.canWriteArg) return Component.translatable("screen.nitro.optimize.agent.argument_tip");
        if (plan.canAttach) return Component.translatable("screen.nitro.optimize.agent.attach_tip");
        return Component.translatable("screen.nitro.optimize.agent.manual_tip");
    }

    private Component argumentsValue() {
        if (plan.canSpeedUp) return null;
        return Component.translatable("screen.nitro.optimize.value." + (plan.arguments.isEmpty() ? "in_use" : "manual"));
    }

    private Component argumentsTip() {
        if (plan.arguments.isEmpty()) return Component.translatable("screen.nitro.optimize.arguments.in_use_tip");
        return Component.translatable("screen.nitro.optimize.arguments." + (plan.canSpeedUp ? "tip" : "manual_tip"), plan.arguments);
    }

    /** Java 24 and later need no agent, so what is left to copy there are the arguments for a faster start. */
    private boolean copyArguments() {
        return !plan.agentWorthwhile && !plan.arguments.isEmpty();
    }

    /** Reading the instance looks for Java installs on disk, so it runs off the render thread. */
    private void load() {
        var client = minecraft;
        CompletableFuture.supplyAsync(() -> {
            try {
                return new Optimization(FMLPaths.GAMEDIR.get(), settings);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }).whenCompleteAsync((loaded, error) -> {
            if (client.screen != this) {
                started = false;
                return;
            }
            if (error != null) {
                Nitro.LOGGER.warn("Nitro: the optimizer could not read this instance", error);
                message = Component.translatable("screen.nitro.optimize.read_error");
            } else {
                plan = loaded;
                defaults();
                if (plan.state.equals("Queued")) {
                    done = true;
                    message = Component.translatable("screen.nitro.optimize.queued");
                }
            }
            rebuildWidgets();
        }, client);
    }

    private boolean javaAvailable() {
        return plan.prism && !plan.java25.isEmpty() && !plan.profileBackup;
    }

    private boolean agentAvailable() {
        return plan.canAttach || plan.canWriteArg;
    }

    /**
     * Java 25 when the launcher can be switched, otherwise the agent. Fixes the player turned off stay
     * off unless they ask, since turning one off is usually a crash workaround.
     */
    private void defaults() {
        java = javaAvailable();
        agent = agentAvailable() && plan.agentWorthwhile && !java;
        arguments = plan.canSpeedUp;
        tune = false;
        message = summary();
    }

    private Component summary() {
        String key;
        if (plan.state.equals("Failed")) {
            key = "failed";
        } else if (plan.state.startsWith("Applied") && ((plan.state.contains("java") && Runtime.version().feature() < 24)
                || (plan.state.contains("agent") && !plan.active) || (plan.state.contains("args") && !plan.arguments.isEmpty()))) {
            key = "not_active";
        } else if (java) {
            key = "java_warning";
        } else if (plan.curse && agent && plan.canWriteArg) {
            key = "curse_warning";
        } else if (plan.manual && !agent) {
            key = "manual";
        } else if (agent || arguments || tune) {
            key = "restart";
        } else if (!plan.java25.isEmpty()) {
            key = "java_optional";
        } else if (copyArguments()) {
            key = "arguments_manual";
        } else if (plan.active) {
            key = "nothing";
        } else if (!plan.agentWorthwhile) {
            key = "java_has_fix";
        } else {
            key = "unavailable";
        }
        return Component.translatable("screen.nitro.optimize.summary." + key);
    }

    private Button button(Component label, int x, int y, int size, Runnable action) {
        return addRenderableWidget(Button.builder(label, b -> action.run()).bounds(left + x, top + y, size, 20).build());
    }

    /** A vanilla style "Name: ON" button; fixed is shown instead of ON or OFF when the choice is not open. */
    private void toggle(String name, boolean on, boolean enabled, int x, int size, Component fixed, Component tip) {
        Component value = fixed != null ? fixed : Component.translatable(on ? "options.on" : "options.off");
        Button b = button(Component.translatable("screen.nitro.optimize." + name, value), x, 100, size, () -> {
            if (name.equals("java")) java = !java;
            else if (name.equals("agent")) agent = !agent;
            else if (name.equals("arguments")) arguments = !arguments;
            else tune = !tune;
            message = summary();
            rebuildWidgets();
        });
        b.active = enabled;
        b.setTooltip(Tooltip.create(tip));
    }

    private void apply() {
        String mode = (java ? "java" : "") + (agent && plan.canWriteArg ? "agent" : "") + (arguments ? "args" : "");
        try {
            plan.save(agent, tune);
            plan.queue(mode);
            finish(mode.isEmpty() ? "saved" : "queued");
        } catch (Exception e) {
            failed(e);
        }
    }

    private void restore() {
        try {
            plan.restore();
            if (plan.profileBackup) {
                plan.queue("restore");
            }
            finish(plan.profileBackup ? "restore_queued" : "restored");
        } catch (Exception e) {
            failed(e);
        }
    }

    private void hide() {
        try {
            NitroSettings.save(FMLPaths.GAMEDIR.get(), "agentNotice", "false");
            onClose();
        } catch (Exception e) {
            failed(e);
        }
    }

    private void failed(Exception e) {
        Nitro.LOGGER.warn("Nitro: the optimizer could not finish", e);
        finish("incomplete");
    }

    private void finish(String key) {
        message = Component.translatable("screen.nitro.optimize." + key);
        done = true;
        rebuildWidgets();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int center = width / 2;
        g.drawCenteredString(font, title, center, top, 0xffffff);
        Component subtitle = plan == null ? Component.translatable("screen.nitro.optimize.subtitle_loading")
            : Component.translatable("screen.nitro.optimize.launcher", plan.hint.launcher());
        g.drawCenteredString(font, subtitle, center, top + 13, 0xd2d2d2);
        if (plan != null) {
            // A plain text table, like the Statistics screen: gray headings, white where something changes.
            int now = left + panel * 9 / 20;
            int next = left + panel * 18 / 25;
            g.drawString(font, Component.translatable("screen.nitro.optimize.now"), now, top + 30, GRAY);
            g.drawString(font, Component.translatable("screen.nitro.optimize.after"), next, top + 30, GRAY);
            int runtime = Runtime.version().feature();
            row(g, 0, "java", Component.translatable("screen.nitro.optimize.value.java", runtime),
                Component.translatable("screen.nitro.optimize.value.java", java ? 25 : runtime), now, next);
            if (plan.agentWorthwhile) {
                row(g, 1, "agent", onOff(plan.active), onOff(agent || plan.active), now, next);
            } else {
                row(g, 1, "arguments", speed(plan.arguments.isEmpty()), speed(arguments || plan.arguments.isEmpty()), now, next);
            }
            Component fixesNow = plan.fixes.isEmpty() ? Component.translatable("screen.nitro.optimize.value.all_on")
                : Component.translatable("screen.nitro.optimize.value.some_off", plan.fixes.size());
            row(g, 2, "fixes", fixesNow, tune ? Component.translatable("screen.nitro.optimize.value.all_on") : fixesNow, now, next);
        }
        g.drawCenteredString(font, message, center, top + 86, 0xb8b8b8);
    }

    private static Component speed(boolean faster) {
        return Component.translatable("screen.nitro.optimize.value." + (faster ? "faster" : "standard"));
    }

    private static Component onOff(boolean on) {
        return Component.translatable(on ? "screen.nitro.optimize.value.on" : "screen.nitro.optimize.value.off");
    }

    private void row(GuiGraphics g, int index, String name, Component now, Component next, int nowX, int nextX) {
        int y = top + 44 + index * 12;
        boolean changes = !now.getString().equals(next.getString());
        g.drawString(font, Component.translatable("screen.nitro.optimize.row." + name), left, y, 0xffffff);
        g.drawString(font, now, nowX, y, GRAY);
        g.drawString(font, next, nextX, y, changes ? 0xffffff : GRAY);
    }
}
