package net.royalsmp.companion;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.resources.Identifier;
import net.royalsmp.companion.network.CompanionPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared entrypoint for RoyalSMP Companion (Minecraft 26.1.2, v2.0.0).
 * Registers the zero-trust custom payload channel for both directions.
 */
public final class RoyalCompanionMod implements ModInitializer {
    public static final String MOD_ID = "royalsmp_companion";
    public static final String PROTOCOL_VERSION = "1";
    public static final String MOD_VERSION = "2.0.0";

    /**
     * Must match the exact channel name in CompanionBridge.kite.kts.
     */
    public static final Identifier CHANNEL_ID = Identifier.fromNamespaceAndPath("royalsmp", "companion");
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(CompanionPayload.TYPE, CompanionPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CompanionPayload.TYPE, CompanionPayload.CODEC);
        LOGGER.info("[RoyalCompanion] Registered channel {} (protocol v{}, mod v{})",
                CHANNEL_ID, PROTOCOL_VERSION, MOD_VERSION);
    }
}
