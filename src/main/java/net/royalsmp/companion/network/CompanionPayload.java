package net.royalsmp.companion.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.royalsmp.companion.RoyalCompanionMod;

import java.nio.charset.StandardCharsets;

/**
 * Zero-trust custom payload carrying a raw bounded UTF-8 string.
 *
 * Using raw UTF-8 bytes (no writeUTF 2-byte prefix, no VarInt prefix) ensures
 * exact byte-for-byte parity with Paper's player.sendPluginMessage(plugin, channel, byte[]).
 */
public record CompanionPayload(String raw) implements CustomPacketPayload {
    public static final int MAX_BYTES = 4096;

    public static final CustomPacketPayload.Type<CompanionPayload> TYPE =
            new CustomPacketPayload.Type<>(RoyalCompanionMod.CHANNEL_ID);

    public static final StreamCodec<FriendlyByteBuf, CompanionPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                String safe = payload.raw() == null ? "" : payload.raw();
                byte[] bytes = safe.getBytes(StandardCharsets.UTF_8);
                if (bytes.length > MAX_BYTES) {
                    throw new IllegalArgumentException(
                            "CompanionPayload exceeds max size of " + MAX_BYTES + " bytes (got " + bytes.length + ")"
                    );
                }
                buf.writeBytes(bytes);
            },
            buf -> {
                int len = buf.readableBytes();
                if (len < 0 || len > MAX_BYTES) {
                    // Drain safely to prevent Netty decoder leaks / crashes
                    buf.skipBytes(Math.max(0, len));
                    return new CompanionPayload("");
                }
                byte[] bytes = new byte[len];
                buf.readBytes(bytes);
                return new CompanionPayload(new String(bytes, StandardCharsets.UTF_8));
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
