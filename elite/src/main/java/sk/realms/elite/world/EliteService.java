package sk.realms.elite.world;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Order;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.trial.Trial;

/** Všetko, čo zakladateľ robí vo svete: premena hmyzu, palica a vlastná premena v kŕdli. O všetkom rozhoduje server. */
public final class EliteService {
    /** Dĺžka premeny v tikoch a okamih, keď je kŕdeľ najhustejší a podoba sa vymení. */
    public static final int CHANGE_TICKS = 34, FLIP_TICK = 17;
    private static final Identifier POWER = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "magic_form");
    /** Bežiace premeny: hráč a tik servera, v ktorom začala. Neukladá sa; podoba sa prepne naraz. */
    private static final Map<UUID, Integer> CHANGING = new HashMap<>();

    /** Finančné domy, v ktorých má zakladateľ výsadné meno (docs/elite/03). */
    public static final java.util.Set<sk.realms.economy.core.company.CompanyType> FINANCE = java.util.EnumSet.of(
            sk.realms.economy.core.company.CompanyType.BANK, sk.realms.economy.core.company.CompanyType.INSURANCE, sk.realms.economy.core.company.CompanyType.INVESTMENT_COMPANY);
    /** Elita načítaného sveta pre miesta, kde server nie je po ruke (výsadné meno v Economy). */
    private static volatile @Nullable Order live;

    private EliteService() {
    }

    /** Výhody vo finančnom sektore má len zakladateľ; lacnejší úver každý, kto v Elite sedí. */
    public static void prestige() {
        sk.realms.economy.api.Prestige.setSource(new sk.realms.economy.api.Prestige.Source() {
            @Override
            public boolean finance(String owner) {
                Order o = live;
                return o != null && owner.equals(o.seats.get(0));
            }

            @Override
            public String pressName() { return "EliNews"; }

            @Override
            public boolean trade(String owner) {
                Order o = live;
                return o != null && o.seats.contains(owner);
            }
        });
    }

    public static Order order(MinecraftServer server) { return EliteSavedData.get(server).order(); }

    public static void dirty(MinecraftServer server) { EliteSavedData.get(server).setDirty(); }

    public static boolean founder(ServerPlayer sp) { return order(sp.level().getServer()).isFounder(sp.getUUID()); }

    /** Zakladateľ, ktorý je práve sám sebou. Kým skúša iného člena, jeho vlastná moc spí. */
    public static boolean acting(ServerPlayer sp) { return order(sp.level().getServer()).acts(sp.getUUID(), 0); }

    public static Order.@Nullable Member member(ServerPlayer sp) { return order(sp.level().getServer()).member(sp.getUUID()); }

    public static boolean magic(ServerPlayer sp) {
        Order.Member m = member(sp);
        return acting(sp) && m != null && m.magic;
    }

    public static void reset() {
        CHANGING.clear();
        live = null;
    }

    private static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite." + key, args)); }

    // ------------------------------------------------------------------ zakladateľ

    /** Operátor určí zakladateľa; dostane palicu. */
    public static Order.Refusal appoint(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Order.Refusal r = order(server).appoint(sp.getUUID());
        if (r != Order.Refusal.NONE) return r;
        dirty(server);
        gear(sp);
        Press.sendAll(server);
        sp.sendSystemMessage(Component.translatable("realms_elite.appointed"));
        return r;
    }

    public static Order.Refusal dismiss(MinecraftServer server) {
        Order o = order(server);
        sk.realms.elite.reign.ReignService.dissolve(server);
        UUID was = o.founder();
        if (o.trial > 0) Trial.stop(server);
        Order.Refusal r = o.dismiss();
        if (r != Order.Refusal.NONE) return r;
        dirty(server);
        ServerPlayer sp = was == null ? null : server.getPlayerList().getPlayer(was);
        Press.dismissed(server, was);
        if (sp != null) {
            Press.send(sp);
            CHANGING.remove(was);
            apply(sp, false, 0);
            gear(sp);
        }
        return r;
    }

    /** Palica a vejár patria k podobe: má ich len po premene a v Astráli. */
    public static boolean armed(ServerPlayer sp) { return acting(sp) && (magic(sp) || sk.realms.elite.astral.AstralService.inside(sp)); }

    /** Po premene mu palica a vejár pristanú v rukách, bez podoby sa rozplynú. */
    public static void gear(ServerPlayer sp) {
        var inv = sp.getInventory();
        if (!armed(sp)) {
            for (int i = 0; i < inv.getContainerSize(); i++) if (gear(inv.getItem(i))) inv.removeItemNoUpdate(i);
            if (gear(sp.containerMenu.getCarried())) sp.containerMenu.setCarried(ItemStack.EMPTY);
            return;
        }
        if (!inv.contains(s -> s.is(EliteContent.CANE.get()))) {
            ItemStack stack = new ItemStack(EliteContent.CANE.get());
            if (sp.getMainHandItem().isEmpty()) sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            else inv.add(stack);
        }
        fan(sp);
    }

    public static boolean gear(ItemStack s) { return s.is(EliteContent.CANE.get()) || s.is(EliteContent.FAN.get()); }

    /** Privolá palicu, ak ju zakladateľ pri sebe nemá. */
    /** Vráti kľúč odpovede: volá sa z okna, správa nad výbavou by za ním nebola vidieť. */
    public static String cane(ServerPlayer sp) {
        if (!acting(sp)) return "";
        if (!armed(sp)) return "realms_elite.cane.change";
        if (sp.getInventory().contains(s -> s.is(EliteContent.CANE.get()))) return "realms_elite.cane.have";
        ItemStack stack = new ItemStack(EliteContent.CANE.get());
        if (!sp.getInventory().add(stack)) sp.drop(stack, false);
        return "realms_elite.cane.called";
    }

    /** Pri premene mu vejár pristane v ľavej ruke; keď je plná, ostane v batohu. */
    private static void fan(ServerPlayer sp) {
        var inv = sp.getInventory();
        if (sp.getOffhandItem().is(EliteContent.FAN.get())) return;
        ItemStack fan = ItemStack.EMPTY;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(EliteContent.FAN.get())) {
            if (!sp.getOffhandItem().isEmpty()) return;
            fan = inv.removeItemNoUpdate(i);
            break;
        }
        if (fan.isEmpty()) fan = new ItemStack(EliteContent.FAN.get());
        if (sp.getOffhandItem().isEmpty()) sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, fan);
        else inv.add(fan);
    }

    // ------------------------------------------------------------------ hmyz

    /** Klik na hmyz: divý sa zakladateľovým dotykom premení na jeho, vlastný vojde do palice v ruke. */
    public static boolean touch(ServerPlayer sp, InsectEntity insect) {
        if (!acting(sp)) return false;
        MinecraftServer server = sp.level().getServer();
        ServerLevel level = sp.level();
        // Motýle sú už len ozdoba sveta, moc nesú mory.
        if (!insect.owned() && insect.kind() != Order.MOTH) {
            say(sp, "insect.plain");
            return true;
        }
        if (!insect.owned()) {
            insect.claim(sp.getUUID());
            member(sp).changed++;
            member(sp).seen |= 1 << Order.piece(insect.kind(), insect.species());
            dirty(server);
            // Akuma sa rozžiari fialovo, amok ružovo.
            sk.realms.elite.reign.Arcana.burst(level, insect.kind() == Order.MOTH ? sk.realms.elite.reign.Act.MORA : sk.realms.elite.reign.Act.PERO, insect.getX(), insect.getY() + 0.3, insect.getZ(), 4, 0.2);
            level.playSound(null, insect.getX(), insect.getY(), insect.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1, 1.4F);
            say(sp, insect.kind() == Order.MOTH ? "insect.moth" : "insect.butterfly", insect.getTypeName());
            return true;
        }
        if (!sp.getUUID().equals(insect.owner())) return false;
        if (!sp.getMainHandItem().is(EliteContent.CANE.get())) {
            say(sp, "cane.need");
            return true;
        }
        Order.Refusal r = order(server).store(sp.getUUID(), insect.piece());
        if (r == Order.Refusal.FULL) {
            say(sp, "cane.full", Order.CANE);
            return true;
        }
        dirty(server);
        insect.discard();
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BAT_TAKEOFF, SoundSource.PLAYERS, 0.3F, 1.8F);
        say(sp, "cane.count", member(sp).cane.size(), Order.CANE);
        return true;
    }

    /** Vypustí z palice naposledy vložený kus. */
    public static @Nullable InsectEntity release(ServerPlayer sp) {
        if (!acting(sp)) return null;
        MinecraftServer server = sp.level().getServer();
        int piece = order(server).release(sp.getUUID());
        if (piece < 0) {
            say(sp, "cane.empty");
            return null;
        }
        dirty(server);
        InsectEntity e = (Order.kind(piece) == Order.MOTH ? EliteContent.MOTH : EliteContent.BUTTERFLY).get().create(sp.level(), EntitySpawnReason.MOB_SUMMONED);
        if (e == null) return null;
        e.snapTo(sp.getX(), sp.getEyeY() - 0.2, sp.getZ(), sp.getYRot(), 0);
        e.bred(piece);
        e.claim(sp.getUUID());
        sp.level().addFreshEntity(e);
        say(sp, "cane.count", member(sp).cane.size(), Order.CANE);
        return e;
    }

    // ------------------------------------------------------------------ premena zakladateľa

    public static boolean changing(ServerPlayer sp) { return CHANGING.containsKey(sp.getUUID()); }

    /** Spustí premenu v kŕdli (do magickej podoby aj späť). */
    public static Order.Refusal change(ServerPlayer sp) {
        if (!acting(sp)) {
            sk.realms.elite.reign.Plumes.unmute(sp);
            return Trial.change(sp);
        }
        // Mimo vlastného tela ho ten istý kláves vráti doň.
        if (sk.realms.elite.reign.Possession.key(sp) || sk.realms.elite.astral.Meeting.key(sp)) return Order.Refusal.NONE;
        if (changing(sp)) return Order.Refusal.BUSY;
        MinecraftServer server = sp.level().getServer();
        // Spiaca premena ho nepustí do podoby, späť do civilu vždy.
        if (!magic(sp) && sk.realms.elite.supreme.SupremeService.blocked(sp, sk.realms.elite.core.Supreme.CHANGE)) return Order.Refusal.BUSY;
        sk.realms.elite.supreme.SupremeService.changed(sp);
        CHANGING.put(sp.getUUID(), server.getTickCount());
        EliteNetwork.around(sp, new EliteNetwork.Swarm(sp.getId()));
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BAT_TAKEOFF, SoundSource.PLAYERS, 0.8F, 1.5F);
        return Order.Refusal.NONE;
    }

    public static Order.Refusal look(ServerPlayer sp, int look) {
        MinecraftServer server = sp.level().getServer();
        Order.Refusal r = order(server).look(sp.getUUID(), look);
        if (r != Order.Refusal.NONE) return r;
        dirty(server);
        if (magic(sp)) apply(sp, true, look);
        return r;
    }

    /** Astrálna podoba: vidno ju len v Astráli, silu nemení. */
    public static Order.Refusal spirit(ServerPlayer sp, int spirit) {
        MinecraftServer server = sp.level().getServer();
        Order.Refusal r = order(server).spirit(sp.getUUID(), spirit);
        if (r != Order.Refusal.NONE) return r;
        dirty(server);
        restore(sp);
        return r;
    }

    /** Podoba, ktorú má vidieť okolie; −1 = obyčajný hráč. V Astráli má zakladateľ vždy astrálnu. */
    public static int shown(ServerPlayer sp) {
        if (!acting(sp)) return Trial.look(sp);
        if (sk.realms.elite.reign.Possession.away(sp)) return sk.realms.elite.reign.Possession.look(sp);
        Order.Member m = member(sp);
        if (m == null) return -1;
        return sk.realms.elite.astral.AstralService.inside(sp) ? Order.model(true, m.spirit) : m.magic ? Order.model(false, m.look) : -1;
    }

    public static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (live == null) live = order(server);
        for (Iterator<Map.Entry<UUID, Integer>> it = CHANGING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> e = it.next();
            ServerPlayer sp = server.getPlayerList().getPlayer(e.getKey());
            int age = now - e.getValue();
            if (sp == null || age > CHANGE_TICKS) {
                it.remove();
                continue;
            }
            if (age == FLIP_TICK) flip(sp);
        }
        // Bez podoby v batohu nič neostane, ani keď ju stratil v cudzom okne alebo si ju vybral z tvorivého režimu.
        if (now % 20 == 0) {
            UUID f = order(server).founder();
            ServerPlayer sp = f == null ? null : server.getPlayerList().getPlayer(f);
            if (sp != null && !armed(sp)) gear(sp);
        }
        // Magická podoba: bežná regenerácia primeraná postaveniu, pol srdca za dve sekundy.
        if (now % 40 == 0) {
            UUID f = order(server).founder();
            ServerPlayer sp = f == null ? null : server.getPlayerList().getPlayer(f);
            if (sp != null && magic(sp) && sp.isAlive() && sp.getHealth() < sp.getMaxHealth()) sp.heal(1);
        }
    }

    private static void flip(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        if (order(server).flip(sp.getUUID()) != Order.Refusal.NONE) return;
        dirty(server);
        Order.Member m = member(sp);
        apply(sp, m.magic, m.look);
        gear(sp);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.8F, m.magic ? 0.8F : 1.2F);
        // Ostatným hra oznámi, že odišiel alebo prišiel; kto premenu videl na vlastné oči, vie svoje.
        Component note = Component.translatable(m.magic ? "multiplayer.player.left" : "multiplayer.player.joined", sp.getDisplayName()).withStyle(net.minecraft.ChatFormatting.YELLOW);
        for (ServerPlayer other : server.getPlayerList().getPlayers()) if (other != sp) other.sendSystemMessage(note);
    }

    /** Podoba a sila podľa stavu; volá sa aj po prihlásení a oživení. */
    public static void apply(ServerPlayer sp, boolean magic, int look) { apply(sp, magic, look, acting(sp) ? shown(sp) : magic ? look : -1); }

    /** Sila zakladateľa a podoba, ktorú vidí okolie (pri skúšaní iného člena je cudzia a bez jeho sily). */
    public static void apply(ServerPlayer sp, boolean magic, int look, int shown) {
        power(sp, Attributes.MAX_HEALTH, magic ? 20 : 0, AttributeModifier.Operation.ADD_VALUE);
        power(sp, Attributes.ARMOR, magic ? 8 : 0, AttributeModifier.Operation.ADD_VALUE);
        power(sp, Attributes.ATTACK_DAMAGE, magic ? 4 : 0, AttributeModifier.Operation.ADD_VALUE);
        power(sp, Attributes.KNOCKBACK_RESISTANCE, magic ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
        power(sp, Attributes.MOVEMENT_SPEED, magic ? 0.15 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (sp.getHealth() > sp.getMaxHealth()) sp.setHealth(sp.getMaxHealth());
        EliteNetwork.look(sp, shown);
    }

    private static void power(ServerPlayer sp, Holder<Attribute> attribute, double amount, AttributeModifier.Operation op) {
        AttributeInstance a = sp.getAttribute(attribute);
        if (a == null) return;
        a.removeModifier(POWER);
        if (amount != 0) a.addOrUpdateTransientModifier(new AttributeModifier(POWER, amount, op));
    }

    /** Po prihlásení alebo oživení vráti silu a podobu podľa záznamu. */
    public static void restore(ServerPlayer sp) {
        if (!founder(sp)) {
            Trial.restore(sp);
            return;
        }
        Order.Member m = member(sp);
        if (m == null) return;
        if (acting(sp)) apply(sp, m.magic, m.look);
        else Trial.show(sp);
        gear(sp);
    }

    /** Dočasné pravidlo, kým zakladateľ nerozhodne o smrti: po smrti je späť v civilnej podobe. */
    public static void died(ServerPlayer sp) {
        Order.Member m = member(sp);
        if (!acting(sp) || m == null || !m.magic) return;
        m.magic = false;
        dirty(sp.level().getServer());
        CHANGING.remove(sp.getUUID());
        apply(sp, false, m.look);
        gear(sp);
    }
}
