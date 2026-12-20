package net.royalsmp.companion.client.director;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.royalsmp.companion.client.updater.SilentUpdaterConfig;

import java.util.function.Consumer;

/**
 * Server-Gated Admin Director Screen (v1.1.0).
 *
 * SECURITY:
 * - Can ONLY be opened after the Royal SMP server sends an explicit `dir_ack`
 *   following a live server-side OP / `royalsmp.companion.admin` permission check.
 * - Cannot be used in singleplayer or on other servers.
 * - Non-admin players pressing the button receive nothing from the server.
 */
public final class DirectorScreen extends Screen {
    private final Consumer<String> actionSender;
    private String selectedScene = "boss_intro";
    private int keyframeCount = 0;

    public DirectorScreen(Consumer<String> actionSender, int existingKeyframes) {
        super(Component.literal("RoyalSMP Director"));
        this.actionSender = actionSender;
        this.keyframeCount = existingKeyframes;
    }

    @Override
    protected void init() {
        super.init();
        int centerX = this.width / 2;
        int startY = Math.max(48, (this.height / 2) - 70);
        int btnW = Math.min(180, this.width - 40);
        int gap = 24;

        this.addRenderableWidget(Button.builder(
                Component.literal("Scene: " + selectedScene),
                btn -> {
                    selectedScene = switch (selectedScene) {
                        case "boss_intro" -> "area_reveal";
                        case "area_reveal" -> "altar_awakening";
                        default -> "boss_intro";
                    };
                    btn.setMessage(Component.literal("Scene: " + selectedScene));
                }
        ).bounds(centerX - (btnW / 2), startY, btnW, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("+ Add Keyframe Here"),
                btn -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player != null) {
                        keyframeCount++;
                        String payload = String.format(
                                "dir_kf|%s|%.1f|%.1f|%.1f|%.1f|%.1f",
                                selectedScene,
                                mc.player.getX(),
                                mc.player.getY(),
                                mc.player.getZ(),
                                mc.player.getYRot(),
                                mc.player.getXRot()
                        );
                        actionSender.accept(payload);
                    }
                }
        ).bounds(centerX - (btnW / 2), startY + gap, btnW, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Set Area Trigger (8m)"),
                btn -> actionSender.accept("dir_trigger|" + selectedScene + "|8")
        ).bounds(centerX - (btnW / 2), startY + (gap * 2), btnW, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Preview Scene"),
                btn -> {
                    actionSender.accept("dir_preview|" + selectedScene);
                    this.onClose();
                }
        ).bounds(centerX - (btnW / 2), startY + (gap * 3), btnW, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Save Scene to Server"),
                btn -> actionSender.accept("dir_save|" + selectedScene)
        ).bounds(centerX - (btnW / 2), startY + (gap * 4), btnW, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Close"),
                btn -> this.onClose()
        ).bounds(centerX - (btnW / 2), startY + (gap * 5), btnW, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int panelW = Math.min(220, this.width - 20);
        int panelH = 190;
        int px = (this.width - panelW) / 2;
        int py = Math.max(24, (this.height / 2) - 96);

        graphics.fill(px, py, px + panelW, py + panelH, 0xD80F172A);
        graphics.fill(px, py, px + panelW, py + 3, 0xFF38BDF8);
        graphics.outline(px, py, panelW, panelH, 0xFF334155);

        Font font = this.font;
        graphics.centeredText(font, Component.literal("ROYAL SMP • DIRECTOR (OP ONLY)"), this.width / 2, py + 10, 0xFF38BDF8);
        String info = (SilentUpdaterConfig.isMobileEnvironment() ? "MOBILE" : "PC")
                + " • Keyframes added: " + keyframeCount;
        graphics.centeredText(font, Component.literal(info), this.width / 2, py + panelH - 14, 0xFF94A3B8);

        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
