package sk.realms.economy.net;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Server → klient: banka hráča pre obrazovku pobočky. Vlastník vidí aj rezervy, úvery a žiadosti; ostatní len
 * cenník produktov a svoj účet. Klient nič nepočíta.
 *
 * @param city  tie isté čísla, aké má Mestská banka (alebo aké sú bežné)
 * @param tips  čo zmeniť, aby prišlo viac ľudí (len pre vlastníka)
 * @param stats rezervy, povinné rezervy, vklady, podiel na vkladoch mesta (bps), domácnosti klienti, hráči klienti,
 *              úvery, priestor na úvery, reputácia, pobočky, bankomaty, panika (0/1), úver CB, výsledok minulých 7 dní,
 *              výsledok tohto obdobia, upozornenia dohľadu, minimum kapitálu, dá sa vybrať, ku koľkým domácnostiam ponuka smeruje,
 *              práve písaná zmena (pole, hodnota, koľko domácností by prišlo; pole −1 = nič), domácnosti v meste,
 *              tento týždeň: úroky z pôžičiek, poplatky, úroky ľuďom a mzdy
 */
public record PlayerBankSnapshot(BlockPos pos, String bankId, String name, boolean owner, boolean active, boolean client,
                                 long balance, List<Long> products, long[] stats, List<Loan> pending, List<Loan> loans, List<Tip> tips, List<Long> city,
                                 String message, long messageAmount, boolean messageOk) implements CustomPacketPayload {
    public static final int RESERVES = 0, REQUIRED = 1, DEPOSITS = 2, SHARE = 3, HOUSEHOLDS = 4, PLAYERS = 5, LOANS = 6,
            ROOM = 7, REPUTATION = 8, BRANCHES = 9, ATMS = 10, PANIC = 11, CB_LOAN = 12, LAST_WEEK = 13, THIS_WEEK = 14,
            STRIKES = 15, FLOOR = 16, WITHDRAWABLE = 17, TARGET = 18, DRAFT_FIELD = 19, DRAFT_VALUE = 20, DRAFT_TARGET = 21, CITY_HOUSEHOLDS = 22, EARNED = 23, FEES = 24, PAID = 25, STAFF = 26, STATS = 27;

    /** Úver alebo žiadosť: firma, žiadaná suma (0 pri bežiacom úvere), dlh, týždenné tržby, týždenná splátka, deň/stupeň ťažkostí. */
    public record Loan(String firmId, String nameKey, String nameArg, long amount, long debt, long revenue, long installment, long extra) {
    }

    /** Rada: pole produktu (alebo −1 pobočka, −2 povesť), nová hodnota a koľko domácností by k banke smerovalo. */
    public record Tip(int field, long value, int clients) {
    }

    public static PlayerBankSnapshot missing(BlockPos pos, String message) {
        return new PlayerBankSnapshot(pos, "", "", false, false, false, 0, List.of(), new long[STATS], List.of(), List.of(), List.of(), List.of(), message, 0, false);
    }

    public long stat(int i) { return i < stats.length ? stats[i] : 0; }

    public long product(int i) { return i < products.size() ? products.get(i) : 0; }

    public static final Type<PlayerBankSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "player_bank_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerBankSnapshot> STREAM_CODEC = StreamCodec.of(PlayerBankSnapshot::write, PlayerBankSnapshot::read);

    private static void write(RegistryFriendlyByteBuf buf, PlayerBankSnapshot s) {
        buf.writeBlockPos(s.pos);
        buf.writeUtf(s.bankId);
        buf.writeUtf(s.name);
        buf.writeBoolean(s.owner);
        buf.writeBoolean(s.active);
        buf.writeBoolean(s.client);
        buf.writeLong(s.balance);
        buf.writeVarInt(s.products.size());
        for (long v : s.products) buf.writeVarLong(v);
        buf.writeVarInt(s.stats.length);
        for (long v : s.stats) buf.writeLong(v);
        writeLoans(buf, s.pending);
        writeLoans(buf, s.loans);
        buf.writeVarInt(s.tips.size());
        for (Tip t : s.tips) {
            buf.writeInt(t.field());
            buf.writeLong(t.value());
            buf.writeVarInt(t.clients());
        }
        buf.writeVarInt(s.city.size());
        for (long v : s.city) buf.writeLong(v);
        buf.writeUtf(s.message);
        buf.writeLong(s.messageAmount);
        buf.writeBoolean(s.messageOk);
    }

    private static void writeLoans(RegistryFriendlyByteBuf buf, List<Loan> loans) {
        buf.writeVarInt(loans.size());
        for (Loan l : loans) {
            buf.writeUtf(l.firmId());
            buf.writeUtf(l.nameKey());
            buf.writeUtf(l.nameArg());
            buf.writeVarLong(l.amount());
            buf.writeVarLong(l.debt());
            buf.writeLong(l.revenue());
            buf.writeVarLong(l.installment());
            buf.writeVarLong(l.extra());
        }
    }

    private static List<Loan> readLoans(RegistryFriendlyByteBuf buf) {
        List<Loan> out = new ArrayList<>();
        for (int i = Math.min(64, buf.readVarInt()); i > 0; i--) {
            out.add(new Loan(buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readVarLong(), buf.readVarLong(), buf.readLong(),
                    buf.readVarLong(), buf.readVarLong()));
        }
        return out;
    }

    private static PlayerBankSnapshot read(RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        String id = buf.readUtf();
        String name = buf.readUtf();
        boolean owner = buf.readBoolean();
        boolean active = buf.readBoolean();
        boolean client = buf.readBoolean();
        long balance = buf.readLong();
        List<Long> products = new ArrayList<>();
        for (int i = Math.min(32, buf.readVarInt()); i > 0; i--) products.add(buf.readVarLong());
        long[] stats = new long[Math.min(64, buf.readVarInt())];
        for (int i = 0; i < stats.length; i++) stats[i] = buf.readLong();
        List<Loan> pending = readLoans(buf);
        List<Loan> loans = readLoans(buf);
        List<Tip> tips = new ArrayList<>();
        for (int i = Math.min(8, buf.readVarInt()); i > 0; i--) tips.add(new Tip(buf.readInt(), buf.readLong(), buf.readVarInt()));
        List<Long> city = new ArrayList<>();
        for (int i = Math.min(32, buf.readVarInt()); i > 0; i--) city.add(buf.readLong());
        return new PlayerBankSnapshot(pos, id, name, owner, active, client, balance, products, stats, pending, loans, tips, city,
                buf.readUtf(), buf.readLong(), buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
