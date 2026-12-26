package sk.realms.governance.net;

import com.google.gson.ExclusionStrategy;
import com.google.gson.FieldAttributes;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.governance.RealmsGovernance;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Suit;
import sk.realms.governance.menu.GovMenu;

/** Správy medzi oknom štátu a serverom. Klient posiela len želania; o všetkom rozhodne server. */
public final class GovNetwork {
    /** Klient nedostane hlasy ostatných hráčov ani staré ústavy, ktoré okno neukazuje. */
    public static final Gson GSON = new GsonBuilder().setExclusionStrategies(new ExclusionStrategy() {
        @Override
        public boolean shouldSkipField(FieldAttributes f) {
            Class<?> in = f.getDeclaringClass();
            // Tajné obchody, zásahy do volieb, kúpené hlasy, kúpený sudca, sprisahania, podsvetie a tajná služba ostanú na serveri.
            return in == State.class && Set.of("citizens", "past", "populations", "profits", "deals", "acts", "plots", "gangs", "agency").contains(f.getName()) || in == Motion.class && (f.getName().equals("bought") || f.getName().equals("sway")) || in == Suit.class && f.getName().equals("lean");
        }

        @Override
        public boolean shouldSkipClass(Class<?> c) { return false; }
    }).create();
    private static final int MAX_VIEW = 1 << 18, MAX_TEXT = 2048;

    public enum Action { FOUND, RENAME, FLAG, AMEND, CHANCELLOR, JUDGE, WITHDRAW, FORCE,
        /** G2: občania, strany, voľby, zákony a vláda. */
        CITIZEN, PARTY, JOIN, LEAVE, PROGRAM, CAMPAIGN, VOTE, VOTE_HEAD, LAW, LINE, CONFIDENCE, COALITION, CALL,
        /** G3: dane, rozpočet, súd a Political Imperator. */
        TAX, BUDGET, GRANT, DEPOSIT, SUE, ANSWER, PARDON, CHEAT, MINT,
        /** G4: lobing, úplatky, štátne peniaze a vyšetrovanie. */
        LOBBY, BRIBE, BRIBE_JUDGE, CONTRACT, SKIM, COVER, CONFESS, PROBE,
        /** G5: zmluvy, clá, spolok a majetok štátu. */
        TREATY, DUTY, EMBARGO, LEAGUE, GIFT, SHARES, SEIZE, TRUST, BOND,
        /** G6: krízy, prevraty, tajná služba, podsvetie a rody. */
        ACCEPT, TALK, APPEASE, CRUSH, RALLY, LAUNCH, ARREST, AGENCY, MISSION, RAID, PATRON, TITLE, HOUSE, FEAST, WED, HAND_OVER,
        /** G7: územie, provincie, vojsko a vojna. */
        CLAIM, PROVINCE, ASSIGN, RULE, GOVERNOR, RECRUIT, MARCH, DISBAND, WAR, PEACE, ANSWER_PEACE,
        /** Otvorí iné okno štátu; číslo je poradie v {@link sk.realms.governance.menu.Window}. */
        SWITCH,
        /** Stavebný plán Štátneho domu a jeho zbúranie. */
        SEAT, RAZE_SEAT }

    private GovNetwork() {
    }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsGovernance.MODID, "snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Request(int containerId, int action, int number, String text) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsGovernance.MODID, "request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId).writeVarInt(r.action).writeVarInt(r.number).writeUtf(r.text, MAX_TEXT),
                b -> new Request(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(MAX_TEXT)));

        public static Request of(int containerId, Action action, int number, String text) { return new Request(containerId, action.ordinal(), number, text); }

        public GovView.@Nullable Draft draft() {
            try {
                return GSON.fromJson(text, GovView.Draft.class);
            } catch (JsonParseException bad) {
                return null;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof GovMenu menu && menu.containerId == payload.containerId()) menu.setView(GSON.fromJson(payload.json(), GovView.class));
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer sp && sp.containerMenu instanceof GovMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, payload);
        });
    }
}
