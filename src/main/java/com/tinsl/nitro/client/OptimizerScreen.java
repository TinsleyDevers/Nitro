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
    // Same block as Nitro Settings: a 320 wide column centred on the screen, title and two lines of text on top.
    private static final int WIDTH = 320;
    private static final int HEIGHT = 196;

    private final Screen parent;
    private final NitroSettings settings;
    private Optimization plan;
    private boolean java, agent, tune, done, started;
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
            button(Component.translatable("gui.done"), 0, 40, panel, this::onClose);
            return;
        }

        toggle("java", java, javaAvailable(), 40, javaValue(), javaTip());
        toggle("agent", agent, agentAvailable(), 62, agentValue(), agentTip());
        toggle(plan.fixes.isEmpty() ? "fixes" : "fixes_off", tune, !plan.fixes.isEmpty(), 84, plan.fixes.isEmpty()
                ? Component.translatable("screen.nitro.optimize.value.all_on") : null,
            plan.fixes.isEmpty() ? Component.translatable("screen.nitro.optimize.fixes.none")
                : Component.translatable("screen.nitro.optimize.fixes.tip", String.join(", ", plan.fixes.keySet())));

        Button copyArgument = button(Component.translatable("screen.nitro.copy_argument"), 0, 110, half, () -> {
            minecraft.keyboardHandler.setClipboard(plan.hint.argument(plan.game));
            message = Component.translatable("screen.nitro.argument_copied");
        });
        copyArgument.active = plan.manual;
        copyArgument.setTooltip(Tooltip.create(Component.literal(plan.hint.steps())));
        Button copyJava = button(Component.translatable("screen.nitro.optimize.copy_java"), half + 4, 110, panel - half - 4, () -> {
            minecraft.keyboardHandler.setClipboard(plan.java25);
            message = Component.translatable("screen.nitro.optimize.java_copied");
        });
        copyJava.active = !plan.java25.isEmpty();
        copyJava.setTooltip(Tooltip.create(plan.java25.isEmpty()
            ? Component.translatable("screen.nitro.optimize.java.none")
            : Component.literal(plan.java25 + "\n\n" + plan.hint.javaSteps())));

        button(Component.translatable("screen.nitro.optimize.apply"), 0, 134, half, this::apply).active = java || agent || tune;
        button(Component.translatable("gui.cancel"), half + 4, 134, panel - half - 4, this::onClose);

        boolean canRestore = plan.backup || plan.profileBackup;
        boolean atStartup = parent instanceof TitleScreen;
        if (canRestore && atStartup) {
            button(Component.translatable("screen.nitro.optimize.restore"), 0, 158, half, this::restore);
            button(Component.translatable("screen.nitro.optimize.hide"), half + 4, 158, panel - half - 4, this::hide);
        } else if (canRestore) {
            button(Component.translatable("screen.nitro.optimize.restore"), 0, 158, panel, this::restore);
        } else if (atStartup) {
            button(Component.translatable("screen.nitro.optimize.hide"), 0, 158, panel, this::hide);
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
        if (!plan.agentWorthwhile) return Component.translatable("screen.nitro.optimize.value.not_needed");
        return Component.translatable("screen.nitro.optimize.value.manual");
    }

    private Component agentTip() {
        if (plan.active) return Component.translatable("screen.nitro.optimize.agent.active_tip");
        if (!plan.agentWorthwhile) return Component.translatable("screen.nitro.optimize.agent.not_needed_tip");
        if (plan.canWriteArg) return Component.translatable("screen.nitro.optimize.agent.argument_tip");
        if (plan.canAttach) return Component.translatable("screen.nitro.optimize.agent.attach_tip");
        return Component.translatable("screen.nitro.optimize.agent.manual_tip");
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
        tune = false;
        message = summary();
    }

    private Component summary() {
        String key;
        if (plan.state.equals("Failed")) {
            key = "failed";
        } else if (plan.state.startsWith("Applied") && ((plan.state.contains("java") && Runtime.version().feature() < 24)
                || (plan.state.contains("agent") && !plan.active))) {
            key = "not_active";
        } else if (java) {
            key = "java_warning";
        } else if (plan.curse && agent && plan.canWriteArg) {
            key = "curse_warning";
        } else if (plan.manual && !agent) {
            key = "manual";
        } else if (agent || tune) {
            key = "restart";
        } else if (!plan.java25.isEmpty()) {
            key = "java_optional";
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
    private void toggle(String name, boolean on, boolean enabled, int y, Component fixed, Component tip) {
        Component value = fixed != null ? fixed : Component.translatable(on ? "options.on" : "options.off");
        Component label = name.equals("fixes_off")
            ? Component.translatable("screen.nitro.optimize.fixes_off", plan.fixes.size(), value)
            : Component.translatable("screen.nitro.optimize." + name, value);
        Button b = button(label, 0, y, panel, () -> {
            if (name.equals("java")) java = !java;
            else if (name.equals("agent")) agent = !agent;
            else tune = !tune;
            message = summary();
            rebuildWidgets();
        });
        b.active = enabled;
        b.setTooltip(Tooltip.create(tip));
    }

    private void apply() {
        String mode = (java ? "java" : "") + (agent && plan.canWriteArg ? "agent" : "");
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
            : Component.translatable("screen.nitro.optimize.subtitle", plan.hint.launcher(), Runtime.version().feature());
        g.drawCenteredString(font, subtitle, center, top + 13, 0xd2d2d2);
        g.drawCenteredString(font, message, center, top + 26, 0xb8b8b8);
    }
}
