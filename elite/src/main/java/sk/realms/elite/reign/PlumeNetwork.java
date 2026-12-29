package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Reign;
import sk.realms.elite.world.EliteService;

/** Koleso mocí, stav na obrazovke a obrazy mocí. Klient posiela len želania. */
public final class PlumeNetwork {
    /** Obrazy: otvor koleso sentimonštier alebo citov, kĺzanie, pávie koleso, maska na tvári (mora, páv), kľaknutie, lusknutie, zásah do kupoly, žiara v očiach toho, v kom Argos je, reč hlavy nad mestom, cit, ktorý akuma na človeku cíti, premena hostiteľa na akumu ({@code ticks} = telo, z ktorého vyrastie). */
    public static final int CHOOSE = 0, WHISPER_WHEEL = 1, GLIDE = 2, WHEEL = 3, MASK = 4, MASK_BLUE = 5, KNEEL = 6, SNAP_FX = 7, HIT = 8, GAZE = 9, GAZE_BLUE = 10, TALK = 11, SCENT = 12, HOST = 13, VANISH = 14, GROW = 15, RETURN = 16;
    /** Želania: použi moc (1 = hlbšia podoba), vyber moc, vyvolaj sentimonštrum, sekni palicou, otvor okno, pošepkaj cit, zmeň sa, luskni, kĺž, ďalšie oči. */
    public static final int USE = 0, SELECT = 1, SUMMON = 2, SLASH = 3, OPEN = 4, WHISPER = 5, BECOME = 6, SNAP = 7, GLIDING = 8, EYES = 9, AUTHORITY = 10, DOOM = 11, DIRECT = 12, BLADES = 13, BURST = 14, LEAP = 15, SPEED = 16;
    public static Consumer<Hud> onHud = h -> { };
    public static Consumer<Fx> onFx = f -> { };
    public static Consumer<Morph> onMorph = m -> { };
    public static Consumer<Head> onHead = h -> { };
    public static Consumer<Seen> onSeen = s -> { };
    public static Consumer<Glimpse> onGlimpse = g -> { };
    public static Consumer<Hints> onHints = h -> { };

    private PlumeNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** {@code selected} −1 = hráč Argosom nie je; čakania sú najprv základné, potom hlbšie podoby mocí v sekundách; {@code pulled} = 1 + vytiahnutý cit; {@code mode} = kde práve je (core/Reign.Away), −1 = vo svojom tele. */
    public record Hud(int selected, List<Integer> waits, int moths, int sleepers, int pulled, int mode) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("plume_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.of((b, h) -> {
            b.writeVarInt(h.selected + 1);
            b.writeCollection(h.waits, (x, w) -> x.writeVarInt(w));
            b.writeVarInt(h.moths).writeVarInt(h.sleepers).writeVarInt(h.pulled).writeVarInt(h.mode + 1);
        }, b -> new Hud(b.readVarInt() - 1, b.readCollection(ArrayList::new, x -> x.readVarInt()), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt() - 1));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Fx(int kind, int entity, int ticks) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(id("plume_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.of((b, f) -> b.writeVarInt(f.kind).writeVarInt(f.entity).writeVarInt(f.ticks), b -> new Fx(b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Request(int action, int number) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("plume_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of((b, r) -> b.writeVarInt(r.action).writeVarInt(r.number), b -> new Request(b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Podoba, v ktorej Argos práve je ({@link Shape}); prázdny druh = je zase sebou. */
    public record Morph(java.util.UUID who, String kind, byte[] data, String name, boolean moves) implements CustomPacketPayload {
        public static final Type<Morph> TYPE = new Type<>(id("morph"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Morph> CODEC = StreamCodec.of((b, m) -> b.writeUUID(m.who).writeUtf(m.kind).writeByteArray(m.data).writeUtf(m.name).writeBoolean(m.moves), b -> new Morph(b.readUUID(), b.readUtf(), b.readByteArray(), b.readUtf(), b.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Hlava z môr nad mestom. */
    public record Head(double x, double y, double z, float yaw, int ticks) implements CustomPacketPayload {
        public static final Type<Head> TYPE = new Type<>(id("head"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Head> CODEC = StreamCodec.of((b, h) -> b.writeDouble(h.x).writeDouble(h.y).writeDouble(h.z).writeFloat(h.yaw).writeInt(h.ticks), b -> new Head(b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Čo Argos videl, na výber na kolese. */
    public record Seen(List<String> kinds, List<String> names) implements CustomPacketPayload {
        public static final Type<Seen> TYPE = new Type<>(id("seen"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Seen> CODEC = StreamCodec.of((b, s) -> {
            b.writeCollection(s.kinds, (x, t) -> x.writeUtf(t));
            b.writeCollection(s.names, (x, t) -> x.writeUtf(t));
        }, b -> new Seen(b.readCollection(ArrayList::new, x -> x.readUtf()), b.readCollection(ArrayList::new, x -> x.readUtf())));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Výjav z 3D modelov ({@link Act}): kŕdeľ (dx = šírka, dy = výška nad zemou), vlna (dx = polomer), let a reťaz (smer do cieľa), páví vejár (smer, nulový = do kruhu), výjav na mieste (natočenie, mierka, náklon), vytrhnutý blok ({@code act} = číslo stavu bloku; smer do papule, alebo smer odhodenia pri {@code count} 1). */
    public record Glimpse(int kind, double x, double y, double z, float dx, float dy, float dz, int act, int count) implements CustomPacketPayload {
        public static final int BURST = 0, RING = 1, FLY = 2, FAN = 3, CHAIN = 4, PLAY = 5, BLOCK = 6;
        public static final Type<Glimpse> TYPE = new Type<>(id("glimpse"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Glimpse> CODEC = StreamCodec.of((b, g) -> b.writeByte(g.kind).writeDouble(g.x).writeDouble(g.y).writeDouble(g.z).writeFloat(g.dx).writeFloat(g.dy).writeFloat(g.dz).writeVarInt(g.act).writeByte(g.count), b -> new Glimpse(b.readByte(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readByte()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Čo práve teraz spraví lusknutie a čo zánik, a na koho ({@code by} = kto to spraví); prázdny kľúč = nič. {@code held} = koľkých by pustilo lusknutie v zakrádaní, {@code hold} = čo spraví podržanie. */
    public record Hints(String snap, String by, String on, String doom, String doomed, int blows, boolean fast, int held, String hold) implements CustomPacketPayload {
        public static final Type<Hints> TYPE = new Type<>(id("hints"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hints> CODEC = StreamCodec.of((b, h) -> b.writeUtf(h.snap).writeUtf(h.by).writeUtf(h.on).writeUtf(h.doom).writeUtf(h.doomed).writeByte(h.blows).writeBoolean(h.fast).writeVarInt(h.held).writeUtf(h.hold), b -> new Hints(b.readUtf(), b.readUtf(), b.readUtf(), b.readUtf(), b.readUtf(), b.readByte(), b.readBoolean(), b.readVarInt(), b.readUtf()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Pohyb tela, ktoré Argos vedie: smer pohľadu a stlačené klávesy (vpred, vzad, vľavo, vpravo, skok, šprint, úder). */
    public record Steer(float yaw, float pitch, int keys) implements CustomPacketPayload {
        public static final Type<Steer> TYPE = new Type<>(id("steer"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Steer> CODEC = StreamCodec.of((b, s) -> b.writeFloat(s.yaw).writeFloat(s.pitch).writeVarInt(s.keys), b -> new Steer(b.readFloat(), b.readFloat(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void around(ServerPlayer sp, CustomPacketPayload payload) { sk.realms.elite.net.EliteNetwork.around(sp, payload); }

    public static void near(net.minecraft.world.entity.Entity at, CustomPacketPayload payload) { sk.realms.elite.net.EliteNetwork.near(at, payload); }

    public static void send(ServerPlayer sp, CustomPacketPayload payload) { if (sp.connection != null && sp.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(sp, payload); }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Hud.TYPE, Hud.CODEC, (p, c) -> onHud.accept(p));
        registrar.playToClient(Fx.TYPE, Fx.CODEC, (p, c) -> onFx.accept(p));
        registrar.playToClient(Morph.TYPE, Morph.CODEC, (p, c) -> onMorph.accept(p));
        registrar.playToClient(Head.TYPE, Head.CODEC, (p, c) -> onHead.accept(p));
        registrar.playToClient(Seen.TYPE, Seen.CODEC, (p, c) -> onSeen.accept(p));
        registrar.playToClient(Glimpse.TYPE, Glimpse.CODEC, (p, c) -> onGlimpse.accept(p));
        registrar.playToClient(Hints.TYPE, Hints.CODEC, (p, c) -> onHints.accept(p));
        registrar.playToServer(Steer.TYPE, Steer.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer sp && EliteService.acting(sp)) Eyes.steer(sp, p.yaw(), p.pitch(), p.keys());
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            if (!(c.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!EliteService.acting(sp)) {
                // Kto má v batohu predmet s pierkom, vie lusknúť tiež.
                if (p.action() == SNAP && !EliteService.founder(sp)) Sentis.snap(sp, p.number());
                return;
            }
            if (sk.realms.elite.supreme.SupremeService.blocks(sp, p.action(), p.number())) return;
            switch (p.action()) {
                case USE -> Mights.press(sp, p.number() != 0);
                case SELECT -> Plumes.select(sp, p.number());
                case SUMMON -> Plumes.say(sp, Plumes.summon(sp, p.number()));
                case SLASH -> Plumes.slash(sp);
                case OPEN -> ReignMenu.open(sp);
                case WHISPER -> Plumes.say(sp, Mights.whisper(sp, p.number()));
                case BECOME -> Plumes.say(sp, Mights.become(sp, p.number()));
                case SNAP -> Mights.snap(sp, p.number());
                case DOOM -> {
                    if (p.number() == 1) Mights.enter(sp);
                    else Mights.doom(sp);
                }
                case BLADES -> Prowess.blades(sp);
                case BURST -> Prowess.burst(sp);
                case LEAP -> Prowess.leap(sp);
                case SPEED -> Prowess.speed(sp);
                case DIRECT -> Mights.direct(sp, p.number());
                case GLIDING -> Flight.glide(sp, p.number() != 0);
                case EYES -> {
                    if (Possession.mode(sp) == Reign.WATCH) Plumes.say(sp, Eyes.argus(sp, p.number() == 0 ? -1 : 1));
                }
                case AUTHORITY -> Plumes.say(sp, Mights.authority(sp));
                default -> { }
            }
        });
    }
}
