package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.casino.CasinoState;

/** Server → klient: jedno okno kasína pre jedného hráča (JSON; po otvorení a po každej akcii). Karty súperov a krupiéra idú až po odkrytí. */
public record CasinoSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 20;

    /** {@code cards} prázdne = zakryté; {@code did} = kľúč posledného ťahu. */
    public record Seat(String name, List<Integer> cards, long in, boolean folded, String did, long sum, boolean won) { }

    /** Čo môže hráč nechať na recepcii ({@code kind} ako {@code CasinoState.Pledge}); {@code value} je za jeden kus. */
    public record Thing(int kind, String id, String name, long count, double value) { }

    public static final class View {
        public long day, balance, chips;
        public String message = "";
        public long messageAmount;
        public boolean messageOk;
        public int section, luck;
        public long min, max;
        public boolean dare, founder, founded;
        /** Prečo tu hráč hrať nemôže (kľúč); prázdne = môže. */
        public String shut = "";
        public long shutAmount;

        /** Návratnosť hry so šťastím a bez neho. */
        public int back, plain;
        public List<CasinoState.Played> played = new ArrayList<>();

        // ---- ruleta a automat; {@code round} rastie s každou hrou, aby klient vedel, že má točiť
        public int round;
        public List<Integer> spins = new ArrayList<>();
        public int number = -1;
        public long won;
        /** Ktorý automat ({@link sk.realms.economy.casino.Odds.Machine}). */
        public int machine;
        public List<Integer> reels = new ArrayList<>();
        public long pot, potGoal, potWon;

        // ---- karty
        public List<Integer> mine = new ArrayList<>(), table = new ArrayList<>();
        public int phase = -1;
        public long stake, inPot, call, raise;
        public double chance, busts;
        public List<Seat> seats = new ArrayList<>();
        public boolean over = true;
        public int kind;

        // ---- recepcia
        public List<Thing> things = new ArrayList<>();
        public List<CasinoState.Pledge> pledges = new ArrayList<>();
        public int pledgeBps, pledgeDays, loanBps;
        public long loanMax, debt, membership, memberUntil;
        public boolean takes, lends, joins;

        // ---- zakladateľ
        public @Nullable CasinoState state;
        public long till, biggest, price, account;
        public boolean building;
    }

    public static final Type<CasinoSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "casino_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CasinoSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new CasinoSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
