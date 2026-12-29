package sk.realms.elite.supreme;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import sk.realms.elite.RealmsElite;

/** Správy Supreme. Chodia len zakladateľovi; nikto iný sa o ňom z hry nedozvie. */
public final class SupremeNetwork {
    public static final int NOWHERE = 0, FAR = 1, NEAR = 2, CALLING = 3;
    public static Consumer<Sight> onSight = s -> { };
    public static Consumer<Line> onLine = l -> { };
    public static IntConsumer onScene = s -> { };

    private SupremeNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** Kľúč a jeho slová; slovo s mriežkou je tiež kľúč (s menom za zvislou čiarou). */
    public static Component text(List<String> words) {
        if (words.isEmpty()) return Component.empty();
        Object[] args = words.stream().skip(1).map(SupremeNetwork::word).toArray();
        return Component.translatable("realms_elite." + words.getFirst(), args);
    }

    public static Component word(String s) {
        if (!s.startsWith("#")) return Component.literal(s);
        String[] p = s.substring(1).split("\\|", 2);
        return Component.translatable(p[0].startsWith("realms_") ? p[0] : "realms_elite." + p[0], p.length > 1 ? new Object[] {p[1]} : new Object[0]);
    }

    /** Kde na Dvore Supreme je, čo zo schopností spí a akú má náladu ({@link sk.realms.elite.core.Supreme#mood}). */
    public record Sight(int where, int asleep, int mood) implements CustomPacketPayload {
        public static final Type<Sight> TYPE = new Type<>(SupremeNetwork.id("supreme_sight"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sight> CODEC = StreamCodec.of((b, s) -> b.writeByte(s.where).writeByte(s.asleep).writeByte(s.mood), b -> new Sight(b.readByte(), b.readByte(), b.readByte()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Veta dole na obrazovke; {@code entity} je cudzinec, ktorého ústami hovorí (−1 = on sám). */
    public record Line(List<String> words, int ticks, int entity) implements CustomPacketPayload {
        public static final Type<Line> TYPE = new Type<>(SupremeNetwork.id("supreme_line"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Line> CODEC = StreamCodec.of((b, l) -> {
            b.writeCollection(l.words, (x, w) -> x.writeUtf(w));
            b.writeVarInt(l.ticks).writeVarInt(l.entity + 1);
        }, b -> new Line(b.readCollection(ArrayList::new, x -> x.readUtf()), b.readVarInt(), b.readVarInt() - 1));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Záber úvodnej scény ({@link Prologue}); 0 = koniec. */
    public record Scene(int shot) implements CustomPacketPayload {
        public static final Type<Scene> TYPE = new Type<>(SupremeNetwork.id("supreme_scene"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Scene> CODEC = StreamCodec.of((b, s) -> b.writeByte(s.shot), b -> new Scene(b.readByte()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Hráč chce úvodnú scénu preskočiť. */
    public record Skip() implements CustomPacketPayload {
        public static final Type<Skip> TYPE = new Type<>(SupremeNetwork.id("supreme_skip"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Skip> CODEC = StreamCodec.unit(new Skip());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void send(ServerPlayer sp, CustomPacketPayload payload) { if (sp.connection != null && sp.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(sp, payload); }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToClient(Sight.TYPE, Sight.CODEC, (p, c) -> onSight.accept(p));
        r.playToClient(Line.TYPE, Line.CODEC, (p, c) -> onLine.accept(p));
        r.playToClient(Scene.TYPE, Scene.CODEC, (p, c) -> onScene.accept(p.shot()));
        r.playToServer(Skip.TYPE, Skip.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer sp) Prologue.skip(sp);
        });
        SupremeMenu.register(r);
    }
}
