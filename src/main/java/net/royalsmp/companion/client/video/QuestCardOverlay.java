package net.royalsmp.companion.client.video;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.royalsmp.companion.client.updater.SilentUpdaterConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight, zero-native Quest Card HUD inspired by Vanilla Progression.
 * Shows chapter, quest title, and up to 3 concise objectives with smooth slide-in/out.
 * Zero idle CPU/GPU cost when hidden.
 */
public final class QuestCardOverlay {
    private volatile boolean visible = false;
    private volatile String chapter = "";
    private volatile String title = "";
    private volatile List<String> objectives = List.of();
    private volatile int accentRgb = 0xF59E0B;
    private volatile long startMs = 0L;
    private volatile long durationMs = 10_000L;

    public void show(String chapter, String title, String objectivesJoined, long durationMs, int accentRgb) {
        this.chapter = CutsceneScene.sanitizeText(chapter, 40).toUpperCase();
        this.title = CutsceneScene.sanitizeText(title, 48);
        List<String> parsed = new ArrayList<>();
        if (objectivesJoined != null && !objectivesJoined.isBlank()) {
            String[] split = objectivesJoined.split(";");
            for (String s : split) {
                String clean = CutsceneScene.sanitizeText(s, 52);
                if (!clean.isEmpty()) {
                    parsed.add(clean);
                }
                if (parsed.size() >= 3) {
                    break;
                }
            }
        }
        this.objectives = List.copyOf(parsed);
        this.durationMs = Math.max(2_500L, Math.min(durationMs, 60_000L));
        this.accentRgb = accentRgb & 0xFFFFFF;
        this.startMs = Util.getMillis();
        this.visible = true;
    }

    public void hide() {
        this.visible = false;
    }

    public void extract(GuiGraphicsExtractor graphics) {
        if (!visible) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        long elapsed = Util.getMillis() - startMs;
        if (elapsed >= durationMs) {
            visible = false;
            return;
        }

        float fadeIn = Math.min(1.0f, elapsed / 450.0f);
        float fadeOut = Math.min(1.0f, (durationMs - elapsed) / 600.0f);
        float alpha = Math.min(fadeIn, fadeOut);
        int fgAlpha = Math.round(alpha * 255.0f);
        if (fgAlpha <= 6) {
            return;
        }

        Font font = mc.font;
        boolean isMobile = SilentUpdaterConfig.isMobileEnvironment();
        int screenW = graphics.guiWidth();

        int maxTextW = Math.max(font.width(chapter), font.width(title));
        for (String obj : objectives) {
            maxTextW = Math.max(maxTextW, font.width("• " + obj));
        }
        int padX = 10;
        int padY = 8;
        int cardW = Math.min(Math.max(150, maxTextW + padX * 2 + 6), Math.max(160, screenW - 24));
        int lineH = 11;
        int cardH = padY * 2 + 24 + (objectives.size() * lineH);

        // Slide smoothly in from the right edge
        float ease = 1.0f - (float) Math.pow(1.0f - fadeIn, 3.0);
        int margin = isMobile ? 8 : 14;
        int targetX = screenW - cardW - margin;
        int x = targetX + Math.round((1.0f - ease) * 32.0f);
        int y = isMobile ? 22 : 30;

        int bg = (Math.round(alpha * 200.0f) << 24) | 0x0F172A;
        int border = (Math.round(alpha * 190.0f) << 24) | accentRgb;
        int chapterColor = (fgAlpha << 24) | accentRgb;
        int titleColor = (fgAlpha << 24) | 0xF8FAFC;
        int objColor = (fgAlpha << 24) | 0xCBD5E1;

        // Card background + left accent bar + top hairline
        graphics.fill(x, y, x + cardW, y + cardH, bg);
        graphics.fill(x, y, x + 3, y + cardH, border);
        graphics.fill(x, y, x + cardW, y + 1, border);

        int textX = x + padX + 2;
        int curY = y + padY;
        if (!chapter.isEmpty()) {
            graphics.text(font, Component.literal(chapter), textX, curY, chapterColor);
        }
        curY += 10;
        if (!title.isEmpty()) {
            graphics.text(font, Component.literal(title), textX, curY, titleColor);
        }
        curY += 13;
        for (String obj : objectives) {
            graphics.text(font, Component.literal("• " + obj), textX, curY, objColor);
            curY += lineH;
        }

        // Bottom timer bar
        float progress = 1.0f - Math.min(1.0f, Math.max(0.0f, (float) elapsed / (float) durationMs));
        int fillW = Math.round(cardW * progress);
        graphics.fill(x, y + cardH - 2, x + fillW, y + cardH, border);
    }
}
