package net.royalsmp.companion.client.video;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.royalsmp.companion.client.updater.SilentUpdaterConfig;

import java.util.function.Consumer;

/**
 * Lightweight, zero-native-dependency cinematic cutscene & overlay renderer.
 *
 * Supports Story Cutscenes-style effects:
 * - 2.39:1 cinematic black letterbox bars with smooth fade in/out
 * - White lightning/impact screen flash
 * - Standalone full-screen transition fade (for seamless server teleports)
 * - Procedural screen shake (decays smoothly)
 * - Title, subtitle, and typewriter caption text
 * - Zero idle CPU/GPU cost when nothing is playing
 */
public final class AdaptiveOverlayPlayer {
    private volatile boolean active = false;
    private volatile CutsceneScene currentScene = null;
    private volatile long startTimeMs = 0L;

    // Independent screen fade for seamless act cuts & teleports
    private volatile boolean fadeActive = false;
    private volatile long fadeStartMs = 0L;
    private volatile long fadeDurationMs = 0L;
    private volatile int fadeColorRgb = 0xFFFFFF;
    private volatile float fadePeakAlpha = 1.0f;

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
        this.active = true;
    }

    public void triggerFade(float peakAlpha, long durationMs, int colorRgb) {
        this.fadePeakAlpha = Math.max(0.05f, Math.min(peakAlpha, 1.0f));
        this.fadeDurationMs = Math.max(250L, Math.min(durationMs, 6_000L));
        this.fadeColorRgb = colorRgb & 0xFFFFFF;
        this.fadeStartMs = Util.getMillis();
        this.fadeActive = true;
    }

    public void stop(boolean notifyServer) {
        this.fadeActive = false;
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

    public void extract(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        long now = Util.getMillis();
        int screenW = graphics.guiWidth();
        int screenH = graphics.guiHeight();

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

        // Independent teleport/transition fade rendered on top
        if (fadeActive) {
            long fElapsed = now - fadeStartMs;
            if (fElapsed >= fadeDurationMs) {
                fadeActive = false;
            } else {
                float p = (float) fElapsed / (float) fadeDurationMs;
                // Quick ramp up (first 25%), brief hold (25-45%), smooth dissolve (45-100%)
                float env;
                if (p < 0.25f) {
                    env = p / 0.25f;
                } else if (p < 0.45f) {
                    env = 1.0f;
                } else {
                    env = 1.0f - ((p - 0.45f) / 0.55f);
                }
                int a = Math.round(env * fadePeakAlpha * 255.0f);
                if (a > 2) {
                    graphics.fill(0, 0, screenW, screenH, (a << 24) | fadeColorRgb);
                }
            }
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
        float fadeIn = Math.min(1.0f, elapsed / 500.0f);
        float fadeOut = Math.min(1.0f, (scene.durationMs - elapsed) / 600.0f);
        float alphaFactor = Math.min(fadeIn, fadeOut);
        int fgAlpha = Math.round(alphaFactor * 255.0f);
        if (fgAlpha <= 4) {
            return;
        }

        boolean isMobile = SilentUpdaterConfig.isMobileEnvironment();

        // Procedural UI shake offset around impact timestamp
        int shakeX = 0;
        int shakeY = 0;
        if (scene.shakeAtMs >= 0 && scene.shakeStrength > 0.0f && elapsed >= scene.shakeAtMs) {
            long shakeElapsed = elapsed - scene.shakeAtMs;
            if (shakeElapsed < 1_800L) {
                float decay = 1.0f - (shakeElapsed / 1_800.0f);
                float amp = scene.shakeStrength * decay * decay;
                shakeX = Math.round((float) Math.sin(now * 0.065) * amp);
                shakeY = Math.round((float) Math.cos(now * 0.085) * amp);
            }
        }

        // 1. 2.39:1 Cinematic Letterbox Black Bars
        int barH = scene.letterbox ? Math.round(Math.min(screenH * 0.14f, isMobile ? 34.0f : 48.0f) * alphaFactor) : 0;
        if (barH > 0) {
            int barColor = (Math.round(alphaFactor * 245.0f) << 24);
            graphics.fill(0, 0, screenW, barH, barColor);
            graphics.fill(0, screenH - barH, screenW, screenH, barColor);

            int lineColor = (Math.round(alphaFactor * 160.0f) << 24) | scene.accentRgb;
            graphics.fill(0, barH - 1, screenW, barH, lineColor);
            graphics.fill(0, screenH - barH, screenW, screenH - barH + 1, lineColor);
        }

        // 2. White Lightning / Impact Flash Overlay
        if (scene.flashAtMs >= 0 && elapsed >= scene.flashAtMs) {
            long flashElapsed = elapsed - scene.flashAtMs;
            if (flashElapsed < 550L) {
                float flashAlpha = (1.0f - (flashElapsed / 550.0f));
                int a = Math.round(flashAlpha * flashAlpha * 220.0f);
                if (a > 2) {
                    graphics.fill(0, 0, screenW, screenH, (a << 24) | 0xFFFFFF);
                }
            }
        }

        // 3. Center Title & Subtitle
        int titleColor = (fgAlpha << 24) | 0xF8FAFC;
        int accentTextColor = (fgAlpha << 24) | scene.accentRgb;
        int subColor = (fgAlpha << 24) | 0xCBD5E1;

        int centerX = (screenW / 2) + shakeX;
        int titleY = Math.max(barH + 18, (int) (screenH * 0.34f)) + shakeY;

        if (!scene.title.isEmpty()) {
            graphics.centeredText(font, Component.literal(scene.title), centerX, titleY, accentTextColor);
        }
        if (!scene.subtitle.isEmpty()) {
            graphics.centeredText(font, Component.literal(scene.subtitle), centerX, titleY + 14, titleColor);
        }

        // 4. Bottom Typewriter Caption
        if (!scene.caption.isEmpty()) {
            long capStart = 450L;
            int visibleChars = 0;
            if (elapsed > capStart) {
                visibleChars = (int) Math.min(scene.caption.length(), (elapsed - capStart) / 38L);
            }
            if (visibleChars > 0) {
                String shown = scene.caption.substring(0, visibleChars);
                int capY = Math.max(titleY + 34, screenH - Math.max(barH, 16) - 18);
                graphics.centeredText(font, Component.literal(shown), centerX, capY, subColor);
            }
        }

        // 5. Minimal timeline progress bar at very bottom edge
        float progress = Math.min(1.0f, Math.max(0.0f, (float) elapsed / (float) scene.durationMs));
        int fillW = Math.round(screenW * progress);
        int trackColor = (Math.round(alphaFactor * 120.0f) << 24) | 0x1E293B;
        int fillColor = (fgAlpha << 24) | scene.accentRgb;
        graphics.fill(0, screenH - 2, screenW, screenH, trackColor);
        graphics.fill(0, screenH - 2, fillW, screenH, fillColor);
    }
}
