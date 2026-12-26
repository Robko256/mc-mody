package sk.realms.elite.reign;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Note;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.core.Senti;
import sk.realms.elite.world.EliteService;

/**
 * Spoločný život amokov (docs/elite/12-amoky.md) a akumov (13-akumovia.md): vznik z pierka, kto im velí, rozkazy, údel a zastavenie. Čo
 * ktorý vie, je v {@link Amok}. Slabina amoka len zastaví a zruší ho iba zakladateľ; akumu ukončí a hostiteľ je voľný.
 */
public final class Sentis {
    private Sentis() {
    }

    static void reset() {
        AmoksWild.reset();
        Beasts.reset();
        Curses.reset();
    }

    // ------------------------------------------------------------------ vznik

    /** Pierko vošlo do predmetu a amok z neho vystúpil. */
    static Servant create(ServerPlayer sp, Senti k, Vec3 at) {
        MinecraftServer server = sp.level().getServer();
        Servant s = new Servant();
        s.being = s.magic = s.loan = true;
        s.senti = k.ordinal() + 1;
        s.person = UUID.randomUUID().toString();
        s.name = "#realms_elite.senti." + k.key();
        s.form = Reign.Form.GUARD.ordinal();
        s.anchor = Reign.LOOSE;
        s.order = (k == Senti.RED_MOON ? Reign.Order.FOLLOW : Reign.Order.GUARD).ordinal();
        s.clock = Minds.day(server);
        if (k == Senti.RED_MOON) s.grown = AmoksAbyss.RedMoon.SMALL;
        ReignService.at(s, sp.level(), at);
        ReignService.reign(server).add(s);
        ReignService.reign(server).created = true;
        ReignService.embody(server, s);
        ServerLevel level = sp.level();
        Arcana.ring(level, at.add(0, k.height / 4, 0), Act.PERO, 2.5 + k.width / 2);
        Arcana.burst(level, Act.PERO, at.x, at.y + 1, at.z, 10, 0.6);
        Arcana.sound(level, at, SoundEvents.EVOKER_PREPARE_SUMMON, 1, 1.3F);
        ReignService.dirty(server);
        return s;
    }

    /** Predmet s pierkom: ostane tým, čím bol, len ho spoznať podľa modrého mena a znaku. */
    static ItemStack bind(ItemStack thing, Servant s) {
        ItemStack out = thing.copyWithCount(1);
        out.set(ReignContent.LINK.get(), new AnchorItem.Link(s.id, s.serial));
        out.set(DataComponents.MAX_STACK_SIZE, 1);
        return out;
    }

    /** Pierko preskočí do inej veci: starý predmet je zase obyčajný a amok príde. */
    static void rebind(MinecraftServer server, Servant s) {
        s.serial++;
        s.anchor = Reign.LOOSE;
        s.deputy = s.deputyName = "";
        ReignService.dirty(server);
    }

    /** Svet z čias pätnástich sentimonštier: koho držali, je voľný, a ony zmiznú. */
    static void migrate(MinecraftServer server) {
        Reign r = ReignService.reign(server);
        // Dvanásť agentov z čias pred akumami: sú zase sami sebou.
        for (Servant s : List.copyOf(r.servants)) if (!s.being && s.akuma == 0) ReignService.end(server, s, Map.of());
        if (r.amoks) return;
        r.amoks = true;
        for (Servant s : List.copyOf(r.servants)) {
            if (s.senti == 0) continue;
            for (String id : s.held) try {
                UUID who = UUID.fromString(id);
                Minds.away(server, who, false);
                if (Minds.of(server, who).grip != null && Minds.of(server, who).grip.power.startsWith("realms_elite.senti.")) Minds.unbind(server, who);
            } catch (IllegalArgumentException e) {
                continue;
            }
            Plumes.uncell(server, s.id);
            r.servants.remove(s);
        }
        ReignService.dirty(server);
    }

    // ------------------------------------------------------------------ kto velí

    /** Amok, ktorého pierko je v tomto predmete. */
    public static @Nullable Servant linked(MinecraftServer server, ItemStack stack) {
        AnchorItem.Link l = stack.get(ReignContent.LINK.get());
        Servant s = l == null ? null : ReignService.reign(server).servant(l.servant());
        return s != null && s.senti > 0 && s.valid(l.serial()) ? s : null;
    }

    /** Prvý amok, ktorého predmet má hráč pri sebe; vec v ruke má prednosť. */
    static @Nullable Servant carried(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Servant s = linked(server, sp.getMainHandItem());
        for (int i = 0; s == null && i < sp.getInventory().getContainerSize(); i++) s = linked(server, sp.getInventory().getItem(i));
        return s;
    }

    /** Velí ten, kto má predmet v batohu. Argos vie veliť vždy, aj keď ho má niekto iný. */
    static void holders(MinecraftServer server) {
        Reign r = ReignService.reign(server);
        if (r.servants.isEmpty()) return;
        Map<Integer, ServerPlayer> has = new java.util.HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            Servant s = p.getInventory().getItem(i).has(ReignContent.LINK.get()) ? linked(server, p.getInventory().getItem(i)) : null;
            if (s != null && (!has.containsKey(s.id) || EliteService.founder(p))) has.put(s.id, p);
        }
        for (Servant s : r.servants) {
            if (s.senti == 0) continue;
            ServerPlayer p = has.get(s.id);
            String who = p == null || EliteService.founder(p) ? "" : p.getUUID().toString();
            // Kto len odišiel z hry, predmet má stále pri sebe.
            if (who.equals(s.deputy) || p == null && !s.deputy.isEmpty() && server.getPlayerList().getPlayer(UUID.fromString(s.deputy)) == null) continue;
            s.deputy = who;
            s.deputyName = who.isEmpty() ? "" : p.getGameProfile().name();
            if (!who.isEmpty()) {
                ReignService.report(server, s, "holder", s.deputyName);
                Amok.say(p, "mine", ReignService.name(s));
            }
            ReignService.dirty(server);
        }
    }

    // ------------------------------------------------------------------ rozkazy

    /** Klik s predmetom v ruke: na koho alebo kam sa díva, tam amok pôjde; v zakrádaní ho len nasleduje. */
    static void order(ServerPlayer sp, Servant s) {
        MinecraftServer server = sp.level().getServer();
        Refusal r;
        LivingEntity seen = sp.isShiftKeyDown() ? null : Possession.target(sp, 48);
        if (seen instanceof FormEntity f && f.servant != 0) seen = null;
        if (sp.isShiftKeyDown()) r = ReignService.order(server, s, Reign.Order.FOLLOW, "", "");
        else if (seen != null || !s.kind().aims()) r = command(server, s, seen, null);
        else {
            var hit = sp.pick(64, 1, false);
            r = hit.getType() == HitResult.Type.MISS ? Refusal.NO_TARGET : command(server, s, null, BlockPos.containing(hit.getLocation()));
        }
        Amok.chime(sp);
        if (r == Refusal.NONE) Amok.say(sp, "ordered", ReignService.name(s));
        else Plumes.say(sp, r);
    }

    /** Lusknutie toho, kto má predmet v batohu a Argosom nie je. */
    static void snap(ServerPlayer sp, int kind) {
        Servant s = carried(sp);
        if (s == null) return;
        MinecraftServer server = sp.level().getServer();
        PlumeNetwork.around(sp, new PlumeNetwork.Fx(PlumeNetwork.SNAP_FX, sp.getId(), 0));
        Refusal r = kind == Mights.MERCY ? ReignService.order(server, s, Reign.Order.FOLLOW, "", "") : kind == Mights.SNAP_HOLD ? reckoning(server, s) : decree(server, s, Possession.target(sp, 64));
        if (r != Refusal.NONE) Plumes.say(sp, r);
        else if (kind == Mights.SNAP) Plumes.say(sp, "decree", ReignService.name(s));
    }

    /** Rozkaz použiť jeho pravidlo: na niekoho, na miesto, alebo tam, kde práve je. */
    public static Refusal command(MinecraftServer server, Servant s, @Nullable LivingEntity at, @Nullable BlockPos spot) {
        if (s.halted) return Refusal.HALTED;
        if (s.rest[0] > 0) return Refusal.RESTING;
        if (spot != null) s.spot = new int[] {spot.getX(), spot.getY(), spot.getZ()};
        if (at != null && s.kind().aims()) {
            UUID who = at instanceof ServerPlayer ? null : Folk.of(at);
            Folk.Person p = who == null ? null : Folk.find(server, who);
            return ReignService.order(server, s, Reign.Order.USE, (who == null ? at.getUUID() : who).toString(), at instanceof ServerPlayer x ? x.getGameProfile().name() : p != null ? p.name() : "#" + at.getType().getDescriptionId());
        }
        if (!s.kind().aims() || spot != null && Amok.of(s).spots() || at == null && spot == null && Amok.of(s).alone()) {
            ReignService.reign(server).ordered = true;
            return use(server, s, Amok.Aimed.NOBODY);
        }
        if (spot == null) return Refusal.NO_TARGET;
        // Bez cieľa len príde na miesto a čaká.
        Refusal r = ReignService.order(server, s, Reign.Order.GUARD, "", "");
        s.px = spot.getX() + 0.5;
        s.py = spot.getY();
        s.pz = spot.getZ() + 0.5;
        return r;
    }

    /** Akuma neostane pri jednej moci: s tvorom, ktorého mu Argos ukázal, sa aj bije. Koho si podmanil, toho nechá. */
    private static void fight(Servant s, @Nullable LivingEntity at) {
        FormEntity b = ReignService.body(s);
        if (s.akuma > 0 && b != null && at instanceof net.minecraft.world.entity.Mob m && Beasts.is(m) && Beasts.of(m) == null) b.setTarget(m);
    }

    /** Došiel k cieľu. */
    static void fulfil(MinecraftServer server, Servant s, ReignService.@Nullable Aim aim) {
        Refusal r = use(server, s, aimed(server, s.target, aim == null ? null : aim.body()));
        if (s.command() == Reign.Order.USE) ReignService.fulfilled(server, s, r == Refusal.NONE ? "used" : "lost");
        if (r == Refusal.NONE && aim != null) fight(s, aim.body());
    }

    private static Amok.Aimed aimed(MinecraftServer server, String target, @Nullable LivingEntity body) {
        if (body instanceof ServerPlayer p) return new Amok.Aimed(p, null, p);
        UUID who = body == null ? null : Folk.of(body);
        if (who == null && !target.isEmpty()) try {
            who = UUID.fromString(target);
        } catch (IllegalArgumentException e) {
            return Amok.Aimed.NOBODY;
        }
        return new Amok.Aimed(null, who == null || Folk.find(server, who) == null ? null : who, body);
    }

    private static Refusal use(MinecraftServer server, Servant s, Amok.Aimed a) {
        if (s.halted) return Refusal.HALTED;
        if (s.rest[0] > 0) return Refusal.RESTING;
        if (a.body() != null && Arcana.protectedFrom(server, a.body())) return Refusal.NO_TARGET;
        if (a.who() != null && Minds.of(server, a.who()).grip != null && s.note(a.who().toString()) == null) return Refusal.TAKEN;
        Amok.Here c = Amok.Here.of(server, s);
        if (c == null) return Refusal.NO_PLACE;
        if (a.nobody() && s.kind().aims() && !Amok.of(s).alone() && !(s.spot != null && Amok.of(s).spots())) return Refusal.NO_TARGET;
        if (c.body != null && a.body() != null) c.body.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, a.body().getEyePosition());
        Refusal r = Amok.of(s).use(c, a);
        // Na tvora a vo svete bez ľudí musí mať každá moc tiež svoj účinok.
        boolean lonely = Beasts.lonely(r) || s.is(sk.realms.elite.core.Akuma.BLACKOUT);
        if (lonely && Beasts.is(a.body()) && Beasts.use(c, (net.minecraft.world.entity.Mob) a.body())) r = Refusal.NONE;
        else if ((lonely || r == Refusal.NONE) && !s.kind().aims() && Beasts.area(c) > 0) r = Refusal.NONE;
        if (r == Refusal.NONE) {
            fight(s, a.body());
            c.swing();
            // Amok poslúcha hneď, akuma si medzi mocami oddýchne, aby sa mu hrdina vedel ubrániť.
            s.rest[0] = s.senti > 0 ? Math.min(2, Amok.of(s).rest()) : Amok.of(s).rest();
            ReignService.dirty(server);
        }
        return r;
    }

    /** Lusknutie: jeho moc sa spustí hneď tam, kde je. */
    static Refusal decree(MinecraftServer server, Servant s, @Nullable LivingEntity at) { return use(server, s, at instanceof FormEntity ? Amok.Aimed.NOBODY : aimed(server, "", at)); }

    /** Podržané lusknutie: naraz spraví to, čo by s údelom robil celý deň. */
    static Refusal reckoning(MinecraftServer server, Servant s) {
        if (s.halted) return Refusal.HALTED;
        if (s.rest[1] > 0) return Refusal.RESTING;
        Amok.Here c = Amok.Here.of(server, s);
        if (c == null) return Refusal.NO_PLACE;
        Refusal r = Amok.of(s).reckon(c);
        if (!s.is(Senti.RED_MOON) && !s.is(Senti.BEHEMOTH)) Beasts.fate(c, s);
        if (r != Refusal.NONE) return r;
        if (s.akuma > 0) c.grand();
        else c.swing();
        s.rest[1] = s.is(Senti.RED_MOON) ? 0 : s.senti > 0 ? 5 : 60;
        ReignService.dirty(server);
        ServerPlayer sp = ReignService.founder(server);
        if (sp != null) Plumes.say(sp, !s.is(Senti.BEHEMOTH) ? "reckoning" : s.count > 0 ? "giant" : "tamed", ReignService.name(s));
        return Refusal.NONE;
    }

    /** Použije pravidlo hneď na daného tvora, bez chôdze k nemu; len pre skúšky a snímky z hry. */
    public static Refusal trial(MinecraftServer server, Servant s, @Nullable LivingEntity at) { return use(server, s, aimed(server, "", at)); }

    // ------------------------------------------------------------------ údel, zastavenie a koniec

    /** Dá mu údel alebo mu ho vezme. */
    public static Refusal purpose(MinecraftServer server, Servant s) {
        if (!s.ruled()) return Refusal.NO_TARGET;
        if (s.halted) return Refusal.HALTED;
        s.purpose = !s.purpose;
        s.progress = 0;
        s.clock = Minds.day(server);
        ReignService.dirty(server);
        return Refusal.NONE;
    }

    /** Jeden deň s údelom. */
    public static void fate(MinecraftServer server, Servant s) {
        Amok.Here c = Amok.Here.of(server, s);
        if (c == null) return;
        Amok.of(s).fate(c);
        Beasts.fate(c, s);
        ReignService.dirty(server);
    }

    /** Koho držal, je voľný; po jeho moci nič neostane. */
    static void release(MinecraftServer server, Servant s) {
        Amok.Here c = Amok.Here.of(server, s);
        if (c != null) {
            Amok.of(s).release(c);
            for (Note n : List.copyOf(s.notes)) c.free(n);
        }
        s.notes.clear();
        s.told = s.toldName = "";
        s.spot = null;
        s.count = 0;
        Props.clear(s.id);
        Abyss.empty(server, s);
        if (s.akuma == 0) return;
        Patches.clear(server, s.id);
        // Kliatby na hráčoch nenesú meno; kto ich ešte má od iného akumu, dostane ich od neho znova.
        Curses.lift(server);
    }

    /** Niekto našiel jeho slabinu. Amok zastane, akuma sa rozpadne a hostiteľ je zase sám sebou. */
    public static void halt(MinecraftServer server, Servant s) {
        if (s.halted) return;
        if (s.akuma > 0) {
            s.halted = true;
            FormEntity b = ReignService.body(s);
            if (b != null && b.level() instanceof ServerLevel l) {
                Arcana.burst(l, Act.CREPINA, b.getX(), b.getY() + 1, b.getZ(), 12, 0.6);
                Arcana.sound(l, b.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.6F, 0.7F);
                // Kto je pri tom, vidí, čím ho hrdina porazil.
                for (ServerPlayer p : l.players()) if (p.distanceToSqr(b) < 48 * 48) p.sendOverlayMessage(Component.translatable("realms_elite.akuma.cured", ReignService.name(s)));
            }
            ReignService.report(server, s, "cured", Component.translatable(s.kind().tag() + ".weak"));
            ReignService.end(server, s, Map.of());
            return;
        }
        release(server, s);
        s.halted = true;
        s.purpose = false;
        s.progress = 0;
        s.order = Reign.Order.GUARD.ordinal();
        s.target = s.targetName = "";
        s.grown = 0;
        FormEntity b = ReignService.body(s);
        if (b != null) {
            b.show(0, b.stage());
            ReignService.shape(b, s);
            blame(server, s, b);
            b.setTarget(null);
            if (b.level() instanceof ServerLevel l) {
                Arcana.burst(l, Act.CREPINA_MODRA, b.getX(), b.getY() + 1, b.getZ(), 10, 0.5);
                Arcana.sound(l, b.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4F, 0.5F);
            }
        }
        ReignService.report(server, s, "halted", Component.translatable(s.kind().tag() + ".weak"));
        ReignService.dirty(server);
    }

    /** Kto ho zastavil: posledný, kto ho udrel, inak najbližší cudzí hráč. */
    private static void blame(MinecraftServer server, Servant s, FormEntity b) {
        LivingEntity by = b.getLastHurtByMob();
        if (by == null || !by.isAlive() || Arcana.protectedFrom(server, by)) by = ((ServerLevel) b.level()).getNearestPlayer(b.getX(), b.getY(), b.getZ(), 24, p -> p instanceof LivingEntity l && !p.isSpectator() && !Arcana.protectedFrom(server, l));
        UUID who = by == null ? null : by instanceof ServerPlayer || Folk.of(by) == null ? by.getUUID() : Folk.of(by);
        s.foe = who == null ? "" : who.toString();
        s.foeName = by == null ? "" : by.getDisplayName().getString();
    }

    /** Zakladateľ ho zobudí. */
    public static Refusal wake(MinecraftServer server, Servant s) {
        if (s.senti == 0) return Refusal.NO_TARGET;
        s.halted = false;
        s.clock = Minds.day(server);
        ReignService.dirty(server);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ chod

    /** Raz za sekundu. */
    static void second(MinecraftServer server, Servant s, long day) {
        Amok.Here c = Amok.Here.of(server, s);
        if (c == null) return;
        if (s.halted) return;
        if (s.clock < 0) s.clock = day;
        if (s.clock != day) {
            // Po dlhej neprítomnosti dobehne najviac týždeň.
            s.clock = Math.max(s.clock, day - 7);
            while (s.clock < day && !s.halted) {
                s.clock++;
                Amok.of(s).day(c);
                if (s.purpose && !s.halted) {
                    Amok.of(s).fate(c);
                    if (!s.halted) Beasts.fate(c, s);
                }
            }
            ReignService.dirty(server);
        }
        if (s.halted) return;
        Amok.of(s).second(c);
        Props.stand(server, s);
    }

    static void tick(MinecraftServer server) {
        Beasts.tick(server);
        for (Servant s : List.copyOf(ReignService.reign(server).servants)) {
            FormEntity b = !s.ruled() || s.halted ? null : ReignService.body(s);
            if (b != null && !s.driven) Amok.of(s).tick(new Amok.Here(server, s, b, (ServerLevel) b.level()));
        }
    }

    /** Práve sa pohybuje po svojom a rozkazy chôdze naň neplatia. */
    static boolean moves(Servant s) { return Amok.of(s).moves(s); }

    // ------------------------------------------------------------------ čo s ním robia iní

    /** Klik hráča na telo; {@code true} = vybavené. */
    static boolean touch(ServerPlayer sp, Servant s) {
        if (EliteService.acting(sp) || s.halted) return false;
        Amok.Here c = Amok.Here.of(sp.level().getServer(), s);
        if (c == null) return true;
        if (!Amok.of(s).touch(c, sp, sp.getMainHandItem()) && !s.halted) c.tell(sp, "hint");
        return true;
    }

    static void hurt(MinecraftServer server, Servant s, @Nullable LivingEntity by) {
        Amok.Here c = s.halted ? null : Amok.Here.of(server, s);
        if (c != null) Amok.of(s).hurt(c, by);
    }

    static boolean beaten(MinecraftServer server, Servant s, @Nullable LivingEntity by) {
        Amok.Here c = s.halted ? null : Amok.Here.of(server, s);
        return c != null && Amok.of(s).beaten(c, by);
    }

    /** Čo povie cudzí hráč nahlas, počuje každý amok a akuma do tridsiatich dvoch blokov. {@code true} = nikto to nepočul, má zašité ústa. */
    static boolean said(ServerPlayer sp, String text) {
        if (EliteService.founder(sp)) return false;
        if (Curses.gagged(sp)) {
            sp.sendOverlayMessage(Component.translatable("realms_elite.akuma.gagged"));
            return true;
        }
        near(sp, 32, (rule, c) -> rule.heard(c, sp, text));
        return false;
    }

    /** Cudzí hráč niečo postavil. */
    static void placed(ServerPlayer sp, BlockPos at) { if (!EliteService.founder(sp)) near(sp, 48, (rule, c) -> rule.placed(c, sp, at)); }

    /** Každý bdelý amok a akuma do {@code r} blokov od hráča. */
    private static void near(ServerPlayer sp, double r, java.util.function.BiConsumer<Amok, Amok.Here> what) {
        MinecraftServer server = sp.level().getServer();
        for (Servant s : List.copyOf(ReignService.reign(server).servants)) {
            if (!s.ruled() || s.halted || !s.level.equals(ReignService.id(sp.level())) || sp.distanceToSqr(s.x, s.y, s.z) > r * r) continue;
            Amok.Here c = Amok.Here.of(server, s);
            if (c != null) what.accept(Amok.of(s), c);
        }
    }

    /** Trafila ho strela. */
    static void shot(MinecraftServer server, Servant s, @Nullable LivingEntity by) {
        Amok.Here c = !s.ruled() || s.halted ? null : Amok.Here.of(server, s);
        if (c != null) Amok.of(s).shot(c, by);
    }

    /** Táto rana mu neublíži. */
    static boolean immune(MinecraftServer server, Servant s, @Nullable LivingEntity by) {
        Amok.Here c = !s.ruled() || s.halted ? null : Amok.Here.of(server, s);
        return c != null && Amok.of(s).immune(c, by);
    }

    /** Klik na sochu, prízrak alebo väzňa. */
    static void echo(ServerPlayer sp, Echo e) {
        MinecraftServer server = sp.level().getServer();
        Servant s = ReignService.reign(server).servant(e.owner);
        Note n = s == null ? null : s.note(e.person);
        Amok.Here c = n == null ? null : Amok.Here.of(server, s);
        if (c == null) return;
        if (s.is(Senti.MIDAS) && !EliteService.founder(sp) && Amok.of(s).touch(c, sp, sp.getMainHandItem())) return;
        if (EliteService.acting(sp) && n.held) {
            // Koho sa Argos dotkne, toho pustí.
            sp.sendOverlayMessage(Component.translatable("realms_elite.senti.freed", Folk.name(n.name)));
            c.free(n);
        } else Amok.say(sp, "echo." + e.tone(), Folk.name(n.name));
    }

    /** Hercov na javisku sa dá vyrušiť úderom. */
    static void struck(ServerPlayer sp, Echo e) {
        MinecraftServer server = sp.level().getServer();
        Servant s = ReignService.reign(server).servant(e.owner);
        if (s != null && s.is(Senti.THEATRE) && !s.halted && !EliteService.founder(sp)) halt(server, s);
    }

    /** Klik na vec amoka: kufor nájomníka, pierko v bruchu. */
    static void prop(ServerPlayer sp, Prop p) {
        MinecraftServer server = sp.level().getServer();
        Servant s = ReignService.reign(server).servant(p.owner);
        if (s == null || s.halted) return;
        if (EliteService.founder(sp)) {
            Amok.say(sp, "prop." + p.kind());
            return;
        }
        Amok.say(sp, "prop.taken." + p.kind());
        halt(server, s);
    }

    /** Kto niečo zasadí na zajtra, tomu odpočet neverí. */
    static void planted(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Servant s = ReignService.reign(server).of(Senti.DOOMSDAY);
        if (s == null || s.halted || s.count <= 0 || EliteService.founder(sp) || !s.level.equals(ReignService.id(sp.level())) || sp.distanceToSqr(s.x, sp.getY(), s.z) > 64 * 64) return;
        halt(server, s);
    }

    /** Koho si vybral Ripper alebo nad kým krúži Insomnia, ten nezaspí. */
    static boolean sleepless(ServerPlayer sp) {
        Servant s = ReignService.reign(sp.level().getServer()).of(sk.realms.elite.core.Akuma.INSOMNIA);
        if (s != null && !s.halted && s.level.equals(ReignService.id(sp.level())) && sp.distanceToSqr(s.x, sp.getY(), s.z) < 64 * 64 && !EliteService.founder(sp)) return true;
        s = ReignService.reign(sp.level().getServer()).of(Senti.RIPPER);
        return s != null && !s.halted && s.told.equals(sp.getUUID().toString());
    }

    /** Ripper po niekom ide a čaká na druhé lusknutie. */
    static @Nullable Servant hunting(MinecraftServer server) {
        Servant s = ReignService.reign(server).of(Senti.RIPPER);
        return s != null && !s.halted && !s.told.isEmpty() ? s : null;
    }

    /** Druhé lusknutie: Final Cut. */
    static Refusal finish(MinecraftServer server, Servant s) {
        Amok.Here c = Amok.Here.of(server, s);
        return c == null ? Refusal.NO_PLACE : AmoksWild.Ripper.cut(c);
    }

    /** Mesiac, ktorý je pri ňom dosť blízko na lusknutie. */
    static @Nullable Servant moon(MinecraftServer server, ServerPlayer sp) {
        Servant s = ReignService.reign(server).of(Senti.RED_MOON);
        return s != null && !s.halted && s.level.equals(ReignService.id(sp.level())) && sp.distanceToSqr(s.x, sp.getY(), s.z) < 48 * 48 ? s : null;
    }

}
