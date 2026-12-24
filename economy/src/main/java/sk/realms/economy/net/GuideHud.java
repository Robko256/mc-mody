package sk.realms.economy.net;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Server → klient: krok, ktorý má hráč práve pred sebou. Prázdna kapitola = nič neukazovať.
 * {@code finished} = kľúč kroku, ktorý hráč práve splnil (klient ho na chvíľu oslávi).
 */
public record GuideHud(String chapter, String step, int done, int all, boolean placed, BlockPos pos, boolean open, String finished) implements CustomPacketPayload {
    public static final GuideHud NONE = new GuideHud("", "", 0, 0, false, BlockPos.ZERO, false, "");
    public static final Type<GuideHud> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "guide_hud"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GuideHud> STREAM_CODEC = StreamCodec.of(
            (b, h) -> {
                b.writeUtf(h.chapter, 128);
                b.writeUtf(h.step, 64);
                b.writeVarInt(h.done);
                b.writeVarInt(h.all);
                b.writeBoolean(h.placed);
                b.writeBlockPos(h.pos);
                b.writeBoolean(h.open);
                b.writeUtf(h.finished, 200);
            },
            b -> new GuideHud(b.readUtf(128), b.readUtf(64), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readBlockPos(), b.readBoolean(), b.readUtf(200)));

    public GuideHud with(String justFinished) { return new GuideHud(chapter, step, done, all, placed, pos, open, justFinished); }

    @Override
    public Type<GuideHud> type() { return TYPE; }
}
