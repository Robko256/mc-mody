package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: karta človeka (JSON). Čo hráč nemôže vedieť, server vôbec nepošle. */
public record PersonSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 16;

    /** {@code level} v %; {@code cause} kľúč spomienky a {@code who} jej meno; {@code days} = dokedy ju drží moc (0 = prirodzená, −1 = až do zrušenia). */
    public record Feeling(String emotion, int level, String cause, String who, String about, int days) { }

    public record Trait(String trait, int percent) { }

    public record Memory(String key, String who, long ago, boolean good) { }

    /** Vzťah k inému človeku. */
    public record Tie(String who, int trust, int affection) { }

    /** Jedna možnosť: {@code label} smie mať v texte sumu ({@code sum}), {@code effect} je jedna veta, čo sa stane. */
    public record Choice(int id, String label, String effect, long sum, boolean open) { }

    /** Čo treba s človekom práve vybaviť (svedok, stráž, okradnutý). {@code mark} = značka nad jeho hlavou, {@code text} = kľúč vety s parametrami. */
    public record Plea(String title, String text, List<String> args, String hint, int mark, List<Choice> choices) { }

    /** Krok príbehu: veta ({@code Say}) a pred koľkými dňami. */
    public record Step(String text, long ago) { }

    /** Vlastný život: o čo sa práve usiluje ({@code goal}, {@code percent}), ďalšie vety o ňom a čo zažil, najnovšie prvé. */
    public record Story(String goal, int percent, List<String> notes, List<Step> steps) { }

    public static final class View {
        /** {@code null} = jeho mod príbehy nevedie. */
        public Story story;
        /** {@code null} = obyčajný rozhovor. */
        public Plea plea;
        public String id = "", name = "";
        public boolean female, talked, inside;
        /** Vek v rokoch a vek tela (dlhoveký druh starne pomalšie). */
        public int age, body, wealth, standing;
        public List<String> roles = new ArrayList<>(), places = new ArrayList<>();
        public List<Trait> traits = new ArrayList<>();
        public List<Feeling> feelings = new ArrayList<>();
        /** Kľúč túžby (len kto vidí dovnútra). */
        public String wish = "";
        public List<Memory> memories = new ArrayList<>();
        public List<Tie> ties = new ArrayList<>();
        /** Vzťah k hráčovi, ktorý sa pozerá. */
        public int trust, affection;
        /** Čo práve povedal (kľúč prekladu), prázdne = nič. */
        public String say = "";
        /** Hráč riadi jeho prácu a bývanie (obyvateľ vlastnej osady). */
        public boolean book;
        /** Hráč ho môže osloviť. */
        public boolean near;
    }

    public static final Type<PersonSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "person_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PersonSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new PersonSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<PersonSnapshot> type() { return TYPE; }
}
