package net.royalsmp.companion.client.video;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.royalsmp.companion.client.updater.SilentUpdaterConfig;

import java.util.function.Consumer;

/**
 * Lightweight, zero-native-dependency cinematic cutscene & overlay renderer (v2.0.0).
 *
 * Features matching Vanilla Progression: Deep Freeze:
 * - Clean 2.39:1 letterbox bars (zero intrusive text during cinematic camera shots)
 * - White Void luminous dialogue mode ("HELLO.", "WOULD YOU LIKE TO TRY AGAIN?")
 * - Bottom-right "HOLD [SPACE] TO SKIP" progress pill (works with PC Space & MojoLauncher Jump button)
 * - White flash, golden sky-dive glow, and independent seamless teleport fade
 * - Zero idle CPU/GPU cost when nothing is playing
 */
public final class AdaptiveOverlayPlayer {
    private static final long SKIP_HOLD_MS = 950L;

    private volatile boolean active = false;
    private volatile CutsceneScene currentScene = null;
    private volatile long startTimeMs = 0L;

    // Independent screen fade / void mist tint
    private volatile boolean fadeActive = false;
    private volatile long fadeStartMs = 0L;
    private volatile long fadeDurationMs = 0L;
    private volatile int fadeColorRgb = 0xFFFFFF;
    private volatile float fadePeakAlpha = 1.0f;

    // Hold-to-skip tracking (via mc.options.keyJump — zero GLFW dependency)
    private volatile boolean skippableOverride = false;
    private long skipHoldStartMs = -1L;
    private boolean skipSentForScene = false;

    private final Consumer<String> onFinishedCallback;

    public AdaptiveOverlayPlayer(Consumer<String> onFinishedCallback) {
        this.onFinishedCallback = onFinishedCallback;
    }

    public boolean isActive() {
        return active;
    }

    public void play(String id, long durationMs) {
        playScene(CutsceneScene.builtIn(id, durationMs));
    }

    public void playScene(CutsceneScene scene) {
        this.currentScene = scene;
        this.startTimeMs = Util.getMillis();
        this.skipHoldStartMs = -1L;
        this.skipSentForScene = false;
        this.active = true;
    }

    public void setSkippable(boolean skippable) {
        this.skippableOverride = skippable;
        if (!skippable) {
            this.skipHoldStartMs = -1L;
            this.skipSentForScene = false;
        }
    }

    public void triggerFade(float peakAlpha, long durationMs, int colorRgb) {
        this.fadePeakAlpha = Math.max(0.05f, Math.min(peakAlpha, 1.0f));
        this.fadeDurationMs = Math.max(250L, Math.min(durationMs, 15_000L));
        this.fadeColorRgb = colorRgb & 0xFFFFFF;
        this.fadeStartMs = Util.getMillis();
        this.fadeActive = true;
    }

    public void stop(boolean notifyServer) {
        this.fadeActive = false;
        this.skippableOverride = false;
        this.skipHoldStartMs = -1L;
        if (!active) {
            return;
        }
        CutsceneScene prev = this.currentScene;
        this.active = false;
        this.currentScene = null;
        if (notifyServer && prev != null) {
            onFinishedCallback.accept("video_done|" + prev.id);
        }
    }

    /**
     * Called once per client tick to handle HOLD [SPACE] / Jump-button TO SKIP cleanly
     * on both PC and MojoLauncher Android ARM64 (zero GLFW imports).
     */
    public void tickSkip(Minecraft mc) {
        boolean canSkip = skippableOverride || (active && currentScene != null && currentScene.skippable);
        if (!canSkip || mc.player == null || mc.screen != null) {
            skipHoldStartMs = -1L;
            return;
        }
        if (mc.options.keyJump.isDown()) {
            long now = Util.getMillis();
            if (skipHoldStartMs < 0L) {
                skipHoldStartMs = now;
            } else if (!skipSentForScene && (now - skipHoldStartMs) >= SKIP_HOLD_MS) {
                skipSentForScene = true;
                onFinishedCallback.accept("skip_story");
                stop(false);
            }
        } else {
            skipHoldStartMs = -1L;
        }
    }

    public void extract(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        long now = Util.getMillis();
        int screenW = graphics.guiWidth();
        int screenH = graphics.guiHeight();

        // 1. Render transition fade / void mist underneath dialogue text
        if (fadeActive) {
            long fElapsed = now - fadeStartMs;
            if (fElapsed >= fadeDurationMs) {
                fadeActive = false;
            } else {
                float p = (float) fElapsed / (float) fadeDurationMs;
                float env;
                if (p < 0.20f) {
                    env = p / 0.20f;
                } else if (p < 0.65f) {
                    env = 1.0f;
                } else {
                    env = 1.0f - ((p - 0.65f) / 0.35f);
                }
                int a = Math.round(env * fadePeakAlpha * 255.0f);
                if (a > 2) {
                    graphics.fill(0, 0, screenW, screenH, (a << 24) | fadeColorRgb);
                }
            }
        }

        // 2. Render active cutscene scene
        if (active) {
            CutsceneScene scene = this.currentScene;
            if (scene != null) {
                long elapsed = now - startTimeMs;
                if (elapsed >= scene.durationMs) {
                    stop(true);
                } else {
                    renderScene(graphics, mc.font, scene, elapsed, now, screenW, screenH);
                }
            }
        }

        // 3. Bottom-right clean "HOLD [SPACE] TO SKIP" pill when skippable
        boolean canSkip = skippableOverride || (active && currentScene != null && currentScene.skippable);
        if (canSkip && mc.screen == null) {
            renderSkipPill(graphics, mc.font, now, screenW, screenH);
        }
    }

    private void renderScene(
            GuiGraphicsExtractor graphics,
            Font font,
            CutsceneScene scene,
            long elapsed,
            long now,
            int screenW,
            int screenH
    ) {
        float fadeIn = Math.min(1.0f, elapsed / 420.0f);
        float fadeOut = Math.min(1.0f, (scene.durationMs - elapsed) / 520.0f);
        float alphaFactor = Math.min(fadeIn, fadeOut);
        int fgAlpha = Math.round(alphaFactor * 255.0f);
        if (fgAlpha <= 4) {
            return;
        }

        boolean isMobile = SilentUpdaterConfig.isMobileEnvironment();
        boolean isVoidDialogue = scene.id.startsWith("df_act4_void");

        // Procedural UI shake
        int shakeX = 0;
        int shakeY = 0;
        if (scene.shakeAtMs >= 0 && scene.shakeStrength > 0.0f && elapsed >= scene.shakeAtMs) {
            long shakeElapsed = elapsed - scene.shakeAtMs;
            if (shakeElapsed < 1_400L) {
                float decay = 1.0f - (shakeElapsed / 1_400.0f);
                float amp = scene.shakeStrength * decay * decay;
                shakeX = Math.round((float) Math.sin(now * 0.07) * amp);
                shakeY = Math.round((float) Math.cos(now * 0.09) * amp);
            }
        }

        // 2.39:1 Letterbox bars (clean black, no noisy rainbow lines during chase)
        int barH = scene.letterbox ? Math.round(Math.min(screenH * 0.12f, isMobile ? 28.0f : 40.0f) * alphaFactor) : 0;
        if (barH > 0) {
            int barColor = (Math.round(alphaFactor * 240.0f) << 24);
            graphics.fill(0, 0, screenW, barH, barColor);
            graphics.fill(0, screenH - barH, screenW, screenH, barColor);
        }

        // White flash on orb touch / landing / portal transition
        if (scene.flashAtMs >= 0 && elapsed >= scene.flashAtMs) {
            long flashElapsed = elapsed - scene.flashAtMs;
            if (flashElapsed < 650L) {
                float flashAlpha = 1.0f - (flashElapsed / 650.0f);
                int a = Math.round(flashAlpha * flashAlpha * 245.0f);
                if (a > 2) {
                    graphics.fill(0, 0, screenW, screenH, (a << 24) | 0xFFFFFF);
                }
            }
        }

        if (isVoidDialogue) {
            // Crisp dark-on-white typography off to the right of the hovering Allay companion
            int tx = Math.round(screenW * 0.68f) + shakeX;
            int ty = Math.round(screenH * 0.44f) + shakeY;
            int darkColor = (fgAlpha << 24) | 0x0F172A;
            graphics.centeredText(font, Component.literal(scene.title), tx, ty, darkColor);
            return;
        }

        // Standard title/subtitle/caption (only drawn when non-empty)
        int centerX = (screenW / 2) + shakeX;
        int titleY = Math.max(barH + 18, (int) (screenH * 0.34f)) + shakeY;

        if (!scene.title.isEmpty()) {
            graphics.centeredText(font, Component.literal(scene.title), centerX, titleY, (fgAlpha << 24) | scene.accentRgb);
        }
        if (!scene.subtitle.isEmpty()) {
            graphics.centeredText(font, Component.literal(scene.subtitle), centerX, titleY + 14, (fgAlpha << 24) | 0xF8FAFC);
        }
        if (!scene.caption.isEmpty()) {
            long capStart = 450L;
            int visibleChars = elapsed > capStart ? (int) Math.min(scene.caption.length(), (elapsed - capStart) / 38L) : 0;
            if (visibleChars > 0) {
                int capY = Math.max(titleY + 34, screenH - Math.max(barH, 16) - 18);
                graphics.centeredText(font, Component.literal(scene.caption.substring(0, visibleChars)), centerX, capY, (fgAlpha << 24) | 0xCBD5E1);
            }
        }
    }

    private void renderSkipPill(GuiGraphicsExtractor graphics, Font font, long now, int screenW, int screenH) {
        String label = "HOLD [SPACE] TO SKIP";
        int textW = font.width(label);
        int padX = 8;
        int pillW = textW + padX * 2;
        int pillH = 16;
        int x = screenW - pillW - 10;
        int y = screenH - pillH - 10;

        graphics.fill(x, y, x + pillW, y + pillH, 0xB00F172A);
        graphics.text(font, Component.literal(label), x + padX, y + 4, 0xFFE2E8F0);

        if (skipHoldStartMs >= 0L) {
            float prog = Math.min(1.0f, (float) (now - skipHoldStartMs) / (float) SKIP_HOLD_MS);
            int fillW = Math.round(pillW * prog);
            graphics.fill(x, y + pillH - 2, x + fillW, y + pillH, 0xFF38BDF8);
        }
    }
}
