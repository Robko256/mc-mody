package sk.realms.economy.net;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Sprievodca: kapitoly, ich kroky a čo z toho hráč už splnil. Klient len zobrazuje. */
public record GuideSnapshot(int containerId, long balance, List<Chapter> chapters) implements CustomPacketPayload {
    /** @param state {@code Guide.INFO}, {@code TODO} alebo {@code DONE} */
    public record Step(String key, int state) {
    }

    public record Chapter(String key, List<Step> steps) {
    }

    public static final Type<GuideSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "guide_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GuideSnapshot> STREAM_CODEC = StreamCodec.of(GuideSnapshot::write, GuideSnapshot::read);

    private static void write(RegistryFriendlyByteBuf b, GuideSnapshot s) {
        b.writeVarInt(s.containerId);
        b.writeVarLong(Math.max(0, s.balance));
        b.writeVarInt(s.chapters.size());
        for (Chapter c : s.chapters) {
            b.writeUtf(c.key, 128);
            b.writeVarInt(c.steps.size());
            for (Step x : c.steps) {
                b.writeUtf(x.key, 64);
                b.writeVarInt(x.state);
            }
        }
    }

    private static GuideSnapshot read(RegistryFriendlyByteBuf b) {
        int id = b.readVarInt();
        long balance = b.readVarLong();
        List<Chapter> chapters = new ArrayList<>();
        for (int i = Math.min(16, b.readVarInt()); i > 0; i--) {
            String key = b.readUtf(128);
            List<Step> steps = new ArrayList<>();
            for (int k = Math.min(32, b.readVarInt()); k > 0; k--) steps.add(new Step(b.readUtf(64), b.readVarInt()));
            chapters.add(new Chapter(key, steps));
        }
        return new GuideSnapshot(id, balance, chapters);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
