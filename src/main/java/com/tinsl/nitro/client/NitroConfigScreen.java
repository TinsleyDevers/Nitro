package com.tinsl.nitro.client;

import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.common.NitroSettings;
import com.tinsl.nitro.compat.NitroReport;
import com.tinsl.nitro.diagnostics.NitroDiagnostics;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Properties;

public final class NitroConfigScreen extends Screen {
    private enum Option {
        AGENT("autoAttachAgent", "agent"), JEI("asyncJei", "jei"),
        REPORT("startupReport", "report"), DETAIL("detailedDiagnostics", "detail");

        final String configKey;
        final String label;

        Option(String configKey, String label) {
            this.configKey = configKey;
            this.label = "screen.nitro." + label;
        }
    }

    private final Screen parent;
    private final NitroSettings settings;
    private final String version;
    private final EnumMap<Option, Boolean> initial = new EnumMap<>(Option.class);
    private final EnumMap<Option, Boolean> selected = new EnumMap<>(Option.class);
    private Component status = Component.empty();
    private int top;

    public static void register(ModContainer mod, NitroSettings settings, String version) {
        mod.registerExtensionPoint(IConfigScreenFactory.class,
            (container, parent) -> new NitroConfigScreen(parent, settings, version));
        if (settings.asyncJei) {
            NeoForge.EVENT_BUS.addListener(NitroConfigScreen::drawJeiStatus);
        }
    }

    private NitroConfigScreen(Screen parent, NitroSettings settings, String version) {
        super(Component.translatable("screen.nitro.title"));
        this.parent = parent;
        this.settings = settings;
        this.version = version;
        initial.put(Option.AGENT, settings.autoAttachAgent);
        initial.put(Option.JEI, settings.asyncJei);
        initial.put(Option.REPORT, settings.startupReport);
        initial.put(Option.DETAIL, settings.detailedDiagnostics);
        try {
            Properties saved = NitroSettings.readSaved(FMLPaths.GAMEDIR.get());
            initial.replaceAll((option, effective) -> {
                String value = saved.getProperty(option.configKey);
                if (overridden(option) || value == null) {
                    return effective;
                }
                return Boolean.parseBoolean(value.trim());
            });
        } catch (IOException | IllegalArgumentException failure) {
            status = Component.translatable("screen.nitro.read_error");
            Nitro.LOGGER.warn("Nitro: could not read saved settings for the config screen", failure);
        }
        selected.putAll(initial);
    }

    @Override
    protected void init() {
        int width = Math.min(320, this.width - 16);
        int x = (this.width - width) / 2;
        top = Math.max(4, (height - 214) / 2);
        int y = top + 48;
        for (Option option : Option.values()) {
            Button button = addRenderableWidget(Button.builder(label(option), action -> {
                selected.compute(option, (key, previous) -> !previous);
                action.setMessage(label(option));
            }).bounds(x, y, width, 20).build());
            button.active = !overridden(option);
            y += 22;
        }
        addRenderableWidget(Button.builder(Component.translatable("screen.nitro.copy"), button -> copyReport())
            .bounds(x, y + 4, width, 20).build());
        int half = (width - 4) / 2;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> save())
            .bounds(x, y + 28, half, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
            .bounds(x + half + 4, y + 28, width - half - 4, 20).build());
    }

    private boolean overridden(Option option) {
        return settings.overriddenKeys.stream().anyMatch(key -> key.startsWith(option.configKey + "="));
    }

    private Component label(Option option) {
        Component value = Component.translatable(selected.get(option) ? "options.on" : "options.off");
        Component label = Component.translatable(option.label, value);
        return overridden(option) ? Component.translatable("screen.nitro.overridden", label) : label;
    }

    private void save() {
        var changes = new LinkedHashMap<String, String>();
        for (Option option : Option.values()) {
            if (!overridden(option) && !initial.get(option).equals(selected.get(option))) {
                changes.put(option.configKey, selected.get(option).toString());
            }
        }
        try {
            NitroSettings.save(FMLPaths.GAMEDIR.get(), changes);
            onClose();
        } catch (IOException failure) {
            status = Component.translatable("screen.nitro.save_error");
            Nitro.LOGGER.warn("Nitro: could not save settings", failure);
        }
    }

    private void copyReport() {
        List<String> lines = new ArrayList<>();
        lines.add(NitroReport.render(settings, version));
        if (settings.detailedDiagnostics) {
            FrameDiagnostics.appendTo(lines);
        }
        minecraft.keyboardHandler.setClipboard(String.join(System.lineSeparator(), lines));
        status = Component.translatable("screen.nitro.copied");
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, top, 0xffffff);
        graphics.drawCenteredString(font,
            Component.translatable("screen.nitro.agent_status", NitroReport.agentState(settings)), width / 2, top + 13, 0xd2d2d2);
        graphics.drawCenteredString(font, Component.translatable("screen.nitro.restart"), width / 2, top + 26, 0xb8b8b8);
        graphics.drawCenteredString(font, status, width / 2, top + 190, 0xffdf82);
    }

    private static void drawJeiStatus(RenderGuiEvent.Post event) {
        var state = NitroDiagnostics.jeiState();
        var client = net.minecraft.client.Minecraft.getInstance();
        if (client.level == null || client.screen != null || client.options.hideGui
            || (state != NitroDiagnostics.JeiState.INDEXING && state != NitroDiagnostics.JeiState.FALLBACK)) {
            return;
        }
        Component text = Component.translatable(state == NitroDiagnostics.JeiState.INDEXING
            ? "screen.nitro.jei_indexing" : "screen.nitro.jei_fallback");
        GuiGraphics graphics = event.getGuiGraphics();
        int x = graphics.guiWidth() - client.font.width(text) - 8;
        if (x < 4) {
            return;
        }
        graphics.fill(x - 4, 5, graphics.guiWidth() - 4, 19, 0xb0191919);
        graphics.drawString(client.font, text, x, 8, 0xffdf82);
    }
}
