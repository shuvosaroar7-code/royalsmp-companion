package net.royalsmp.companion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;
import net.royalsmp.companion.RoyalCompanionMod;
import net.royalsmp.companion.client.director.DirectorScreen;
import net.royalsmp.companion.client.director.GuideChoiceScreen;
import net.royalsmp.companion.client.updater.SilentUpdaterConfig;
import net.royalsmp.companion.client.video.AdaptiveOverlayPlayer;
import net.royalsmp.companion.client.video.CutsceneScene;
import net.royalsmp.companion.client.video.QuestCardOverlay;
import net.royalsmp.companion.network.CompanionPayload;

/**
 * Client-side initializer for RoyalSMP Companion (26.1.2, v2.0.0).
 *
 * Security Guarantees:
 * - Director Editor is strictly server-gated (OP / royalsmp.companion.admin).
 * - Zero native binaries, zero Mixins — 100% MojoLauncher ARM64 & Sodium/Iris safe.
 * - Zero idle CPU/GPU cost when no cutscene or quest card is active.
 */
public final class RoyalCompanionClient implements ClientModInitializer {
    private static final Identifier HUD_ELEMENT_ID =
            Identifier.fromNamespaceAndPath(RoyalCompanionMod.MOD_ID, "overlay_player");
    private static final Identifier QUEST_HUD_ID =
            Identifier.fromNamespaceAndPath(RoyalCompanionMod.MOD_ID, "quest_card");

    private AdaptiveOverlayPlayer overlayPlayer;
    private QuestCardOverlay questCard;
    private volatile boolean serverVerifiedAdmin = false;

    @Override
    public void onInitializeClient() {
        this.overlayPlayer = new AdaptiveOverlayPlayer(this::sendActionSafe);
        this.questCard = new QuestCardOverlay();

        // 1. Register HUD elements using 26.1+ HudElementRegistry
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.MISC_OVERLAYS,
                HUD_ELEMENT_ID,
                (graphics, deltaTracker) -> overlayPlayer.extract(graphics)
        );
        HudElementRegistry.attachElementAfter(
                HUD_ELEMENT_ID,
                QUEST_HUD_ID,
                (graphics, deltaTracker) -> questCard.extract(graphics)
        );

        // 2. Tick hold-to-skip cleanly using mc.options.keyJump (no GLFW needed)
        ClientTickEvents.END_CLIENT_TICK.register(client -> overlayPlayer.tickSkip(client));

        // 3. Receive server-triggered signals safely on the client thread
        ClientPlayNetworking.registerGlobalReceiver(CompanionPayload.TYPE, (payload, context) -> {
            String message = payload.raw();
            if (message == null || message.isEmpty() || message.length() > CompanionPayload.MAX_BYTES) {
                return;
            }
            context.client().execute(() -> handleServerMessage(message, context));
        });

        // 4. Handshake when joining a server (reset admin state strictly to false first)
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            serverVerifiedAdmin = false;
            String hello = "hello|" + RoyalCompanionMod.PROTOCOL_VERSION + "|"
                    + RoyalCompanionMod.MOD_VERSION + "|"
                    + SilentUpdaterConfig.getPlatformTag() + "|"
                    + SilentUpdaterConfig.getSafeArch();
            sendActionSafe(hello);
        });

        // 5. Deterministic cleanup on disconnect
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            serverVerifiedAdmin = false;
            overlayPlayer.stop(false);
            questCard.hide();
        });

        RoyalCompanionMod.LOGGER.info("[RoyalCompanion] Client v{} initialized (platform={}, arch={})",
                RoyalCompanionMod.MOD_VERSION,
                SilentUpdaterConfig.getPlatformTag(),
                SilentUpdaterConfig.getSafeArch());
    }

    private void handleServerMessage(String message, ClientPlayNetworking.Context context) {
        String[] parts = message.split("\\|");
        if (parts.length == 0) {
            return;
        }
        String action = parts[0];

        switch (action) {
            case "welcome" -> {
                serverVerifiedAdmin = parts.length >= 3 && "1".equals(parts[2]);
                RoyalCompanionMod.LOGGER.info("[RoyalCompanion] Handshake verified (admin={}).", serverVerifiedAdmin);
            }
            case "dir_ack" -> {
                if (serverVerifiedAdmin) {
                    int kfCount = 0;
                    if (parts.length >= 2) {
                        try {
                            kfCount = Integer.parseInt(parts[1]);
                        } catch (NumberFormatException ignored) {
                            kfCount = 0;
                        }
                    }
                    context.client().setScreen(new DirectorScreen(this::sendActionSafe, kfCount));
                }
            }
            case "guide_choice" -> context.client().setScreen(new GuideChoiceScreen(this::sendActionSafe));
            case "skip_enable" -> overlayPlayer.setSkippable(parts.length >= 2 && "1".equals(parts[1]));
            case "ping" -> sendActionSafe("pong");
            case "play" -> {
                String id = parts.length >= 2 ? parts[1] : "tutorial_intro";
                long durationMs = 0L;
                if (parts.length >= 3) {
                    try {
                        durationMs = Long.parseLong(parts[2]);
                    } catch (NumberFormatException ignored) {
                        durationMs = 0L;
                    }
                }
                overlayPlayer.play(id, durationMs);
            }
            case "play_custom" -> {
                if (parts.length >= 11) {
                    try {
                        CutsceneScene scene = new CutsceneScene(
                                parts[1],
                                parts[2],
                                parts[3],
                                parts[4],
                                Long.parseLong(parts[5]),
                                Long.parseLong(parts[6]),
                                Long.parseLong(parts[7]),
                                Float.parseFloat(parts[8]),
                                "1".equals(parts[9]),
                                Integer.parseInt(parts[10], 16)
                        );
                        overlayPlayer.playScene(scene);
                    } catch (NumberFormatException ignored) {
                        overlayPlayer.play(parts[1], 8_000L);
                    }
                }
            }
            case "fade" -> {
                if (parts.length >= 4) {
                    try {
                        float peak = Float.parseFloat(parts[1]);
                        long dur = Long.parseLong(parts[2]);
                        int rgb = Integer.parseInt(parts[3], 16);
                        overlayPlayer.triggerFade(peak, dur, rgb);
                    } catch (NumberFormatException ignored) {
                        overlayPlayer.triggerFade(1.0f, 1_400L, 0xFFFFFF);
                    }
                }
            }
            case "quest" -> {
                if (parts.length >= 6) {
                    try {
                        long dur = Long.parseLong(parts[4]);
                        int rgb = Integer.parseInt(parts[5], 16);
                        questCard.show(parts[1], parts[2], parts[3], dur, rgb);
                    } catch (NumberFormatException ignored) {
                        questCard.show(parts[1], parts[2], parts[3], 10_000L, 0xF59E0B);
                    }
                }
            }
            case "quest_hide" -> questCard.hide();
            case "stop" -> overlayPlayer.stop(false);
            default -> {
                // Unknown server command: safely ignore
            }
        }
    }

    private void sendActionSafe(String message) {
        if (message == null || message.isEmpty()) {
            return;
        }
        try {
            if (ClientPlayNetworking.canSend(CompanionPayload.TYPE)) {
                ClientPlayNetworking.send(new CompanionPayload(message));
            }
        } catch (Exception ex) {
            RoyalCompanionMod.LOGGER.debug("[RoyalCompanion] Skipped send: {}", ex.getMessage());
        }
    }
}
