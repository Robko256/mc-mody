package sk.realms.economy.net;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Kniha centrálnej banky: sadzba, inflácia, peniaze v obehu a výkup. Klient len zobrazuje. */
public record CentralSnapshot(int containerId, int tab, int rateBps, int targetBps, int nextReview, List<Review> reviews,
                              long supply, long cash, long loans, long treasury, List<Bought> bought) implements CustomPacketPayload {
    /** Rozhodnutie o sadzbe: deň, sadzba po ňom a zmena cien za obdobie. */
    public record Review(long day, int rateBps, long inflationBps) {
    }

    /** Vykúpená surovina v aktuálnom období: kusy a vyplatené eurá. */
    public record Bought(String item, long units, long paid) {
    }

    public static final Type<CentralSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "central_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CentralSnapshot> STREAM_CODEC = StreamCodec.of(CentralSnapshot::write, CentralSnapshot::read);

    private static void write(RegistryFriendlyByteBuf b, CentralSnapshot s) {
        b.writeVarInt(s.containerId);
        b.writeVarInt(s.tab);
        b.writeVarInt(s.rateBps);
        b.writeInt(s.targetBps);
        b.writeVarInt(s.nextReview);
        b.writeVarInt(s.reviews.size());
        for (Review r : s.reviews) {
            b.writeVarLong(r.day);
            b.writeVarInt(r.rateBps);
            b.writeLong(r.inflationBps);
        }
        b.writeLong(s.supply);
        b.writeLong(s.cash);
        b.writeLong(s.loans);
        b.writeLong(s.treasury);
        b.writeVarInt(s.bought.size());
        for (Bought x : s.bought) {
            b.writeUtf(x.item, 128);
            b.writeVarLong(x.units);
            b.writeVarLong(x.paid);
        }
    }

    private static CentralSnapshot read(RegistryFriendlyByteBuf b) {
        int id = b.readVarInt(), tab = b.readVarInt(), rate = b.readVarInt(), target = b.readInt(), next = b.readVarInt();
        List<Review> reviews = new ArrayList<>();
        for (int i = Math.min(64, b.readVarInt()); i > 0; i--) reviews.add(new Review(b.readVarLong(), b.readVarInt(), b.readLong()));
        long supply = b.readLong(), cash = b.readLong(), loans = b.readLong(), treasury = b.readLong();
        List<Bought> bought = new ArrayList<>();
        for (int i = Math.min(16, b.readVarInt()); i > 0; i--) bought.add(new Bought(b.readUtf(128), b.readVarLong(), b.readVarLong()));
        return new CentralSnapshot(id, tab, rate, target, next, reviews, supply, cash, loans, treasury, bought);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
