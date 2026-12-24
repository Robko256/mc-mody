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
                              long supply, long cash, long loans, long treasury, List<Bought> bought, Advice advice) implements CustomPacketPayload {
    /** Rozhodnutie o sadzbe: deň, sadzba po ňom a zmena cien za obdobie. */
    public record Review(long day, int rateBps, long inflationBps) {
    }

    /** Vykúpená surovina v aktuálnom období: kusy a vyplatené eurá. */
    public record Bought(String item, long units, long paid) {
    }

    /**
     * Rada guvernéra: zmena cien od posledného rozhodnutia, sadzba, ktorá z nej dnes vychádza, najlepšie sporenie
     * a najlacnejší úver v meste (meno banky je kľúč prekladu alebo meno banky hráča) a známka hráča (0 = A, −1 = neznáma).
     */
    public record Advice(long soFarBps, int expectedBps, String saveBank, int saveBps, String loanBank, int loanBps, int grade) {
        public static final Advice NONE = new Advice(0, 0, "", 0, "", 0, -1);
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
        b.writeLong(s.advice.soFarBps);
        b.writeVarInt(s.advice.expectedBps);
        b.writeUtf(s.advice.saveBank, 128);
        b.writeVarInt(s.advice.saveBps);
        b.writeUtf(s.advice.loanBank, 128);
        b.writeVarInt(s.advice.loanBps);
        b.writeInt(s.advice.grade);
    }

    private static CentralSnapshot read(RegistryFriendlyByteBuf b) {
        int id = b.readVarInt(), tab = b.readVarInt(), rate = b.readVarInt(), target = b.readInt(), next = b.readVarInt();
        List<Review> reviews = new ArrayList<>();
        for (int i = Math.min(64, b.readVarInt()); i > 0; i--) reviews.add(new Review(b.readVarLong(), b.readVarInt(), b.readLong()));
        long supply = b.readLong(), cash = b.readLong(), loans = b.readLong(), treasury = b.readLong();
        List<Bought> bought = new ArrayList<>();
        for (int i = Math.min(16, b.readVarInt()); i > 0; i--) bought.add(new Bought(b.readUtf(128), b.readVarLong(), b.readVarLong()));
        Advice advice = new Advice(b.readLong(), b.readVarInt(), b.readUtf(128), b.readVarInt(), b.readUtf(128), b.readVarInt(), b.readInt());
        return new CentralSnapshot(id, tab, rate, target, next, reviews, supply, cash, loans, treasury, bought, advice);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
