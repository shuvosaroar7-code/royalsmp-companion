package net.royalsmp.companion.client.director;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.royalsmp.companion.client.updater.SilentUpdaterConfig;

import java.util.function.Consumer;

/**
 * Clean 2-card Quest Guide selector inspired by Vanilla Progression: Deep Freeze.
 * Lets the player pick between:
 *   [1] 2D HUD — Movable corner quest panel
 *   [2] 3D HUD — A glowing crystal Allay follows you
 *
 * Zero-trust: sends only `guide_pick|2d` or `guide_pick|3d` to the server.
 */
public final class GuideChoiceScreen extends Screen {
    private final Consumer<String> actionSender;
    private boolean chosen = false;

    public GuideChoiceScreen(Consumer<String> actionSender) {
        super(Component.literal("Choose Your Quest Guide"));
        this.actionSender = actionSender;
    }

    @Override
    protected void init() {
        boolean mobile = SilentUpdaterConfig.isMobileEnvironment();
        int cardW = mobile ? 142 : 168;
        int cardH = 44;
        int gap = 12;
        int totalW = cardW * 2 + gap;
        int startX = (this.width - totalW) / 2;
        int y = Math.max(82, (int) (this.height * 0.62f));

        addRenderableWidget(Button.builder(
                Component.literal("[1] 2D HUD — Corner Panel"),
                btn -> pick("2d")
        ).bounds(startX, y, cardW, cardH).build());

        addRenderableWidget(Button.builder(
                Component.literal("[2] 3D HUD — Crystal Guide"),
                btn -> pick("3d")
        ).bounds(startX + cardW + gap, y, cardW, cardH).build());
    }

    private void pick(String mode) {
        if (chosen) {
            return;
        }
        chosen = true;
        actionSender.accept("guide_pick|" + mode);
        if (this.minecraft != null) {
            this.minecraft.setScreen(null);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        // Soft luminous icy backdrop tint matching the White Void act
        graphics.fill(0, 0, this.width, this.height, 0xCCEFF6FF);

        int centerX = this.width / 2;
        int headerY = Math.max(36, (int) (this.height * 0.50f));
        graphics.centeredText(
                this.font,
                Component.literal("CHOOSE YOUR QUEST GUIDE"),
                centerX,
                headerY,
                0xFF0F172A
        );
        graphics.centeredText(
                this.font,
                Component.literal("Tap an option below to continue your journey"),
                centerX,
                headerY + 13,
                0xFF475569
        );

        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
