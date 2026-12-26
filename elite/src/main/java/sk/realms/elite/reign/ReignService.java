package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Offer;
import sk.realms.economy.people.Person;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.InsectEntity;

/**
 * Autorita a Esencia vo svete: ponuka moci, telá agentov a bytostí, ich rozkazy, strata predmetu a koniec spojenia. Mimo načítaného
 * sveta žije služobník ako záznam: chodí za cieľom a pôsobí na ľudí cez {@link Minds}, žiadny chunk sa kvôli nemu nenačíta.
 */
public final class ReignService {
    /** Ako blízko hráča vznikne telo a kedy zase zmizne. */
    private static final int NEAR = 80, FAR = 120;
    /** Kráľovská modrá páva. */
    static final int BLUE = 0x2A5BFF;
    private static final Map<Integer, FormEntity> BODIES = new HashMap<>();

    private ReignService() {
    }

    public static Reign reign(MinecraftServer server) { return ReignSavedData.get(server).reign; }

    public static void dirty(MinecraftServer server) { ReignSavedData.get(server).setDirty(); }

    public static void register(net.neoforged.bus.api.IEventBus bus) {
        // Kým má človek podobu agenta, na otázku „kde je“ odpovedá Elita; stvorené bytosti v ľudskej podobe sú ľudia ako ostatní.
        Folk.first(new Folk.Source() {
            @Override
            public java.util.Collection<Folk.Person> all(MinecraftServer server) {
                List<Folk.Person> out = new ArrayList<>();
                for (Servant s : reign(server).servants) if (s.being && s.senti == 0 && s.body() == Reign.Form.HUMAN) out.add(person(s));
                return out;
            }

            @Override
            public Folk.@Nullable Person find(MinecraftServer server, UUID id) {
                Servant s = reign(server).of(id);
                return s != null && s.being && s.senti == 0 ? person(s) : null;
            }

            @Override
            public Folk.@Nullable Where where(MinecraftServer server, UUID id) {
                Servant s = worn(server, id);
                if (s == null) s = reign(server).of(id);
                if (s == null || !s.magic) return null;
                return new Folk.Where(ResourceKey.create(Registries.DIMENSION, Identifier.parse(s.level)), BlockPos.containing(s.x, s.y, s.z), body(s));
            }

            @Override
            public @Nullable UUID of(Entity body) {
                Servant s = ReignService.of(body);
                if (s != null && s.is(sk.realms.elite.core.Senti.SENTIDOUBLE) && !s.told.isEmpty()) return UUID.fromString(s.told);
                return s == null || s.senti > 0 ? null : s.uuid();
            }

            /** Kópie Idola majú jej tvár, vek im ostáva. */
            @Override
            public Folk.@Nullable Face face(MinecraftServer server, UUID id) {
                int look = AmoksMind.Idol.face(server, id);
                Folk.Person p = look < 0 ? null : Folk.find(server, id);
                return p == null ? null : new Folk.Face(look, p.age());
            }
        });
        // Premenený človek má vo svete jediné telo, nech ho chce jeho vlastný mod vytvoriť akokoľvek.
        bus.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, e -> {
            if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof Person) || e.getEntity() instanceof FormEntity || reign(level.getServer()).servants.isEmpty()) return;
            UUID id = Folk.of(e.getEntity());
            if (id != null && Minds.away(level.getServer(), id)) e.setCanceled(true);
        });
        Possession.register(bus);
        PlumeEvents.register(bus);
    }

    /** Sentidouble, ktorý žije namiesto tohto človeka. */
    private static @Nullable Servant worn(MinecraftServer server, UUID id) {
        Servant s = reign(server).of(sk.realms.elite.core.Senti.SENTIDOUBLE);
        return s != null && !s.halted && s.told.equals(id.toString()) ? s : null;
    }

    private static Folk.Person person(Servant s) { return new Folk.Person(s.uuid(), s.name, s.female, s.age, List.of(new Folk.Role("realms_elite.reign.wanderer", "")), 20, 10, null); }

    /** Zakladateľ svoju pozíciu stratil: všetky spojenia sa končia. */
    public static void dissolve(MinecraftServer server) {
        Possession.back(server);
        for (Servant s : List.copyOf(reign(server).servants)) end(server, s, Map.of());
    }

    public static void reset() {
        BODIES.clear();
        Arcana.reset();
        Sentis.reset();
        Plumes.reset();
        Props.reset();
        Abyss.reset();
        Possession.reset();
    }

    public static @Nullable ServerPlayer founder(MinecraftServer server) {
        UUID f = EliteService.order(server).founder();
        return f == null ? null : server.getPlayerList().getPlayer(f);
    }

    static @Nullable ServerLevel level(MinecraftServer server, String id) { return server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(id))); }

    static String id(ServerLevel level) { return level.dimension().identifier().toString(); }

    static Component name(Servant s) { return Folk.name(s.name); }

    /** Správa od služobníka: zakladateľ ju počuje v mysli, nech je kdekoľvek. */
    static void report(MinecraftServer server, Servant s, String key, Object... args) {
        ServerPlayer sp = founder(server);
        if (sp != null) sp.sendSystemMessage(Component.translatable("realms_elite.reign.says", name(s), Component.translatable("realms_elite.reign.report." + key, args)).withStyle(s.senti > 0 ? ChatFormatting.BLUE : s.being ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.DARK_PURPLE));
    }

    // ------------------------------------------------------------------ Autorita: ponuka a premena

    /** Ako by človek odpovedal na ponuku tejto totožnosti. */
    public static Offer.Answer consider(ServerPlayer sp, UUID who, Reign.Power p) { return Minds.consider(sp.level().getServer(), who, new Offer(sp.getUUID().toString(), voice(), p.gain, p.risk)); }

    /** Človek pozná len hlas, nie meno zakladateľa. */
    private static String voice() { return "#realms_elite.meeting.voice"; }

    /** Zlomí vôľu: človek pocíti úplnú oddanosť práve k zakladateľovi a ponuku už neodmietne. */
    public static Refusal sway(ServerPlayer sp, UUID who) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        MinecraftServer server = sp.level().getServer();
        if (Folk.find(server, who) == null) return Refusal.NO_PERSON;
        Minds.impose(server, who, Emotion.LOYALTY, 90, sp.getUUID().toString(), voice(), 7);
        return Refusal.NONE;
    }

    /**
     * Ponúkne moc. Mora vyletí z palice, až keď človek prijme; kto odmietne, ostáva slobodný. {@code days} −1 = kým zakladateľ
     * spojenie neskončí.
     */
    public static Refusal offer(ServerPlayer sp, UUID who, Reign.Power p, int freedom, int days) { return offer(sp, who, p, freedom, days, false); }

    /** {@code flown} = mora už letí (z viraria), palica ostáva, ako bola. */
    static Refusal offer(ServerPlayer sp, UUID who, Reign.Power p, int freedom, int days, boolean flown) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (!EliteService.magic(sp)) return Refusal.MAGIC;
        MinecraftServer server = sp.level().getServer();
        Reign r = reign(server);
        Folk.Person person = Folk.find(server, who);
        if (person == null) return Refusal.NO_PERSON;
        if (!person.adult()) return Refusal.CHILD;
        if (r.of(who) != null || Minds.of(server, who).grip != null) return Refusal.TAKEN;
        if (r.servants.size() >= Reign.LIMIT) return Refusal.LIMIT;
        Order o = EliteService.order(server);
        int piece = o.best(sp.getUUID(), Order.MOTH);
        if (flown) piece = Order.piece(Order.MOTH, 0);
        if (piece < 0) return Refusal.NO_INSECT;
        r.offered = true;
        dirty(server);
        Offer.Answer a = Minds.offer(server, who, new Offer(sp.getUUID().toString(), voice(), p.gain, p.risk));
        if (a.verdict() != Offer.Verdict.ACCEPT) return Refusal.REFUSED;
        if (!Minds.bind(server, who, sp.getUUID().toString(), "realms_elite.reign.power." + p.key(), freedom)) return Refusal.TAKEN;
        if (!flown) o.spend(sp.getUUID(), Order.MOTH);
        EliteService.dirty(server);
        agent(sp, person, p, piece, freedom, days);
        return Refusal.NONE;
    }

    /** Ponuka v mysli: moc sa rodí z najsilnejšieho citu. Ultrakuma vôľu zlomí a pridá aj moc druhého citu. */
    public static Refusal akumatize(ServerPlayer sp, UUID who, boolean ultra) {
        MinecraftServer server = sp.level().getServer();
        List<Mind.Feeling> felt = new ArrayList<>(Minds.of(server, who).felt(Minds.day(server)));
        felt.sort(java.util.Comparator.comparingInt((Mind.Feeling f) -> (int) -f.at(Minds.day(server))));
        Reign.Power first = Plumes.born(server, who);
        if (ultra) sway(sp, who);
        Refusal r = offer(sp, who, first, ultra ? 0 : 20, -1);
        Servant s = r == Refusal.NONE && ultra ? reign(server).of(who) : null;
        if (s != null) for (Mind.Feeling f : felt) if (Plumes.born(f.emotion) != first) {
            s.powers |= 1 << Plumes.born(f.emotion).ordinal();
            break;
        }
        return r;
    }

    /** Obeť spojenia stojí a okolie nevníma. */
    public static void daze(LivingEntity e) { Arcana.still(e, 2); }

    /** Človek, ktorého myseľ už patrí zakladateľovi, sa premení. */
    static Servant agent(ServerPlayer sp, Folk.Person person, Reign.Power p, int piece, int freedom, int days) {
        MinecraftServer server = sp.level().getServer();
        UUID who = person.id();
        Servant s = new Servant();
        s.person = who.toString();
        s.name = person.name();
        s.female = person.female();
        s.age = person.age();
        Folk.Face face = Folk.face(server, who);
        s.look = face == null ? Person.lookOf(who) : face.look();
        s.stage = face == null ? 1 : Math.max(1, sk.realms.economy.people.Life.stage(face.age()));
        s.identity = p.ordinal();
        s.powers = 1 << p.ordinal();
        s.piece = piece;
        s.freedom = freedom;
        s.until = days < 0 ? -1 : Minds.day(server) + days;
        place(server, s, sp);
        reign(server).add(s);
        transform(server, s, true);
        return s;
    }

    /** Kde služobník začína: pri svojom tele, inak tam, kde podľa záznamov žije, inak pri zakladateľovi. */
    private static void place(MinecraftServer server, Servant s, ServerPlayer sp) {
        Folk.Where w = Folk.where(server, s.uuid());
        ServerLevel level = w == null ? sp.level() : server.getLevel(w.level());
        if (w == null || level == null) {
            at(s, sp.level(), sp.position().add(sp.getLookAngle().multiply(2, 0, 2)));
            return;
        }
        if (w.body() instanceof Person p) {
            s.look = p.look();
            s.stage = Math.max(1, p.stage());
        }
        at(s, level, w.body() != null ? w.body().position() : Vec3.atBottomCenterOf(w.pos()));
    }

    static void at(Servant s, ServerLevel level, Vec3 p) {
        s.level = id(level);
        s.x = s.px = p.x;
        s.y = s.py = p.y;
        s.z = s.pz = p.z;
    }

    /** Premení človeka na agenta alebo ho vráti do jeho podoby; moc mu pritom ostáva. */
    public static Refusal transform(MinecraftServer server, Servant s, boolean magic) {
        if (s.being || s.magic == magic) return Refusal.BUSY;
        // Na premenu sa musí ultrakumy dotýkať (12.20).
        if (magic && s.anchor != Reign.WITH) return Refusal.GONE;
        if (s.driven) return Refusal.BUSY;
        if (magic) {
            Folk.Where w = Folk.where(server, s.uuid());
            if (w != null && w.body() != null && !(w.body() instanceof ServerPlayer)) {
                at(s, (ServerLevel) w.body().level(), w.body().position());
                w.body().discard();
            }
            s.health = 100;
        } else remove(s, false);
        s.magic = magic;
        Minds.away(server, s.uuid(), magic);
        if (magic) {
            FormEntity body = embody(server, s);
            if (body != null) EliteNetwork.near(body, new EliteNetwork.Swarm(body.getId()));
        }
        dirty(server);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ predmety

    static void give(ServerPlayer sp, ItemStack stack) { if (!sp.getInventory().add(stack)) sp.drop(stack, false); }

    // ------------------------------------------------------------------ ultrakuma a amok

    static ItemStack anchor(Servant s) {
        ItemStack stack = new ItemStack(s.being ? ReignContent.AMOK.get() : ReignContent.ULTRAKUMA.get());
        stack.set(ReignContent.LINK.get(), new AnchorItem.Link(s.id, s.serial));
        stack.set(net.minecraft.core.component.DataComponents.ITEM_NAME, Component.translatable(stack.getItem().getDescriptionId() + ".of", name(s)));
        return stack;
    }

    static boolean matches(ItemStack stack, Servant s) {
        AnchorItem.Link l = stack.get(ReignContent.LINK.get());
        return l != null && l.servant() == s.id && s.valid(l.serial());
    }

    /**
     * Čo ostalo po službe, ktorá skončila alebo jej spojenie niekto rozbil: prsteň, ultrakuma a amok zmiznú, z obyčajnej veci
     * pierko odletí a vec ostane svojmu majiteľovi. Vráti true, ak predmet zmizol.
     */
    public static boolean fade(MinecraftServer server, ItemStack stack) {
        AnchorItem.Link l = stack.get(ReignContent.LINK.get());
        if (l == null) return false;
        Servant s = reign(server).servant(l.servant());
        if (s != null && s.valid(l.serial())) return false;
        if (stack.is(EliteContent.RING.get()) || stack.is(ReignContent.AMOK.get()) || stack.is(ReignContent.ULTRAKUMA.get())) {
            stack.setCount(0);
            return true;
        }
        stack.remove(ReignContent.LINK.get());
        stack.remove(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE);
        return false;
    }

    /** Raz za sekundu v batohoch hráčov a pri nich na zemi; čo leží v truhle, zmizne, keď to niekto vezme. */
    private static void fade(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean gone = false;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) gone |= fade(server, p.getInventory().getItem(i));
            for (ItemEntity item : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(48), e -> e.getItem().has(ReignContent.LINK.get()))) {
                ItemStack stack = item.getItem().copy();
                if (fade(server, stack)) {
                    p.level().sendParticles(new DustParticleOptions(BLUE, 1), item.getX(), item.getY() + 0.2, item.getZ(), 12, 0.15, 0.15, 0.15, 0.02);
                    item.discard();
                } else if (!stack.has(ReignContent.LINK.get())) item.setItem(stack);
            }
            if (!gone) continue;
            p.level().sendParticles(new DustParticleOptions(BLUE, 1), p.getX(), p.getY() + 1, p.getZ(), 16, 0.3, 0.4, 0.3, 0.02);
            p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.7F, 1.5F);
        }
    }

    /** Niekto predmet rozbil. */
    static void shatter(ServerLevel level, ItemStack stack, Vec3 at) {
        MinecraftServer server = level.getServer();
        AnchorItem.Link l = stack.get(ReignContent.LINK.get());
        Servant live = l == null ? null : reign(server).servant(l.servant());
        boolean amok = stack.is(ReignContent.AMOK.get()), blue = live != null && live.senti > 0;
        stack.setCount(0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
        level.sendParticles(new DustParticleOptions(blue ? BLUE : amok ? 0xFF3FB0 : 0x8A3FF0, 1.2F), at.x, at.y, at.z, 40, 0.3, 0.3, 0.3, 0.05);
        Servant s = live;
        if (s == null || !s.valid(l.serial())) return;
        s.shatter();
        dirty(server);
        if (s.senti > 0) report(server, s, "unheld");
        else if (s.being) end(server, s, Map.of());
        else report(server, s, "broken", Reign.GRACE / 60);
    }

    /** Agentovi vypadne ultrakuma. */
    private static void drop(FormEntity body, Servant s) {
        if (s.being || s.anchor != Reign.WITH || !(body.level() instanceof ServerLevel level)) return;
        s.drop();
        ItemEntity item = new ItemEntity(level, body.getX(), body.getY() + 1, body.getZ(), anchor(s));
        item.setUnlimitedLifetime();
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        report(level.getServer(), s, "dropped", Reign.GRACE / 60);
    }

    /** Klik na telo: zakladateľ alebo ktokoľvek s ultrakumou v ruke mu ju vráti; na bytosť v ľudskej podobe sa dá prehovoriť. */
    static void touch(ServerPlayer sp, FormEntity body) {
        MinecraftServer server = sp.level().getServer();
        Servant s = reign(server).servant(body.servant);
        if (s == null || s.senti > 0 && Sentis.touch(sp, s)) return;
        ItemStack held = sp.getMainHandItem();
        if (!s.being && matches(held, s)) {
            held.setCount(0);
            s.regain();
            dirty(server);
            report(server, s, "regained");
        } else if (EliteService.acting(sp)) ReignMenu.open(sp, s);
        else if (s.being && s.senti == 0 && s.body() == Reign.Form.HUMAN) sk.realms.economy.menu.PersonMenu.open(sp, s.uuid());
    }

    // ------------------------------------------------------------------ koniec

    /** Čo spraviť so spomienkou z obdobia posadnutia. */
    public static final int KEEP = 0, ERASE = 1, ALTER = 2;

    /**
     * Ukončí spojenie. Agentovi mora zahynie a človek žije ďalej; {@code memories} hovorí, čo z posadnutia ostane (číslo spomienky,
     * 0 = všetky ostatné). Bytosť zanikne celá a jej motýľ odletí na slobodu.
     */
    public static void end(MinecraftServer server, Servant s, Map<Integer, Integer> memories) {
        Reign r = reign(server);
        if (!r.servants.contains(s)) return;
        if (r.away != null && r.away.servant == s.id) Possession.back(server);
        ServerLevel level = level(server, s.level);
        FormEntity body = BODIES.get(s.id);
        Vec3 at = body == null ? new Vec3(s.x, s.y, s.z) : body.position();
        if (s.senti > 0) Sentis.release(server, s);
        remove(s, true);
        r.servants.remove(s);
        dirty(server);
        boolean here = level != null && level.isLoaded(BlockPos.containing(at));
        if (s.senti > 0) {
            Minds.gone(server, s.uuid());
            if (here) {
                level.sendParticles(new DustParticleOptions(BLUE, 1.6F), at.x, at.y + 1, at.z, 90, 0.6, 1, 0.6, 0.05);
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.4, at.z, 20, 0.4, 0.8, 0.4, 0.04);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.6F, 0.6F);
            }
            report(server, s, s.loan ? "dissolved" : "feather");
            return;
        }
        if (s.being) {
            Minds.gone(server, s.uuid());
            if (here) {
                InsectEntity free = EliteContent.BUTTERFLY.get().create(level, EntitySpawnReason.TRIGGERED);
                if (free != null) {
                    // Na slobode stráca vyšľachtené vlastnosti a už nie je jeho.
                    free.species(Order.species(s.piece));
                    free.snapTo(at.x, at.y + 1.2, at.z, 0, 0);
                    level.addFreshEntity(free);
                }
                level.sendParticles(new DustParticleOptions(0xFF3FB0, 1.4F), at.x, at.y + 1, at.z, 60, 0.4, 0.8, 0.4, 0.05);
            }
            report(server, s, "faded");
            return;
        }
        UUID who = s.uuid();
        Minds.away(server, who, false);
        Minds.unbind(server, who);
        Mind m = Minds.edit(server, who);
        for (Mind.Memory x : List.copyOf(m.memories)) {
            if (!x.under) continue;
            int act = memories.getOrDefault(x.id, memories.getOrDefault(0, KEEP));
            if (act == ERASE) m.forget(x.id);
            else if (act == ALTER) m.alter(x.id, "realms_elite.reign.memory.dream", "", "", 10);
        }
        if (here) {
            level.sendParticles(new DustParticleOptions(0x2A0A6A, 1.2F), at.x, at.y + 1, at.z, 40, 0.3, 0.6, 0.3, 0.02);
            level.sendParticles(ParticleTypes.ASH, at.x, at.y + 1.4, at.z, 30, 0.2, 0.3, 0.2, 0);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.CANDLE_EXTINGUISH, SoundSource.PLAYERS, 1, 0.7F);
        }
        report(server, s, "freed");
    }

    /** Človek zomrel alebo navždy odišiel, spojenie nemá koho držať. */
    static void gone(MinecraftServer server, UUID who) {
        Servant s = reign(server).of(who);
        if (s == null || s.being) return;
        remove(s, false);
        if (reign(server).away != null && reign(server).away.servant == s.id) Possession.back(server);
        reign(server).servants.remove(s);
        dirty(server);
    }

    // ------------------------------------------------------------------ telá

    public static @Nullable FormEntity body(Servant s) {
        FormEntity b = BODIES.get(s.id);
        return b == null || b.isRemoved() ? null : b;
    }

    static void remove(Servant s, boolean keep) {
        FormEntity b = BODIES.remove(s.id);
        if (b == null || b.isRemoved()) return;
        s.x = b.getX();
        s.y = b.getY();
        s.z = b.getZ();
        b.discard();
    }

    static @Nullable FormEntity embody(MinecraftServer server, Servant s) {
        if (body(s) != null || !s.magic) return body(s);
        ServerLevel level = level(server, s.level);
        BlockPos at = BlockPos.containing(s.x, s.y, s.z);
        if (level == null || !level.isLoaded(at)) return null;
        FormEntity b = ReignContent.type(s).create(level, EntitySpawnReason.TRIGGERED);
        if (b == null) return null;
        b.servant = s.id;
        b.show(s.is(sk.realms.elite.core.Senti.BEHEMOTH) ? s.count > 0 ? 1 : 0 : s.being ? s.look : s.identity, s.stage);
        b.setCustomName(s.is(sk.realms.elite.core.Senti.SENTIDOUBLE) && !s.told.isEmpty() ? Folk.name(s.toldName) : s.being ? name(s) : Component.translatable("realms_elite.reign.power." + s.power().key()));
        b.snapTo(s.x, s.y, s.z, level.getRandom().nextFloat() * 360, 0);
        shape(b, s);
        b.setHealth(Math.max(1, b.getMaxHealth() * s.health / 100F));
        b.down(s.down > 0);
        level.addFreshEntity(b);
        BODIES.put(s.id, b);
        return b;
    }

    /** Obraz služobníka, s ktorým sa Argos rozpráva v Intrusion: vyzerá ako on, nehýbe sa a jeho telo žije vo svete ďalej. */
    public static @Nullable FormEntity image(ServerLevel level, Servant s) {
        FormEntity b = ReignContent.type(s).create(level, EntitySpawnReason.TRIGGERED);
        if (b == null) return null;
        b.show(s.being ? s.look : s.identity, s.stage);
        shape(b, s);
        b.setNoAi(true);
        b.setSilent(true);
        b.setInvulnerable(true);
        return b;
    }

    /** Sila, zdravie a veľkosť podľa záznamu. */
    static void shape(FormEntity b, Servant s) {
        set(b, Attributes.MAX_HEALTH, s.maxHealth());
        if (s.senti > 0) {
            sk.realms.elite.core.Senti k = s.monster();
            set(b, Attributes.ATTACK_DAMAGE, s.damage() * (100 + s.grown) / 100.0);
            set(b, Attributes.MOVEMENT_SPEED, 0.32 * k.speed / 100.0);
            set(b, Attributes.KNOCKBACK_RESISTANCE, k.width > 1.8F ? 1 : 0.3);
            set(b, Attributes.SCALE, (100 + s.grown) / 100.0);
            b.refreshDimensions();
            return;
        }
        set(b, Attributes.ATTACK_DAMAGE, s.damage() * (100 + s.grown) / 100.0);
        set(b, Attributes.MOVEMENT_SPEED, 0.32 * (s.being ? s.body().speed : 110) / 100.0);
        set(b, Attributes.SCALE, (s.being ? s.size : 100) * (100 + s.grown) / 10000.0);
        b.refreshDimensions();
    }

    private static void set(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) { if (e.getAttribute(a) != null) e.getAttribute(a).setBaseValue(v); }

    static boolean idle(FormEntity b) {
        Servant s = of(b);
        return s != null && !s.driven && s.command() == Reign.Order.LIVE && s.down <= 0;
    }

    public static @Nullable Servant of(Entity e) { return e instanceof FormEntity f && f.servant != 0 && f.level().getServer() != null ? reign(f.level().getServer()).servant(f.servant) : null; }

    /** Vlastní na vlastných neútočia: zakladateľ, členovia Elity, ostatní agenti a bytosti, ani ten, komu velenie zveril. */
    static boolean friend(FormEntity b, LivingEntity target) {
        if (target instanceof FormEntity) return true;
        if (b.level().getServer() == null) return false;
        if (EliteService.order(b.level().getServer()).seats.contains(target.getUUID().toString())) return true;
        Servant s = of(b);
        return s == null || s.deputy.equals(target.getUUID().toString()) || Possession.husk(target);
    }

    // ------------------------------------------------------------------ boj

    static void hit(FormEntity b, @Nullable Entity by) {
        Servant s = of(b);
        if (s == null) return;
        s.health = Math.max(1, Math.round(b.getHealth() * 100 / b.getMaxHealth()));
        if (s.has(Reign.Power.KOLOS) && s.grown < 120) {
            s.grown = Math.min(120, s.grown + 8);
            float keep = b.getHealth();
            shape(b, s);
            b.setHealth(keep);
        }
        if (s.senti > 0) Sentis.hurt(b.level().getServer(), s, by instanceof LivingEntity l ? l : null);
        // Absolútne poslušný sa bez rozkazu nebráni.
        if (s.freedom > 0 && by instanceof LivingEntity l && !friend(b, l) && b.getTarget() == null) b.setTarget(l);
        dirty(b.level().getServer());
    }

    /** Porážka: agent stratí ultrakumu a kľačí, bytosť len kľačí; nikto z nich v boji nezomrie. */
    static void beaten(FormEntity b, @Nullable Entity by) {
        Servant s = of(b);
        if (s == null) return;
        if (s.senti > 0 && Sentis.beaten(b.level().getServer(), s, by instanceof LivingEntity l ? l : null)) return;
        if (s.halted) {
            b.setHealth(b.getMaxHealth() * 0.35F);
            return;
        }
        s.down = Reign.DOWN;
        s.health = 35;
        if (s.senti == 0) s.grown = 0;
        shape(b, s);
        b.setHealth(b.getMaxHealth() * 0.35F);
        b.down(true);
        if (s.being) report(b.level().getServer(), s, "beaten");
        drop(b, s);
        dirty(b.level().getServer());
    }

    // ------------------------------------------------------------------ rozkazy

    /** Vydá rozkaz. Kto má veľa vlastnej vôle, neublíži tomu, koho má rád. */
    public static Refusal order(MinecraftServer server, Servant s, Reign.Order o, String target, String targetName) {
        if (s.driven) return Refusal.BUSY;
        if (o.aims() && target.isEmpty()) return Refusal.NO_TARGET;
        if (o.aims() && target.equals(s.person)) return Refusal.NO_TARGET;
        if (s.senti > 0) {
            if (s.halted) return Refusal.HALTED;
        } else if (o == Reign.Order.USE && s.powers == 0) return Refusal.NO_POWER;
        if (o == Reign.Order.ATTACK && s.freedom >= 50 && Minds.of(server, s.uuid()).tie(target).affection >= 40) {
            report(server, s, "no", Folk.name(targetName));
            return Refusal.REFUSED;
        }
        s.order = o.ordinal();
        s.target = o.aims() ? target : "";
        s.targetName = o.aims() ? targetName : "";
        FormEntity b = body(s);
        if (b != null) {
            b.setTarget(null);
            b.getNavigation().stop();
            s.x = b.getX();
            s.y = b.getY();
            s.z = b.getZ();
        }
        s.px = s.x;
        s.py = s.y;
        s.pz = s.z;
        reign(server).ordered = true;
        if (!s.being) Minds.order(server, s.uuid(), EliteService.order(server).seats.get(0), "realms_elite:" + o.key(), target);
        dirty(server);
        return Refusal.NONE;
    }

    /** Rozkaz splnený: ostane strážiť tam, kde je, alebo zanikne, ak bol stvorený len na to. */
    static void fulfilled(MinecraftServer server, Servant s, String key) {
        report(server, s, key, Folk.name(s.targetName));
        if (s.once) {
            end(server, s, Map.of());
            return;
        }
        s.order = Reign.Order.GUARD.ordinal();
        s.target = s.targetName = "";
        s.px = s.x;
        s.py = s.y;
        s.pz = s.z;
        dirty(server);
    }

    /** Kde je cieľ: hráč, človek z adresára alebo živý tvor. */
    record Aim(ServerLevel level, Vec3 at, @Nullable LivingEntity body) {
    }

    static @Nullable Aim aim(MinecraftServer server, Servant s) {
        if (s.target.isEmpty()) return null;
        UUID id;
        try {
            id = UUID.fromString(s.target);
        } catch (IllegalArgumentException e) {
            return null;
        }
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) return new Aim(p.level(), p.position(), p);
        Servant other = reign(server).of(id);
        if (other != null && other.magic) {
            ServerLevel l = level(server, other.level);
            return l == null ? null : new Aim(l, new Vec3(other.x, other.y, other.z), body(other));
        }
        Folk.Where w = Folk.where(server, id);
        if (w != null) {
            ServerLevel l = server.getLevel(w.level());
            return l == null ? null : new Aim(l, w.body() != null ? w.body().position() : Vec3.atBottomCenterOf(w.pos()), w.body() instanceof LivingEntity b ? b : null);
        }
        ServerLevel here = level(server, s.level);
        return here != null && here.getEntity(id) instanceof LivingEntity l && l.isAlive() ? new Aim(here, l.position(), l) : null;
    }

    // ------------------------------------------------------------------ chod

    public static void tick(MinecraftServer server) {
        Arcana.tick(server);
        Plumes.tick(server);
        Possession.tick(server);
        Abyss.tick(server);
        AmoksWild.armour(server);
        int now = server.getTickCount();
        if (now % 10 != 0) return;
        if (now % 20 == 0) {
            Sentis.migrate(server);
            fade(server);
            Sentis.holders(server);
        }
        Reign r = reign(server);
        if (r.servants.isEmpty() && r.plagues.isEmpty()) return;
        boolean second = now % 20 == 0;
        long day = Minds.day(server);
        for (Servant s : List.copyOf(r.servants)) {
            if (second && s.second()) {
                end(server, s, Map.of());
                continue;
            }
            if (s.until >= 0 && day >= s.until) {
                end(server, s, Map.of());
                continue;
            }
            if (second && s.senti > 0) Sentis.second(server, s, day);
            if (!r.servants.contains(s) || !s.magic || s.driven) continue;
            FormEntity b = body(s);
            if (b == null) {
                if (second && !s.halted) distant(server, s);
                if (r.servants.contains(s) && near(server, s, NEAR)) embody(server, s);
                continue;
            }
            s.level = id((ServerLevel) b.level());
            s.x = b.getX();
            s.y = b.getY();
            s.z = b.getZ();
            if (second && !near(server, s, FAR)) {
                remove(s, false);
                continue;
            }
            if (b.down() && s.down <= 0) b.down(false);
            if (second && b.tickCount % 100 < 20 && s.down <= 0 && b.getHealth() < b.getMaxHealth()) b.heal(b.getMaxHealth() * 0.04F);
            s.health = Math.max(1, Math.round(b.getHealth() * 100 / b.getMaxHealth()));
            if (s.halted) {
                b.setTarget(null);
                b.getNavigation().stop();
            } else if (s.down <= 0) act(server, s, b);
        }
        if (second) {
            if (now % 200 == 0) dirty(server);
            if (r.day != day) {
                r.day = day;
                Arcana.spread(server, r);
                dirty(server);
            }
        }
    }

    private static boolean near(MinecraftServer server, Servant s, int range) {
        ServerLevel level = level(server, s.level);
        if (level == null) return false;
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(s.x, s.y, s.z) < (double) range * range) return true;
        return false;
    }

    /** Bez tela: záznam sa presúva za cieľom rýchlosťou behu a na ľudí pôsobí na diaľku. */
    private static void distant(MinecraftServer server, Servant s) {
        Vec3 to = null;
        ServerLevel level = null;
        ServerPlayer master = master(server, s);
        if (s.command() == Reign.Order.FOLLOW && master != null) {
            to = master.position();
            level = master.level();
        } else if (s.command().aims()) {
            Aim a = aim(server, s);
            if (a == null) {
                fulfilled(server, s, "lost");
                return;
            }
            to = a.at;
            level = a.level;
        }
        if (to == null || level == null) return;
        if (!s.level.equals(id(level))) {
            // Do iného sveta sa dostane, len keď tam niekto je; objaví sa kúsok od cieľa.
            s.level = id(level);
            s.x = to.x + 20;
            s.y = to.y;
            s.z = to.z + 20;
        }
        Vec3 from = new Vec3(s.x, s.y, s.z), way = to.subtract(from);
        double far = way.length(), step = Math.min(far, 5);
        if (far > 3) {
            Vec3 next = from.add(way.scale(step / far));
            s.x = next.x;
            s.z = next.z;
            BlockPos ground = BlockPos.containing(next);
            s.y = level.isLoaded(ground) ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ground).getY() : next.y;
            if (far > 12 || s.command() != Reign.Order.USE) return;
        }
        if (s.command() == Reign.Order.GO) fulfilled(server, s, "arrived");
        else if (s.command() == Reign.Order.USE && s.senti > 0) {
            if (s.monster().distant()) Sentis.fulfil(server, s, aim(server, s));
        } else if (s.command() == Reign.Order.USE) {
            int p = s.ready();
            if (p >= 0 && Reign.Power.of(p).minds) {
                Arcana.use(server, s, Reign.Power.of(p), null, aim(server, s));
                fulfilled(server, s, "used");
            }
        }
    }

    /** Koho nasleduje: toho, komu zakladateľ zveril velenie, inak zakladateľa. */
    static @Nullable ServerPlayer master(MinecraftServer server, Servant s) {
        ServerPlayer d = s.deputy.isEmpty() ? null : server.getPlayerList().getPlayer(UUID.fromString(s.deputy));
        return d != null ? d : founder(server);
    }

    private static void act(MinecraftServer server, Servant s, FormEntity b) {
        ServerLevel level = (ServerLevel) b.level();
        // Stratenú ultrakumu si pozbiera, ak ju vidí na zemi.
        if (!s.being && s.anchor == Reign.LOOSE) {
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, b.getBoundingBox().inflate(24, 8, 24), e -> matches(e.getItem(), s))) {
                if (b.distanceToSqr(item) < 4) {
                    item.discard();
                    s.regain();
                    dirty(server);
                    report(server, s, "regained");
                } else walk(b, item.position(), 1.25);
                return;
            }
        }
        LivingEntity foe = b.getTarget();
        if (foe != null && (!foe.isAlive() || friend(b, foe) || foe.distanceToSqr(b) > 64 * 64)) b.setTarget(foe = null);
        if (s.senti > 0 && Sentis.moves(s)) return;
        if (foe != null && s.command() != Reign.Order.USE && b.distanceToSqr(foe) < 14 * 14) {
            int p = s.ready();
            if (p >= 0 && !Reign.Power.of(p).minds) Arcana.use(server, s, Reign.Power.of(p), b, new Aim(level, foe.position(), foe));
        }
        switch (s.command()) {
            case LIVE -> {
                // Kto má vlastnú vôľu, vybaví si občas svoje účty.
                if (s.freedom >= 50 && foe == null && level.getRandom().nextInt(120) == 0) grudge(server, s, b);
            }
            case FOLLOW -> {
                LivingEntity m = s.escort > 0 && reign(server).servant(s.escort) != null ? body(reign(server).servant(s.escort)) : master(server, s);
                if (m == null) return;
                if (m.level() != level) {
                    remove(s, false);
                    at(s, (ServerLevel) m.level(), m.position().add(1.5, 0, 1.5));
                    embody(server, s);
                    return;
                }
                LivingEntity threat = m.getLastHurtByMob();
                if (threat != null && threat.isAlive() && m.tickCount - m.getLastHurtByMobTimestamp() < 100 && b.canAttack(threat)) b.setTarget(threat);
                double far = b.distanceToSqr(m);
                if (far > 40 * 40) hop(b, level, m.position());
                else if (b.getTarget() == null) {
                    if (far > 16) walk(b, m.position(), far > 100 ? 1.35 : 1.05);
                    else b.getNavigation().stop();
                }
            }
            case GUARD -> {
                Vec3 post = new Vec3(s.px, s.py, s.pz);
                if (foe == null) {
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(BlockPos.containing(post)).inflate(16, 6, 16), e -> e instanceof Enemy && e.isAlive() && b.canAttack(e))) {
                        b.setTarget(e);
                        break;
                    }
                    if (b.getTarget() == null && b.position().distanceToSqr(post) > 6) walk(b, post, 1);
                } else if (b.position().distanceToSqr(post) > 28 * 28) b.setTarget(null);
            }
            case GO, USE, ATTACK -> {
                Aim a = aim(server, s);
                if (a == null) {
                    fulfilled(server, s, s.command() == Reign.Order.ATTACK ? "done" : "lost");
                    return;
                }
                if (a.level != level) {
                    remove(s, false);
                    at(s, a.level, a.at.add(6, 0, 6));
                    embody(server, s);
                    return;
                }
                double far = b.position().distanceToSqr(a.at);
                if (s.command() == Reign.Order.ATTACK && a.body != null && b.canAttack(a.body)) {
                    if (b.getTarget() != a.body) b.setTarget(a.body);
                    if (far > 40 * 40) hop(b, level, a.at);
                } else if (far > 9 && (s.command() != Reign.Order.USE || far > 100)) {
                    if (far > 40 * 40) hop(b, level, a.at);
                    else walk(b, a.at, 1.3);
                } else if (s.command() == Reign.Order.USE && s.senti > 0) {
                    b.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                    Sentis.fulfil(server, s, a);
                } else if (s.command() == Reign.Order.USE) {
                    int p = s.ready();
                    if (p < 0) return;
                    b.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, a.at.add(0, 1, 0));
                    b.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                    Arcana.use(server, s, Reign.Power.of(p), b, a);
                    fulfilled(server, s, "used");
                } else fulfilled(server, s, "arrived");
            }
        }
    }

    private static void grudge(MinecraftServer server, Servant s, FormEntity b) {
        long day = Minds.day(server);
        for (Mind.Feeling f : Minds.of(server, s.uuid()).felt(day)) {
            if (f.emotion != Emotion.ANGER && f.emotion != Emotion.REVENGE && f.emotion != Emotion.ENVY || f.about.isEmpty() || (int) f.at(day) < 40) continue;
            String was = s.target;
            s.target = f.about;
            Aim a = aim(server, s);
            s.target = was;
            int p = s.ready();
            if (a == null || a.level != b.level() || a.at.distanceToSqr(b.position()) > 32 * 32 || p < 0 || a.body instanceof ServerPlayer sp && EliteService.founder(sp)) continue;
            Arcana.use(server, s, Reign.Power.of(p), b, a);
            report(server, s, "grudge", Folk.name(f.who.isEmpty() ? "?" : f.who));
            return;
        }
    }

    static void walk(FormEntity b, Vec3 to, double speed) {
        if (b.tickCount % 20 >= 10 && !b.getNavigation().isDone()) return;
        if (!b.getNavigation().moveTo(to.x, to.y, to.z, speed) && b.position().distanceToSqr(to) > 25 && b.getNavigation().isDone()) hop(b, (ServerLevel) b.level(), to);
    }

    /** Kam sa nedá dôjsť, tam sa prenesie: pár blokov od cieľa na pevnú zem. */
    static boolean hop(FormEntity b, ServerLevel level, Vec3 to) {
        for (int i = 0; i < 16; i++) {
            double x = to.x + level.getRandom().nextInt(9) - 4, z = to.z + level.getRandom().nextInt(9) - 4;
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos p = BlockPos.containing(x, to.y + dy, z);
                if (!level.isLoaded(p) || !level.getBlockState(p.below()).blocksMotion()) continue;
                Vec3 at = Vec3.atBottomCenterOf(p);
                if (!level.noCollision(b, b.getDimensions(b.getPose()).makeBoundingBox(at))) continue;
                level.sendParticles(new DustParticleOptions(0x8A3FF0, 1), b.getX(), b.getY() + 1, b.getZ(), 24, 0.3, 0.6, 0.3, 0.02);
                b.getNavigation().stop();
                b.teleportTo(at.x, at.y, at.z);
                level.sendParticles(new DustParticleOptions(0x8A3FF0, 1), at.x, at.y + 1, at.z, 24, 0.3, 0.6, 0.3, 0.02);
                return true;
            }
        }
        return false;
    }

    /** Spomienky človeka z obdobia posadnutia, ktoré zakladateľ pri odobratí moci triedi. */
    public static List<Mind.Memory> memories(MinecraftServer server, Servant s) {
        List<Mind.Memory> out = new ArrayList<>();
        for (Mind.Memory m : Minds.of(server, s.uuid()).memories) if (m.under) out.add(m);
        return out;
    }
}
