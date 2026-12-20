package net.royalsmp.companion.client.video;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.royalsmp.companion.client.updater.SilentUpdaterConfig;

import java.util.function.Consumer;

/**
 * Lightweight, zero-native-dependency animated overlay player.
 *
 * Designed specifically to be 100% crash-free on both Android ARM64 (MojoLauncher)
 * and Desktop PCs (Windows/Linux/macOS):
 * - Zero idle CPU/GPU cost when nothing is playing.
 * - Uses wall-clock timing (Util.getMillis()) for smooth frame-rate-independent motion.
 * - Ready to plug in frame-sequence/WebM decoders in v1.1 without touching networking.
 */
public final class AdaptiveOverlayPlayer {
    private static final long DEFAULT_DURATION_MS = 8_000L;
    private static final int MAX_ID_LENGTH = 48;

    private volatile boolean active = false;
    private volatile String currentId = "";
    private volatile String currentTitle = "";
    private volatile String currentSubtitle = "";
    private volatile long startTimeMs = 0L;
    private volatile long durationMs = DEFAULT_DURATION_MS;

    private final Consumer<String> onFinishedCallback;

    public AdaptiveOverlayPlayer(Consumer<String> onFinishedCallback) {
        this.onFinishedCallback = onFinishedCallback;
    }

    public boolean isActive() {
        return active;
    }

    /**
     * Triggers an overlay playback from a validated server packet.
     */
    public void play(String id, long durationMs) {
        String safeId = sanitizeId(id);
        this.currentId = safeId;
        this.durationMs = Math.max(1_500L, Math.min(durationMs, 120_000L));
        this.startTimeMs = Util.getMillis();

        // Built-in test sequences (extendable with encrypted v1.1 asset bundles)
        switch (safeId) {
            case "tutorial_intro" -> {
                this.currentTitle = "ROYAL SMP • TUTORIAL";
                this.currentSubtitle = "Companion Link Active — Adaptive Mode";
            }
            case "boss_alert" -> {
                this.currentTitle = "WARNING • BOSS SPAWN";
                this.currentSubtitle = "Prepare your squad near the arena";
            }
            default -> {
                this.currentTitle = "ROYAL SMP • OVERLAY";
                this.currentSubtitle = "Sequence: " + safeId;
            }
        }
        this.active = true;
    }

    public void stop(boolean notifyServer) {
        if (!active) {
            return;
        }
        String finishedId = this.currentId;
        this.active = false;
        this.currentId = "";
        if (notifyServer && !finishedId.isEmpty()) {
            onFinishedCallback.accept("video_done|" + finishedId);
        }
    }

    /**
     * Renders the active animated overlay using 26.1+ GuiGraphicsExtractor.
     * Returns immediately when idle so FPS impact is zero.
     */
    public void extract(GuiGraphicsExtractor graphics) {
        if (!active) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        long now = Util.getMillis();
        long elapsed = now - startTimeMs;
        if (elapsed >= durationMs) {
            stop(true);
            return;
        }

        float progress = Math.min(1.0f, Math.max(0.0f, (float) elapsed / (float) durationMs));
        float fadeIn = Math.min(1.0f, elapsed / 450.0f);
        float fadeOut = Math.min(1.0f, (durationMs - elapsed) / 450.0f);
        float alphaFactor = Math.min(fadeIn, fadeOut);
        int bgAlpha = Math.round(alphaFactor * 215.0f);
        int fgAlpha = Math.round(alphaFactor * 255.0f);

        if (fgAlpha <= 5) {
            return;
        }

        int screenW = graphics.guiWidth();
        int screenH = graphics.guiHeight();
        boolean isMobile = SilentUpdaterConfig.isMobileEnvironment();

        // Responsive sizing for both narrow mobile screens and desktop monitors
        int cardW = Math.min(screenW - 24, isMobile ? 250 : 320);
        int cardH = isMobile ? 96 : 114;
        int x = (screenW - cardW) / 2;
        int y = Math.max(16, (int) (screenH * 0.14f) - (int) ((1.0f - alphaFactor) * 14));

        // Subtle animated accent border color sweep
        int bgColor = (bgAlpha << 24) | 0x0F172A;
        int accentColor = (fgAlpha << 24) | (currentId.equals("boss_alert") ? 0xEF4444 : 0x38BDF8);
        int borderColor = (bgAlpha << 24) | 0x334155;
        int textColor = (fgAlpha << 24) | 0xF8FAFC;
        int subTextColor = (fgAlpha << 24) | 0x94A3B8;

        // Card container + accent header strip
        graphics.fill(x, y, x + cardW, y + cardH, bgColor);
        graphics.fill(x, y, x + cardW, y + 3, accentColor);
        graphics.outline(x, y, cardW, cardH, borderColor);

        // Smooth animated waveform / playback bar visual (proves live 60fps/30fps animation)
        int bars = isMobile ? 12 : 18;
        int barAreaW = cardW - 28;
        int barGap = 3;
        int barW = Math.max(2, (barAreaW - (bars - 1) * barGap) / bars);
        int barBaseY = y + cardH - 22;
        double phase = now / (isMobile ? 180.0 : 140.0);

        for (int i = 0; i < bars; i++) {
            double wave = 0.35 + 0.65 * Math.abs(Math.sin(phase + i * 0.45));
            int bh = Math.max(4, (int) (wave * 24 * alphaFactor));
            int bx = x + 14 + i * (barW + barGap);
            graphics.fill(bx, barBaseY - bh, bx + barW, barBaseY, accentColor);
        }

        // Titles & adaptive status tag
        Font font = mc.font;
        graphics.centeredText(font, Component.literal(currentTitle), screenW / 2, y + 14, textColor);
        graphics.centeredText(font, Component.literal(currentSubtitle), screenW / 2, y + 29, subTextColor);

        String modeBadge = (isMobile ? "MOBILE ARM64" : "PC DESKTOP") + " • "
                + Math.max(1, (int) Math.ceil((durationMs - elapsed) / 1000.0)) + "s";
        graphics.text(font, Component.literal(modeBadge), x + 12, y + cardH - 12, subTextColor);

        // Bottom timeline progress bar
        int barTrackY = y + cardH - 4;
        int filledW = Math.round(cardW * progress);
        graphics.fill(x, barTrackY, x + cardW, y + cardH, (bgAlpha << 24) | 0x1E293B);
        graphics.fill(x, barTrackY, x + filledW, y + cardH, accentColor);
    }

    private static String sanitizeId(String raw) {
        if (raw == null || raw.isBlank()) {
            return "tutorial_intro";
        }
        String cleaned = raw.replaceAll("[^a-zA-Z0-9_-]", "");
        if (cleaned.isEmpty()) {
            return "tutorial_intro";
        }
        return cleaned.length() > MAX_ID_LENGTH ? cleaned.substring(0, MAX_ID_LENGTH) : cleaned;
    }
}
