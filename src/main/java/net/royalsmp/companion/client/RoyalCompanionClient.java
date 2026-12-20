package net.royalsmp.companion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;
import net.royalsmp.companion.RoyalCompanionMod;
import net.royalsmp.companion.client.updater.SilentUpdaterConfig;
import net.royalsmp.companion.client.video.AdaptiveOverlayPlayer;
import net.royalsmp.companion.network.CompanionPayload;

/**
 * Client-side initializer for RoyalSMP Companion (26.1.2).
 *
 * Guarantees:
 * - Zero idle tick/CPU cost when no overlay is active.
 * - No conflict with Sodium, Iris, or other client mods (no invasive chunk/entity Mixins).
 * - Automatic cleanup on server disconnect (prevents stuck audio/overlays on other servers).
 */
public final class RoyalCompanionClient implements ClientModInitializer {
    private static final Identifier HUD_ELEMENT_ID =
            Identifier.fromNamespaceAndPath(RoyalCompanionMod.MOD_ID, "overlay_player");

    private AdaptiveOverlayPlayer overlayPlayer;

    @Override
    public void onInitializeClient() {
        this.overlayPlayer = new AdaptiveOverlayPlayer(this::sendActionSafe);

        // 1. Register HUD element using 26.1+ HudElementRegistry (replaces removed HudRenderCallback)
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.MISC_OVERLAYS,
                HUD_ELEMENT_ID,
                (graphics, deltaTracker) -> overlayPlayer.extract(graphics)
        );

        // 2. Receive server-triggered signals safely on the client thread
        ClientPlayNetworking.registerGlobalReceiver(CompanionPayload.TYPE, (payload, context) -> {
            String message = payload.raw();
            if (message == null || message.isEmpty() || message.length() > CompanionPayload.MAX_BYTES) {
                return;
            }
            context.client().execute(() -> handleServerMessage(message));
        });

        // 3. Handshake when joining a server (only servers listening on royalsmp:companion respond)
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            String hello = "hello|" + RoyalCompanionMod.PROTOCOL_VERSION + "|"
                    + RoyalCompanionMod.MOD_VERSION + "|"
                    + SilentUpdaterConfig.getPlatformTag() + "|"
                    + SilentUpdaterConfig.getSafeArch();
            sendActionSafe(hello);
        });

        // 4. Deterministic cleanup when leaving a server
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            overlayPlayer.stop(false);
        });

        RoyalCompanionMod.LOGGER.info("[RoyalCompanion] Client initialized (platform={}, arch={})",
                SilentUpdaterConfig.getPlatformTag(), SilentUpdaterConfig.getSafeArch());
    }

    private void handleServerMessage(String message) {
        String[] parts = message.split("\\|");
        if (parts.length == 0) {
            return;
        }
        String action = parts[0];

        switch (action) {
            case "welcome" -> {
                RoyalCompanionMod.LOGGER.info("[RoyalCompanion] Verified handshake with Royal SMP server.");
            }
            case "ping" -> {
                sendActionSafe("pong");
            }
            case "play" -> {
                String id = parts.length >= 2 ? parts[1] : "tutorial_intro";
                long durationMs = 8_000L;
                if (parts.length >= 3) {
                    try {
                        durationMs = Long.parseLong(parts[2]);
                    } catch (NumberFormatException ignored) {
                        durationMs = 8_000L;
                    }
                }
                overlayPlayer.play(id, durationMs);
            }
            case "stop" -> {
                overlayPlayer.stop(false);
            }
            default -> {
                // Unknown server command: safely ignore (zero crash risk)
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
            RoyalCompanionMod.LOGGER.debug("[RoyalCompanion] Skipped send (channel unavailable): {}", ex.getMessage());
        }
    }
}
