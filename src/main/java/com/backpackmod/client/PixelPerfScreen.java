package com.backpackmod.client;

import com.backpackmod.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Pixel Client Performance Optimization Screen (Unified Pixel Signature Theme):
 * Dedicated client-side controls for smooth GPU chunk border rendering,
 * custom Pixel tool & 3D backpack animations, and cached AOE/Vein outline previews.
 */
public class PixelPerfScreen extends Screen {
    private static final int PANEL_W = 356;
    private static final int PANEL_H = 272;
    private static final int HEADER_H = 26;

    private final Screen parent;

    public PixelPerfScreen(Screen parent) {
        super(Component.translatable("gui.backpackmod.perf_title"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        PixelClientPerfConfig.save();
        PixelClientPerfConfig.syncToServer();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(parent);
        }
    }

    @Override
    protected void init() {
        super.init();
        rebuildWidgets();
    }

    private int panelX() { return (this.width - PANEL_W) / 2; }
    private int panelY() { return (this.height - PANEL_H) / 2; }

    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        PixelClientPerfConfig cfg = PixelClientPerfConfig.get();
        int x = panelX();
        int y = panelY();

        // Close / Back button
        addRenderableWidget(Button.builder(
                        Component.literal(parent != null ? "←" : "✕")
                                .withStyle(parent != null ? ChatFormatting.AQUA : ChatFormatting.RED, ChatFormatting.BOLD),
                        b -> onClose())
                .bounds(x + PANEL_W - 22, y + 5, 16, 16)
                .build());

        // 3 One-Click Optimization Presets (Quality / Balanced / Max FPS)
        PixelClientPerfConfig.Preset activePreset = cfg.detectActivePreset();
        int presetY = y + 34;
        int pw = 108;

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.perf_preset_quality")
                                .withStyle(activePreset == PixelClientPerfConfig.Preset.QUALITY
                                        ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> {
                            cfg.applyPreset(PixelClientPerfConfig.Preset.QUALITY);
                            HammerOutlineRenderer.clearCache();
                            rebuildWidgets();
                        })
                .bounds(x + 12, presetY, pw, 18).build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.perf_preset_balanced")
                                .withStyle(activePreset == PixelClientPerfConfig.Preset.BALANCED
                                        ? ChatFormatting.AQUA : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> {
                            cfg.applyPreset(PixelClientPerfConfig.Preset.BALANCED);
                            HammerOutlineRenderer.clearCache();
                            rebuildWidgets();
                        })
                .bounds(x + 124, presetY, pw, 18).build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.backpackmod.perf_preset_fps")
                                .withStyle(activePreset == PixelClientPerfConfig.Preset.PERFORMANCE
                                        ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD),
                        b -> {
                            cfg.applyPreset(PixelClientPerfConfig.Preset.PERFORMANCE);
                            HammerOutlineRenderer.clearCache();
                            rebuildWidgets();
                        })
                .bounds(x + 236, presetY, pw, 18).build());

        // === Section 1: Chunk Border Rendering ===
        int btnX = x + PANEL_W - 122;
        int btnW = 108;

        // Row 1: Border Render Engine (GPU Smooth -> Hybrid -> Particles -> OFF)
        addRenderableWidget(Button.builder(borderModeLabel(cfg.borderRenderMode), b -> {
                    cfg.borderRenderMode = nextBorderMode(cfg.borderRenderMode);
                    if (cfg.borderRenderMode == PixelClientPerfConfig.BorderRenderMode.SMOOTH_LINES
                            || cfg.borderRenderMode == PixelClientPerfConfig.BorderRenderMode.OFF) {
                        cfg.borderParticleDensity = PixelClientPerfConfig.ParticleDensity.OFF;
                    } else if (cfg.borderParticleDensity == PixelClientPerfConfig.ParticleDensity.OFF) {
                        cfg.borderParticleDensity = cfg.borderRenderMode == PixelClientPerfConfig.BorderRenderMode.HYBRID
                                ? PixelClientPerfConfig.ParticleDensity.LOW
                                : PixelClientPerfConfig.ParticleDensity.MEDIUM;
                    }
                    PixelClientPerfConfig.save();
                    PixelClientPerfConfig.syncToServer();
                    rebuildWidgets();
                })
                .bounds(btnX, y + 76, btnW, 18).build());

        // Row 2: Border Render Distance (- [N chunks] +)
        Button distMinus = addRenderableWidget(Button.builder(Component.literal("-").withStyle(ChatFormatting.BOLD), b -> {
                    if (cfg.borderViewChunks > 3) {
                        cfg.borderViewChunks--;
                        PixelClientPerfConfig.save();
                        PixelClientPerfConfig.syncToServer();
                        rebuildWidgets();
                    }
                })
                .bounds(btnX, y + 100, 22, 18).build());
        distMinus.active = cfg.borderViewChunks > 3;

        Button distPlus = addRenderableWidget(Button.builder(Component.literal("+").withStyle(ChatFormatting.BOLD), b -> {
                    if (cfg.borderViewChunks < 10) {
                        cfg.borderViewChunks++;
                        PixelClientPerfConfig.save();
                        PixelClientPerfConfig.syncToServer();
                        rebuildWidgets();
                    }
                })
                .bounds(btnX + btnW - 22, y + 100, 22, 18).build());
        distPlus.active = cfg.borderViewChunks < 10;

        // Row 3: Border Particle Density (OFF / LOW / MED / HIGH)
        Button densityBtn = addRenderableWidget(Button.builder(densityLabel(cfg), b -> {
                    cfg.borderParticleDensity = nextDensity(cfg.borderParticleDensity);
                    if (cfg.borderParticleDensity != PixelClientPerfConfig.ParticleDensity.OFF
                            && cfg.borderRenderMode == PixelClientPerfConfig.BorderRenderMode.SMOOTH_LINES) {
                        cfg.borderRenderMode = PixelClientPerfConfig.BorderRenderMode.HYBRID;
                    }
                    PixelClientPerfConfig.save();
                    PixelClientPerfConfig.syncToServer();
                    rebuildWidgets();
                })
                .bounds(btnX, y + 124, btnW, 18).build());
        densityBtn.active = cfg.borderRenderMode != PixelClientPerfConfig.BorderRenderMode.OFF;

        // Row 4: Smooth Border Glow Pulse
        Button pulseBtn = addRenderableWidget(Button.builder(toggleLabel(cfg.smoothBorderPulse), b -> {
                    cfg.smoothBorderPulse = !cfg.smoothBorderPulse;
                    PixelClientPerfConfig.save();
                    rebuildWidgets();
                })
                .bounds(btnX, y + 148, btnW, 18).build());
        pulseBtn.active = cfg.usesGpuBorders();

        // === Section 2: Custom Pixel Animations & Outline Cache ===
        // Row 5: Tool Swing Animations
        addRenderableWidget(Button.builder(toggleLabel(cfg.toolSwingAnimations), b -> {
                    cfg.toolSwingAnimations = !cfg.toolSwingAnimations;
                    PixelClientPerfConfig.save();
                    rebuildWidgets();
                })
                .bounds(btnX, y + 188, btnW, 18).build());

        // Row 6: 3D Backpack Physics
        addRenderableWidget(Button.builder(toggleLabel(cfg.backpackPhysicsAnimation), b -> {
                    cfg.backpackPhysicsAnimation = !cfg.backpackPhysicsAnimation;
                    PixelClientPerfConfig.save();
                    rebuildWidgets();
                })
                .bounds(btnX, y + 212, btnW, 18).build());

        // Row 7: AOE / Vein Block Outlines (FULL / REDUCED / OFF)
        addRenderableWidget(Button.builder(outlineLabel(cfg.outlineMode), b -> {
                    cfg.outlineMode = nextOutlineMode(cfg.outlineMode);
                    HammerOutlineRenderer.clearCache();
                    PixelClientPerfConfig.save();
                    rebuildWidgets();
                })
                .bounds(btnX, y + 236, btnW, 18).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, PixelUiTheme.COL_BACKDROP);

        PixelClientPerfConfig cfg = PixelClientPerfConfig.get();
        int x = panelX();
        int y = panelY();

        PixelUiTheme.drawWindow(g, x, y, PANEL_W, PANEL_H, HEADER_H);
        PixelUiTheme.drawHeaderTitle(g, this.font, new ItemStack(Items.SPYGLASS), this.title, x, y);

        // Live FPS Pill in header (updates live so players see optimization impact immediately)
        int fps = Minecraft.getInstance().getFps();
        String fpsText = fps + " FPS";
        int fpsCol = PixelHudOverlay.fpsColor(fps);
        int pillW = Math.max(48, this.font.width(fpsText) + 12);
        int pillX = x + PANEL_W - 28 - pillW;
        g.fill(pillX, y + 5, pillX + pillW, y + 21, PixelUiTheme.COL_SLOT_BG);
        g.fill(pillX, y + 5, pillX + pillW, y + 6, PixelUiTheme.COL_BORDER);
        g.fill(pillX, y + 20, pillX + pillW, y + 21, PixelUiTheme.COL_BORDER);
        g.centeredText(this.font, fpsText, pillX + pillW / 2, y + 9, fpsCol);

        // Active preset accent bar
        PixelClientPerfConfig.Preset activePreset = cfg.detectActivePreset();
        int presetY = y + 34;
        if (activePreset == PixelClientPerfConfig.Preset.QUALITY) {
            PixelUiTheme.drawActiveTabAccent(g, x + 12, presetY, 108, 18, PixelUiTheme.COL_AMETHYST);
        } else if (activePreset == PixelClientPerfConfig.Preset.BALANCED) {
            PixelUiTheme.drawActiveTabAccent(g, x + 124, presetY, 108, 18, PixelUiTheme.COL_CYAN);
        } else if (activePreset == PixelClientPerfConfig.Preset.PERFORMANCE) {
            PixelUiTheme.drawActiveTabAccent(g, x + 236, presetY, 108, 18, PixelUiTheme.COL_EMERALD);
        }

        // Section 1 Card: Chunk Borders
        PixelUiTheme.drawCard(g, x + 10, y + 60, PANEL_W - 20, 112, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.item(new ItemStack(ModRegistry.PIXEL_LAND_CLAIM), x + 16, y + 62);
        g.text(this.font, Component.translatable("gui.backpackmod.perf_sec_borders"),
                x + 34, y + 65, PixelUiTheme.COL_TEXT_GOLD, true);

        g.text(this.font, Component.translatable("gui.backpackmod.perf_border_mode"),
                x + 20, y + 81, PixelUiTheme.COL_TEXT_PRIMARY, false);
        g.text(this.font, Component.translatable("gui.backpackmod.perf_border_dist"),
                x + 20, y + 105, PixelUiTheme.COL_TEXT_PRIMARY, false);
        g.text(this.font, Component.translatable("gui.backpackmod.perf_border_particles"),
                x + 20, y + 129, PixelUiTheme.COL_TEXT_PRIMARY, false);
        g.text(this.font, Component.translatable("gui.backpackmod.perf_border_pulse"),
                x + 20, y + 153, PixelUiTheme.COL_TEXT_PRIMARY, false);

        // Render Distance readout box between '-' and '+' buttons
        int btnX = x + PANEL_W - 122;
        int midX = btnX + 24;
        int midW = 108 - 48;
        g.fill(midX, y + 100, midX + midW, y + 118, PixelUiTheme.COL_SLOT_BG);
        g.fill(midX, y + 100, midX + midW, y + 101, PixelUiTheme.COL_BORDER);
        g.fill(midX, y + 117, midX + midW, y + 118, PixelUiTheme.COL_BORDER);
        String distStr = cfg.borderViewChunks + " (" + (cfg.borderViewChunks * 16) + "m)";
        g.centeredText(this.font, distStr, midX + midW / 2, y + 105, PixelUiTheme.COL_TEXT_CYAN);

        // Section 2 Card: Custom Animations & Outline Cache
        PixelUiTheme.drawCard(g, x + 10, y + 176, PANEL_W - 20, 86, PixelUiTheme.COL_CARD, PixelUiTheme.COL_CARD_BORDER);
        g.text(this.font, Component.translatable("gui.backpackmod.perf_sec_anims"),
                x + 20, y + 179, PixelUiTheme.COL_TEXT_CYAN, true);

        g.text(this.font, Component.translatable("gui.backpackmod.perf_tool_anims"),
                x + 20, y + 193, PixelUiTheme.COL_TEXT_PRIMARY, false);
        g.text(this.font, Component.translatable("gui.backpackmod.perf_backpack_anims"),
                x + 20, y + 217, PixelUiTheme.COL_TEXT_PRIMARY, false);
        g.text(this.font, Component.translatable("gui.backpackmod.perf_outline_mode"),
                x + 20, y + 241, PixelUiTheme.COL_TEXT_PRIMARY, false);
    }

    private static Component toggleLabel(boolean enabled) {
        return Component.translatable(enabled ? "gui.backpackmod.claim_on" : "gui.backpackmod.claim_off")
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD);
    }

    private static Component borderModeLabel(PixelClientPerfConfig.BorderRenderMode mode) {
        return switch (mode) {
            case SMOOTH_LINES -> Component.translatable("gui.backpackmod.perf_mode_gpu").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
            case HYBRID -> Component.translatable("gui.backpackmod.perf_mode_hybrid").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
            case PARTICLES_ONLY -> Component.translatable("gui.backpackmod.perf_mode_particles").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
            case OFF -> Component.translatable("gui.backpackmod.claim_off").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD);
        };
    }

    private static Component densityLabel(PixelClientPerfConfig cfg) {
        int lvl = cfg.effectiveServerParticleLevel();
        return switch (lvl) {
            case 0 -> Component.translatable("gui.backpackmod.perf_density_off").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD);
            case 1 -> Component.translatable("gui.backpackmod.perf_density_low").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
            case 2 -> Component.translatable("gui.backpackmod.perf_density_med").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
            default -> Component.translatable("gui.backpackmod.perf_density_high").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        };
    }

    private static Component outlineLabel(PixelClientPerfConfig.OutlineMode mode) {
        return switch (mode) {
            case FULL -> Component.translatable("gui.backpackmod.perf_outline_full").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
            case REDUCED -> Component.translatable("gui.backpackmod.perf_outline_reduced").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
            case OFF -> Component.translatable("gui.backpackmod.claim_off").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD);
        };
    }

    private static PixelClientPerfConfig.BorderRenderMode nextBorderMode(PixelClientPerfConfig.BorderRenderMode m) {
        return switch (m) {
            case SMOOTH_LINES -> PixelClientPerfConfig.BorderRenderMode.HYBRID;
            case HYBRID -> PixelClientPerfConfig.BorderRenderMode.PARTICLES_ONLY;
            case PARTICLES_ONLY -> PixelClientPerfConfig.BorderRenderMode.OFF;
            case OFF -> PixelClientPerfConfig.BorderRenderMode.SMOOTH_LINES;
        };
    }

    private static PixelClientPerfConfig.ParticleDensity nextDensity(PixelClientPerfConfig.ParticleDensity d) {
        return switch (d) {
            case OFF -> PixelClientPerfConfig.ParticleDensity.LOW;
            case LOW -> PixelClientPerfConfig.ParticleDensity.MEDIUM;
            case MEDIUM -> PixelClientPerfConfig.ParticleDensity.HIGH;
            case HIGH -> PixelClientPerfConfig.ParticleDensity.OFF;
        };
    }

    private static PixelClientPerfConfig.OutlineMode nextOutlineMode(PixelClientPerfConfig.OutlineMode m) {
        return switch (m) {
            case FULL -> PixelClientPerfConfig.OutlineMode.REDUCED;
            case REDUCED -> PixelClientPerfConfig.OutlineMode.OFF;
            case OFF -> PixelClientPerfConfig.OutlineMode.FULL;
        };
    }
}
