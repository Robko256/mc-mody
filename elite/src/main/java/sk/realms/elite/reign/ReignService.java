package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import sk.realms.elite.core.Akuma;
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
                for (Servant s : reign(server).servants) if (s.being && !s.ruled() && s.body() == Reign.Form.HUMAN) out.add(person(s));
                return out;
            }

            @Override
            public Folk.@Nullable Person find(MinecraftServer server, UUID id) {
                Servant s = reign(server).of(id);
                return s != null && s.being && !s.ruled() ? person(s) : null;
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
                return s == null || s.being && s.ruled() ? null : s.uuid();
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
        if (sp != null) sp.sendSystemMessage(Component.translatable("realms_elite.reign.says", name(s), Component.translatable("realms_elite.reign.report." + key, args)).withStyle(s.akuma > 0 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.BLUE));
    }

    // ------------------------------------------------------------------ Autorita: ponuka a premena

    /** Ako by človek odpovedal na ponuku tejto podoby: čím viac mu ukrivdili, tým ochotnejšie ju prijme. */
    public static Offer.Answer consider(ServerPlayer sp, UUID who, Akuma k) {
        int fit = Plumes.fit(sp.level().getServer(), who, k);
        return Minds.consider(sp.level().getServer(), who, new Offer(sp.getUUID().toString(), voice(), k.gain(fit), k.risk(fit)));
    }

    /** Človek pozná len hlas, nie meno zakladateľa. */
    private static String voice() { return "#realms_elite.meeting.voice"; }

    /** Zlomí vôľu: človek pocíti úplnú oddanosť práve k zakladateľovi a ponuku už neodmietne. */
    public static Refusal sway(ServerPlayer sp, UUID who) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        MinecraftServer server = sp.level().getServer();
        if (Folk.find(server, who) == null) return Refusal.NO_PERSON;
        if (sk.realms.elite.api.EliteApi.sheltered(server, who)) return Refusal.SHELTERED;
        if (sk.realms.elite.api.EliteApi.schooled(server, who)) return Refusal.SCHOOLED;
        Minds.impose(server, who, Emotion.LOYALTY, 90, sp.getUUID().toString(), voice(), 7);
        return Refusal.NONE;
    }

    /** Prečo sa z tohto človeka akuma práve urobiť nedá; {@code NONE} = dá sa a človek súhlasí ({@code ultra} sa nepýta). */
    public static Refusal check(ServerPlayer sp, UUID who, Akuma k, boolean ultra, boolean flown) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (!EliteService.magic(sp)) return Refusal.MAGIC;
        MinecraftServer server = sp.level().getServer();
        Reign r = reign(server);
        Folk.Person person = Folk.find(server, who);
        if (person == null) return Refusal.NO_PERSON;
        if (!person.adult()) return Refusal.CHILD;
        if (!k.human()) return Refusal.NO_BEAST;
        if (sk.realms.elite.api.EliteApi.sheltered(server, who)) return Refusal.SHELTERED;
        if (ultra && sk.realms.elite.api.EliteApi.schooled(server, who)) return Refusal.SCHOOLED;
        if (r.of(who) != null || Minds.of(server, who).grip != null) return Refusal.TAKEN;
        Refusal full = room(r, k);
        if (full != Refusal.NONE) return full;
        if (!flown && EliteService.order(server).best(sp.getUUID(), Order.MOTH) < 0) return Refusal.NO_INSECT;
        return ultra || consider(sp, who, k).verdict() == Offer.Verdict.ACCEPT ? Refusal.NONE : Refusal.REFUSED;
    }

    private static Refusal room(Reign r, Akuma k) { return r.of(k) != null ? Refusal.SAME : r.akumas() >= Akuma.LIMIT ? Refusal.THREE : r.servants.size() >= Reign.LIMIT ? Refusal.LIMIT : Refusal.NONE; }

    /**
     * Ponúkne človeku podobu. Mora vyletí z palice, až keď prijme; kto odmietne, ostáva slobodný. Ultrakuma vôľu zlomí a akuma z nej je
     * o polovicu silnejší. {@code flown} = mora už letí, palica ostáva, ako bola.
     */
    public static Refusal offer(ServerPlayer sp, UUID who, Akuma k, boolean ultra, boolean flown) {
        Refusal no = check(sp, who, k, ultra, flown);
        MinecraftServer server = sp.level().getServer();
        if (no != Refusal.NONE && no != Refusal.REFUSED) return no;
        reign(server).offered = true;
        dirty(server);
        if (ultra) sway(sp, who);
        int fit = Plumes.fit(server, who, k);
        // Aj odmietnutú ponuku si človek zapamätá.
        Offer.Answer a = Minds.offer(server, who, new Offer(sp.getUUID().toString(), voice(), k.gain(fit), k.risk(fit)));
        if (!ultra && a.verdict() != Offer.Verdict.ACCEPT) return Refusal.REFUSED;
        int freedom = ultra ? 0 : 20;
        if (!Minds.bind(server, who, sp.getUUID().toString(), k.tag(), freedom)) return Refusal.TAKEN;
        akuma(sp, Folk.find(server, who), k, flown ? Order.piece(Order.MOTH, 0) : spend(sp), freedom, ultra);
        sk.realms.elite.supreme.SupremeService.act(sp, sk.realms.elite.core.Term.NO_AKUMA);
        return Refusal.NONE;
    }

    /** Mora odletela z palice. */
    private static int spend(ServerPlayer sp) {
        Order o = EliteService.order(sp.level().getServer());
        int piece = o.best(sp.getUUID(), Order.MOTH);
        o.spend(sp.getUUID(), Order.MOTH);
        EliteService.dirty(sp.level().getServer());
        return piece;
    }

    /** Akumu, ktorý vznikne z tohto tvora; {@code null} = z tohto druhu nevzniká nič. */
    public static @Nullable Akuma beast(LivingEntity e) {
        if (e instanceof FormEntity || Folk.of(e) != null) return null;
        Identifier id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return id.getNamespace().equals("minecraft") ? Akuma.from(id.getPath()) : null;
    }

    /** Čo sa s tvorom stane, keď do neho vletí akuma: niektoré druhy majú svojho, z ostatných je ktorýkoľvek z tých, ktorých Argos ešte nemá. */
    private static @Nullable Akuma wild(MinecraftServer server, LivingEntity e) {
        Akuma own = beast(e);
        if (own != null && reign(server).of(own) == null || !Beasts.is(e)) return own;
        List<Akuma> free = java.util.Arrays.stream(Akuma.values()).filter(k -> k.human() && reign(server).of(k) == null).toList();
        return free.isEmpty() ? null : free.get(e.getRandom().nextInt(free.size()));
    }

    /** Akuma vletel do tvora. */
    static Refusal infest(ServerPlayer sp, LivingEntity e, boolean ultra, boolean flown) { return offer(sp, e, wild(sp.level().getServer(), e), ultra, flown); }

    /** Premení tvora. Vlastnú vôľu nemá, preto sa nepýta; po oslobodení je zase presne taký, aký bol. */
    public static Refusal offer(ServerPlayer sp, LivingEntity e, boolean ultra) { return offer(sp, e, beast(e), ultra); }

    public static Refusal offer(ServerPlayer sp, LivingEntity e, @Nullable Akuma k, boolean ultra) { return offer(sp, e, k, ultra, false); }

    /** {@code flown} = mora v tvorovi už spí, z palice nová neodíde. */
    private static Refusal offer(ServerPlayer sp, LivingEntity e, @Nullable Akuma k, boolean ultra, boolean flown) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (!EliteService.magic(sp)) return Refusal.MAGIC;
        if (k == null || !e.isAlive()) return Refusal.NO_BEAST;
        MinecraftServer server = sp.level().getServer();
        Refusal full = room(reign(server), k);
        if (full != Refusal.NONE) return full;
        if (!flown && EliteService.order(server).best(sp.getUUID(), Order.MOTH) < 0) return Refusal.NO_INSECT;
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, e.registryAccess());
        e.ejectPassengers();
        e.stopRiding();
        if (!e.save(out)) return Refusal.NO_BEAST;
        Servant s = new Servant();
        s.being = true;
        s.person = UUID.randomUUID().toString();
        s.name = e.hasCustomName() ? e.getCustomName().getString() : "#" + e.getType().getDescriptionId();
        s.beast = out.buildResult().toString();
        s.piece = flown ? Order.piece(Order.MOTH, 0) : spend(sp);
        LivingEntity foe = e.getLastHurtByMob();
        at(s, (ServerLevel) e.level(), e.position());
        int was = e.getId();
        begin(server, s, k, ultra);
        FormEntity b = embody(server, s);
        if (b != null) PlumeNetwork.near(b, new PlumeNetwork.Fx(PlumeNetwork.HOST, b.getId(), was));
        e.discard();
        if (foe != null && foe.isAlive() && !Arcana.protectedFrom(server, foe)) avenge(server, s, foe.getUUID().toString(), foe instanceof ServerPlayer p ? p.getGameProfile().name() : "#" + foe.getType().getDescriptionId());
        sk.realms.elite.supreme.SupremeService.act(sp, sk.realms.elite.core.Term.NO_AKUMA);
        return Refusal.NONE;
    }

    /** Spoločný začiatok každého akumu: má údel, najprv však ide po tom, kto mu ublížil. */
    private static void begin(MinecraftServer server, Servant s, Akuma k, boolean ultra) {
        s.akuma = k.ordinal() + 1;
        s.ultra = ultra;
        s.magic = true;
        s.purpose = true;
        s.clock = Minds.day(server);
        s.order = (k == Akuma.PAV ? Reign.Order.FOLLOW : Reign.Order.LIVE).ordinal();
        reign(server).add(s);
        reign(server).offered = true;
        dirty(server);
    }

    private static void avenge(MinecraftServer server, Servant s, String who, String name) {
        s.foe = who;
        s.foeName = name;
        order(server, s, s.demon().aims() ? Reign.Order.USE : Reign.Order.ATTACK, who, name);
        report(server, s, "avenge", Folk.name(name));
    }

    /** Obeť spojenia stojí a okolie nevníma. */
    public static void daze(LivingEntity e) { Arcana.still(e, 2); }

    /** Človek, ktorého myseľ už patrí zakladateľovi, sa premení a ide si vyrovnať účty. */
    static Servant akuma(ServerPlayer sp, Folk.Person person, Akuma k, int piece, int freedom, boolean ultra) {
        MinecraftServer server = sp.level().getServer();
        UUID who = person.id();
        Servant s = new Servant();
        s.person = who.toString();
        s.name = person.name();
        s.female = person.female();
        s.age = person.age();
        s.piece = piece;
        s.freedom = freedom;
        place(server, s, sp);
        Folk.Where w = Folk.where(server, who);
        Entity was = w == null || w.body() instanceof ServerPlayer ? null : w.body();
        begin(server, s, k, ultra);
        Minds.away(server, who, true);
        FormEntity b = embody(server, s);
        if (b != null) {
            // Klient ešte vidí človeka, z ktorého hmota vyrastie; server ho v tej istej chvíli odstráni.
            if (was != null) PlumeNetwork.near(b, new PlumeNetwork.Fx(PlumeNetwork.HOST, b.getId(), was.getId()));
            EliteNetwork.near(b, new EliteNetwork.Swarm(b.getId()));
        }
        if (was != null) was.discard();
        Mind.Feeling worst = null;
        long day = Minds.day(server);
        for (Mind.Feeling f : Minds.of(server, who).felt(day)) if (!f.emotion.good && !f.about.isEmpty() && !f.about.equals(s.person) && (worst == null || f.at(day) > worst.at(day))) worst = f;
        ServerPlayer lord = founder(server);
        if (worst != null && (lord == null || !worst.about.equals(lord.getUUID().toString()))) {
            s.target = worst.about;
            boolean known = aim(server, s) != null;
            s.target = "";
            if (known) avenge(server, s, worst.about, worst.who.isEmpty() ? "?" : worst.who);
        }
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
        if (w.body() instanceof Person p) s.stage = Math.max(1, p.stage());
        at(s, level, w.body() != null ? w.body().position() : Vec3.atBottomCenterOf(w.pos()));
    }

    static void at(Servant s, ServerLevel level, Vec3 p) {
        s.level = id(level);
        s.x = s.px = p.x;
        s.y = s.py = p.y;
        s.z = s.pz = p.z;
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
                    Arcana.burst(p.level(), Act.PERO, item.getX(), item.getY() + 0.2, item.getZ(), 3, 0.15);
                    item.discard();
                } else if (!stack.has(ReignContent.LINK.get())) item.setItem(stack);
            }
            if (!gone) continue;
            Arcana.burst(p.level(), Act.PERO, p.getX(), p.getY() + 1, p.getZ(), 5, 0.3);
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
        Arcana.burst(level, blue || amok ? Act.CREPINA_MODRA : Act.CREPINA, at.x, at.y, at.z, 9, 0.3);
        Servant s = live;
        if (s == null || !s.valid(l.serial())) return;
        s.shatter();
        dirty(server);
        if (s.senti > 0) report(server, s, "unheld");
        else if (s.being) end(server, s, Map.of());
        else report(server, s, "broken", Reign.GRACE / 60);
    }

    /** Klik na telo: Argos si otvorí okno, cudzí hráč skúša slabinu. */
    static void touch(ServerPlayer sp, FormEntity body) {
        MinecraftServer server = sp.level().getServer();
        Servant s = reign(server).servant(body.servant);
        if (s == null || s.ruled() && Sentis.touch(sp, s)) return;
        // Na svojom pávovi Argos letí; okno má so zakrádaním.
        if (EliteService.acting(sp) && s.is(Akuma.PAV) && !sp.isShiftKeyDown() && !body.down() && !body.isVehicle() && sp.startRiding(body)) return;
        if (EliteService.acting(sp)) ReignMenu.open(sp, s);
        else if (s.being && !s.ruled() && s.body() == Reign.Form.HUMAN) sk.realms.economy.menu.PersonMenu.open(sp, s.uuid());
    }

    // ------------------------------------------------------------------ koniec

    /** Čo spraviť so spomienkou z obdobia posadnutia. */
    public static final int KEEP = 0, ERASE = 1, ALTER = 2;

    /**
     * Ukončí spojenie. Akumovi mora zahynie a človek žije ďalej, tvor je zase tvorom; {@code memories} hovorí, čo z posadnutia ostane (číslo spomienky,
     * 0 = všetky ostatné). Bytosť zanikne celá a jej motýľ odletí na slobodu.
     */
    public static void end(MinecraftServer server, Servant s, Map<Integer, Integer> memories) {
        Reign r = reign(server);
        if (!r.servants.contains(s)) return;
        if (r.away != null && r.away.servant == s.id) Possession.back(server);
        ServerLevel level = level(server, s.level);
        FormEntity body = BODIES.get(s.id);
        Vec3 at = body == null ? new Vec3(s.x, s.y, s.z) : body.position();
        if (s.ruled()) Sentis.release(server, s);
        remove(s, true);
        r.servants.remove(s);
        dirty(server);
        boolean here = level != null && level.isLoaded(BlockPos.containing(at));
        if (s.senti > 0) {
            Minds.gone(server, s.uuid());
            if (here) {
                Arcana.burst(level, Act.PERO, at.x, at.y + 1, at.z, 12, 0.6);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.6F, 0.6F);
            }
            report(server, s, s.loan ? "dissolved" : "feather");
            return;
        }
        if (s.akuma > 0 && s.being) {
            back(server, s, level == null ? founder(server) == null ? null : founder(server).level() : level, at);
            if (here) freed(level, at);
            report(server, s, "freed");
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
                Arcana.burst(level, Act.MORA, at.x, at.y + 1, at.z, 10, 0.4);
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
        if (here) freed(level, at);
        report(server, s, "freed");
    }

    private static void freed(ServerLevel level, Vec3 at) {
        Arcana.burst(level, Act.MORA_BIELA, at.x, at.y + 1, at.z, 7, 0.3);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.CANDLE_EXTINGUISH, SoundSource.PLAYERS, 1, 0.7F);
    }

    /** Tvor sa vráti presne taký, aký bol, len tam, kde akuma skončil. */
    private static void back(MinecraftServer server, Servant s, @Nullable ServerLevel level, Vec3 at) {
        if (level == null || s.beast.isEmpty()) return;
        try {
            var in = net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), net.minecraft.nbt.TagParser.parseCompoundFully(s.beast));
            net.minecraft.world.entity.EntityType.create(in, level, EntitySpawnReason.LOAD).ifPresent(e -> {
                e.snapTo(at.x, at.y, at.z, e.getYRot(), 0);
                e.setDeltaMovement(Vec3.ZERO);
                level.addFreshEntity(e);
            });
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Tvora z akumu {} sa nepodarilo vrátiť", s.id, e);
        }
    }

    /** Človek zomrel alebo navždy odišiel, spojenie nemá koho držať. */
    static void gone(MinecraftServer server, UUID who) {
        Servant s = reign(server).of(who);
        if (s == null || s.being) return;
        if (s.ruled()) Sentis.release(server, s);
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
        b.show(s.is(sk.realms.elite.core.Senti.BEHEMOTH) || s.is(sk.realms.elite.core.Senti.THEATRE) ? s.count > 0 ? 1 : 0 : s.look, s.stage);
        b.female(s.female);
        b.setCustomName(s.akuma > 0 ? Component.translatable(s.kind().tag()) : s.is(sk.realms.elite.core.Senti.SENTIDOUBLE) && !s.told.isEmpty() ? Folk.name(s.toldName) : name(s));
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
        b.show(s.look, s.stage);
        b.female(s.female);
        shape(b, s);
        b.setNoAi(true);
        b.setSilent(true);
        b.setInvulnerable(true);
        return b;
    }

    /** Sila, zdravie a veľkosť podľa záznamu. */
    static void shape(FormEntity b, Servant s) {
        set(b, Attributes.MAX_HEALTH, s.maxHealth());
        if (s.ruled()) {
            sk.realms.elite.core.Kind k = s.kind();
            set(b, Attributes.ATTACK_DAMAGE, s.damage() * (100 + s.grown) / 100.0);
            set(b, Attributes.MOVEMENT_SPEED, 0.32 * k.speed() / 100.0);
            set(b, Attributes.KNOCKBACK_RESISTANCE, k.width() > 1.7F ? 1 : 0.3);
            set(b, Attributes.SCALE, (100 + s.grown) / 100.0);
            b.refreshDimensions();
            return;
        }
        set(b, Attributes.ATTACK_DAMAGE, s.damage() * (100 + s.grown) / 100.0);
        set(b, Attributes.MOVEMENT_SPEED, 0.32 * s.body().speed / 100.0);
        set(b, Attributes.SCALE, s.size * (100 + s.grown) / 10000.0);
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
        if (s.ruled()) Sentis.hurt(b.level().getServer(), s, by instanceof LivingEntity l ? l : null);
        // Pravidlo ho mohlo práve oslobodiť. Absolútne poslušný sa bez rozkazu nebráni.
        if (b.isRemoved()) return;
        if ((s.freedom > 0 || s.akuma > 0) && by instanceof LivingEntity l && !friend(b, l) && b.getTarget() == null) b.setTarget(l);
        dirty(b.level().getServer());
    }

    /** Porážka: chvíľu kľačí a vstane. V boji nezomrie nikto z nich, akumu ukončí len jeho slabina. */
    static void beaten(FormEntity b, @Nullable Entity by) {
        Servant s = of(b);
        if (s == null) return;
        if (s.ruled() && Sentis.beaten(b.level().getServer(), s, by instanceof LivingEntity l ? l : null)) return;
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
        report(b.level().getServer(), s, "beaten");
        dirty(b.level().getServer());
    }

    // ------------------------------------------------------------------ rozkazy

    /** Vydá rozkaz. Kto má veľa vlastnej vôle, neublíži tomu, koho má rád. */
    public static Refusal order(MinecraftServer server, Servant s, Reign.Order o, String target, String targetName) {
        if (s.driven) return Refusal.BUSY;
        if (o.aims() && target.isEmpty()) return Refusal.NO_TARGET;
        if (o.aims() && target.equals(s.person)) return Refusal.NO_TARGET;
        if (s.halted) return Refusal.HALTED;
        if (o == Reign.Order.USE && !s.ruled()) return Refusal.NO_POWER;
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
        Curses.tick(server);
        Patches.tick(server);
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
        if (r.servants.isEmpty()) return;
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
            if (second && s.ruled()) Sentis.second(server, s, day);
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
        if (second && now % 200 == 0) dirty(server);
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
        else if (s.command() == Reign.Order.USE && s.ruled() && s.kind().distant()) Sentis.fulfil(server, s, aim(server, s));
    }

    /** Koho nasleduje: toho, komu zakladateľ zveril velenie, inak zakladateľa. */
    static @Nullable ServerPlayer master(MinecraftServer server, Servant s) {
        ServerPlayer d = s.deputy.isEmpty() ? null : server.getPlayerList().getPlayer(UUID.fromString(s.deputy));
        return d != null ? d : founder(server);
    }

    private static void act(MinecraftServer server, Servant s, FormEntity b) {
        ServerLevel level = (ServerLevel) b.level();
        LivingEntity foe = b.getTarget();
        if (foe != null && (!foe.isAlive() || friend(b, foe) || foe.distanceToSqr(b) > 64 * 64)) b.setTarget(foe = null);
        if (s.ruled() && Sentis.moves(s)) return;
        // Akuma v boji používa svoju moc sám.
        if (s.akuma > 0 && foe != null && s.kind().aims() && s.command() != Reign.Order.USE && s.rest[0] <= 0 && b.distanceToSqr(foe) < 14 * 14) Sentis.trial(server, s, foe);
        // Osedlaného páva vedie Argos.
        if (b.isRemoved() || b.isVehicle()) return;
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
                } else if (s.command() == Reign.Order.USE) {
                    b.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, a.at.add(0, 1, 0));
                    Sentis.fulfil(server, s, a);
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
            if (a == null || a.body == null || a.level != b.level() || a.at.distanceToSqr(b.position()) > 32 * 32 || s.rest[0] > 0 || !s.ruled() || a.body instanceof ServerPlayer sp && EliteService.founder(sp)) continue;
            Sentis.trial(server, s, a.body);
            report(server, s, "grudge", Folk.name(f.who.isEmpty() ? "?" : f.who));
            return;
        }
    }

    static void walk(FormEntity b, Vec3 to, double speed) {
        if (b.flies()) to = to.add(0, 4, 0);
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
                Arcana.burst(level, Act.MORA, b.getX(), b.getY() + 1, b.getZ(), 7, 0.3);
                b.getNavigation().stop();
                b.teleportTo(at.x, at.y, at.z);
                Arcana.burst(level, Act.MORA, at.x, at.y + 1, at.z, 7, 0.3);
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
