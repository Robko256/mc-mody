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
import sk.realms.elite.world.EliteService;

/** Koleso mocí, stav na obrazovke a obrazy mocí. Klient posiela len želania. */
public final class PlumeNetwork {
    /** Obrazy: otvor koleso pätnástich, sto očí na plášti, červené nebo. */
    public static final int CHOOSE = 0, EYES = 1, NIGHT = 2;
    /** Želania: použi moc, vyber moc, vyvolaj sentimonštrum, sekni palicou, otvor okno. */
    public static final int USE = 0, SELECT = 1, SUMMON = 2, SLASH = 3, OPEN = 4;
    public static Consumer<Hud> onHud = h -> { };
    public static Consumer<Fx> onFx = f -> { };

    private PlumeNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** {@code selected} −1 = hráč zakladateľom nie je; čakanie kladné v sekundách, záporné v herných dňoch. */
    public record Hud(int selected, List<Integer> waits, int feathers, int peacocks, int moths, int cocoons) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("plume_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.of((b, h) -> {
            b.writeVarInt(h.selected + 1);
            b.writeCollection(h.waits, (x, w) -> x.writeInt(w));
            b.writeVarInt(h.feathers).writeVarInt(h.peacocks).writeVarInt(h.moths).writeVarInt(h.cocoons);
        }, b -> new Hud(b.readVarInt() - 1, b.readCollection(ArrayList::new, x -> x.readInt()), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()));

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

    public static void send(ServerPlayer sp, CustomPacketPayload payload) { if (sp.connection != null && sp.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(sp, payload); }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Hud.TYPE, Hud.CODEC, (p, c) -> onHud.accept(p));
        registrar.playToClient(Fx.TYPE, Fx.CODEC, (p, c) -> onFx.accept(p));
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            if (!(c.player() instanceof ServerPlayer sp) || !sp.isAlive() || !EliteService.acting(sp)) return;
            switch (p.action()) {
                case USE -> Plumes.use(sp, p.number() != 0);
                case SELECT -> Plumes.select(sp, p.number());
                case SUMMON -> Plumes.say(sp, Plumes.summon(sp, p.number()));
                case SLASH -> Plumes.slash(sp);
                case OPEN -> ReignMenu.open(sp);
                default -> { }
            }
        });
    }
}
