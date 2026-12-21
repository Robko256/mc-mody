package sk.realms.civilization.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.core.Settlement;

/** Klient → server: nové meno osady (server overí vlastníka a meno očistí). */
public record RenameRequest(int containerId, String name) implements CustomPacketPayload {
    public static final Type<RenameRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "rename"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RenameRequest> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RenameRequest::containerId,
            ByteBufCodecs.stringUtf8(Settlement.MAX_NAME * 4), RenameRequest::name,
            RenameRequest::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
