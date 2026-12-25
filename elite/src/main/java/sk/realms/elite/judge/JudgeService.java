package sk.realms.elite.judge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.TxType;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Offer;
import sk.realms.economy.mind.Trait;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.judge.Judge.Kind;
import sk.realms.elite.judge.Judge.Oath;
import sk.realms.elite.judge.Judge.Party;
import sk.realms.elite.judge.Judge.Penalty;
import sk.realms.elite.judge.Judge.Refusal;
import sk.realms.elite.judge.Judge.State;
import sk.realms.elite.judge.JudgeNetwork.Effect;
import sk.realms.elite.judge.JudgeNetwork.Fx;
import sk.realms.elite.world.Influence;

/**
 * Pozícia Sudcu a prísahy: súhlas strán, zapečatenie, čo sa naozaj stalo a následok. Kruhové moci rieši {@link Edict}.
 * O porušení rozhoduje len udalosť, ktorú hra videla (zásah, platba, odovzdaný tovar, vstup, sadzba dane), nikdy text.
 */
public final class JudgeService {
    public static final String ESCROW = "city:city:oath_escrow";
    /** Ako dlho čaká ponuka na odpoveď hráča a ako blízko musia strany stáť. */
    static final int ANSWER = 20 * 120, NEAR = 16;
    private static final int BLESSING = 24_000;

    /** Ponuka, na ktorú ešte niekto z hráčov neodpovedal. */
    static final class Pending {
        final Oath oath;
        final int until;
        boolean a, b;

        Pending(Oath oath, int until) {
            this.oath = oath;
            this.until = until;
        }

        boolean waits(String who) { return oath.a.id.equals(who) && !a || oath.b.id.equals(who) && !b; }
    }

    private static final List<Pending> OFFERS = new ArrayList<>();
    /** Prečo človek naposledy odmietol prisahať (kľúč dôvodu); ukáže sa Sudcovi. */
    static String reason = "";

    private JudgeService() {
    }

    public static Judge judge(MinecraftServer server) { return JudgeSavedData.get(server).judge(); }

    static void dirty(MinecraftServer server) { JudgeSavedData.get(server).setDirty(); }

    public static boolean is(ServerPlayer sp) { return judge(sp.level().getServer()).is(sp.getUUID()) && !sk.realms.elite.reign.Plumes.muted(sp); }

    public static @Nullable ServerPlayer player(MinecraftServer server) {
        UUID id = judge(server).id();
        return id == null ? null : server.getPlayerList().getPlayer(id);
    }

    static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite.judge." + key, args)); }

    static String key(Refusal r) { return "refusal." + r.name().toLowerCase(java.util.Locale.ROOT); }

    static Refusal refuse(ServerPlayer sp, Refusal r) {
        if (r == Refusal.REFUSED && !reason.isEmpty()) say(sp, "refusal.refused.why", Component.translatable(reason));
        else if (r != Refusal.NONE) say(sp, key(r));
        return r;
    }

    public static long day(MinecraftServer server) { return EconomyService.day(server); }

    static void reset() {
        OFFERS.clear();
        Edict.reset();
    }

    // ------------------------------------------------------------------ pozícia

    public static Refusal appoint(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Refusal r = judge(server).appoint(sp.getUUID());
        if (r != Refusal.NONE) return r;
        dirty(server);
        hud(sp);
        sp.sendSystemMessage(Component.translatable("realms_elite.judge.appointed"));
        return r;
    }

    public static Refusal dismiss(MinecraftServer server) {
        ServerPlayer sp = player(server);
        Edict.stop(server);
        OFFERS.clear();
        Refusal r = judge(server).dismiss();
        if (r != Refusal.NONE) return r;
        dirty(server);
        if (sp != null) hud(sp);
        return r;
    }

    public static void hud(ServerPlayer sp) {
        Judge j = judge(sp.level().getServer());
        JudgeNetwork.send(sp, new JudgeNetwork.Hud(j.is(sp.getUUID()) ? j.selected.ordinal() : -1, Edict.waits(sp), Edict.lasts(sp.level().getServer()), j.active().size()));
    }

    // ------------------------------------------------------------------ strany

    /** Kto je táto bytosť pre prísahu: hráč alebo človek REALMS; zver ani príšera neprisahá. */
    public static @Nullable Party party(Entity e) {
        if (e instanceof ServerPlayer p) {
            Minds.Guise g = Minds.guise(p);
            // Prestrojeného chytí prísaha pod jeho skutočným ID, na zmluve ostane falošné meno.
            return new Party(p.getUUID().toString(), g.name(), g.id(), true);
        }
        UUID id = Folk.of(e);
        Folk.Person f = id == null ? null : Folk.find(e.level().getServer(), id);
        return f == null ? null : new Party(id.toString(), f.name(), id.toString(), false);
    }

    /** ID do záznamov: hráč alebo človek REALMS; {@code null} = niekto iný. */
    static @Nullable String who(@Nullable Entity e) {
        if (e instanceof ServerPlayer p) return p.getUUID().toString();
        UUID id = e instanceof LivingEntity ? Folk.of(e) : null;
        return id == null ? null : id.toString();
    }

    static @Nullable Entity body(MinecraftServer server, Party p) {
        if (p.player) return server.getPlayerList().getPlayer(UUID.fromString(p.id));
        Folk.Where w = Folk.where(server, UUID.fromString(p.id));
        return w == null ? null : w.body();
    }

    /** Štát, v ktorom má človek úrad; prázdne = žiadny. */
    static String office(MinecraftServer server, Party p) {
        if (p.id.isEmpty()) return "";
        Folk.Person f = Folk.find(server, UUID.fromString(p.id));
        if (f != null) for (Folk.Role r : f.roles()) if (r.key().startsWith("realms_governance.") && !r.place().isEmpty()) return r.place();
        return "";
    }

    // ------------------------------------------------------------------ súhlas

    /**
     * Predloží prísahu stranám. Človek z osady odpovie hneď podľa svojej povahy, hráč dostane text a rozhodne sa sám;
     * kým nesúhlasia všetci, neplatí nič. {@link Refusal#WAITING} = čaká sa na hráča.
     */
    public static Refusal propose(ServerPlayer sp, Oath o) {
        MinecraftServer server = sp.level().getServer();
        Judge j = judge(server);
        reason = "";
        if (!is(sp)) return Refusal.NOT_YOURS;
        if (o.kind == Kind.TAX) {
            o.place = o.a.player ? "" : office(server, o.a);
            if (Influence.chamber == null) return Refusal.NO_OFFICE;
            if (!o.place.isEmpty()) o.rate = Influence.chamber.tax(server, o.place);
        }
        Refusal r = j.check(o);
        if (r != Refusal.NONE) return r;
        if (OFFERS.stream().anyMatch(p -> p.oath.a.id.equals(o.a.id) && p.oath.b.id.equals(o.b.id) || p.waits(o.a.id) || p.waits(o.b.id))) return Refusal.BUSY;
        Pending p = new Pending(o, server.getTickCount() + ANSWER);
        String me = sp.getUUID().toString();
        for (boolean first : new boolean[]{true, false}) {
            Party who = first ? o.a : o.b;
            Entity body = body(server, who);
            if (body == null || body.level() != sp.level() || body.distanceToSqr(sp) > NEAR * NEAR) return Refusal.FAR;
            boolean yes = who.id.equals(me);
            if (!who.player) {
                r = ask(server, sp, o, who);
                if (r != Refusal.NONE) return r;
                yes = true;
            }
            if (first) p.a = yes;
            else p.b = yes;
        }
        if (p.a && p.b) return seal(server, o);
        OFFERS.add(p);
        for (Party who : List.of(o.a, o.b)) if (p.waits(who.id) && body(server, who) instanceof ServerPlayer to) {
            to.playSound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1, 0.8F);
            say(to, "offer");
            if (to.containerMenu == to.inventoryMenu) JudgeMenu.open(to);
        }
        return Refusal.WAITING;
    }

    /** Človek z osady prisahá len z vlastnej vôle; kto je ovládnutý alebo zastrašený mocou, prisahať nemôže. */
    private static Refusal ask(MinecraftServer server, ServerPlayer sp, Oath o, Party who) {
        UUID id = UUID.fromString(who.id);
        Folk.Person f = Folk.find(server, id);
        if (f == null) return Refusal.GONE;
        if (!f.adult()) return Refusal.CHILD;
        Mind m = Minds.of(server, id);
        long day = day(server);
        if (gripped(m, day)) return Refusal.BOUND;
        boolean bound = o.a == who || o.kind.mutual();
        Minds.Guise me = Minds.guise(sp);
        int gain = !bound ? 90 : switch (o.kind) {
            case WARD -> 90;
            case PEACE -> 75;
            default -> 60;
        };
        int risk = !bound ? 0 : o.kind == Kind.WARD ? 5 : 10 + o.days / 4;
        Offer.Answer a = Minds.offer(server, id, new Offer(me.id(), me.name(), gain, risk));
        // Kto nič nesľubuje a kto dostane ochranu alebo mier, tomu stačí, že nie je proti.
        boolean yes = a.verdict() == Offer.Verdict.ACCEPT || a.verdict() != Offer.Verdict.REFUSE && (!bound || o.kind != Kind.TAX);
        if (yes) return Refusal.NONE;
        a.reasons().stream().filter(x -> x.points() < 0).findFirst().ifPresent(x -> reason = x.text());
        return Refusal.REFUSED;
    }

    /**
     * Mier dvoch ľudí sveta, ktorý dohodol niekto iný než Sudca sám (jeho kult). Presvedčiť ich musel on; tu platí len to, čo
     * nikto neobíde: neprisahá dieťa ani človek, ktorého niekto ovláda.
     */
    public static Refusal truce(MinecraftServer server, Folk.Person a, Folk.Person b, int days) {
        for (Folk.Person p : List.of(a, b)) {
            if (!p.adult()) return Refusal.CHILD;
            if (gripped(Minds.of(server, p.id()), day(server))) return Refusal.BOUND;
        }
        Oath o = new Oath();
        o.a = new Party(a.id().toString(), a.name(), a.id().toString(), false);
        o.b = new Party(b.id().toString(), b.name(), b.id().toString(), false);
        o.days = days;
        return seal(server, o);
    }

    /** Ovláda ho niekto alebo má v sebe vnútený strach, oddanosť či dôveru? */
    private static boolean gripped(Mind m, long day) {
        if (m.grip != null) return true;
        for (Emotion e : List.of(Emotion.FEAR, Emotion.LOYALTY, Emotion.TRUST)) if (m.imposed(e, null, day) >= Offer.GRIPPED) return true;
        return false;
    }

    /** Len pre snímky: predloží hráčovi text, na ktorý sa čaká. */
    static void show(ServerPlayer sp, Oath o) {
        OFFERS.add(new Pending(o, sp.level().getServer().getTickCount() + ANSWER));
        changed(sp.level().getServer());
    }

    static @Nullable Pending offer(String who) {
        for (Pending p : OFFERS) if (p.waits(who)) return p;
        return null;
    }

    /** Odpoveď hráča na ponuku. */
    public static Refusal answer(ServerPlayer sp, boolean yes) {
        MinecraftServer server = sp.level().getServer();
        String me = sp.getUUID().toString();
        Pending p = offer(me);
        if (p == null) return Refusal.NOTHING;
        ServerPlayer judge = player(server);
        if (!yes) {
            OFFERS.remove(p);
            if (judge != null) say(judge, "declined", sp.getDisplayName());
            return Refusal.NONE;
        }
        if (p.oath.a.id.equals(me)) p.a = true;
        else p.b = true;
        if (!p.a || !p.b) return Refusal.NONE;
        OFFERS.remove(p);
        Refusal r = p.oath.kind == Kind.DUEL ? judge == null ? Refusal.GONE : Edict.duel(judge, sp) : seal(server, p.oath);
        if (r != Refusal.NONE && judge != null) refuse(judge, r);
        return r;
    }

    // ------------------------------------------------------------------ zapečatenie a peniaze

    private static Ledger ledger(MinecraftServer server) { return EconomyService.state(server).ledger(); }

    private static String account(Party p) { return Ledger.playerAccountId(UUID.fromString(p.id)); }

    /** Obe strany súhlasili: kaucie sa naraz presunú do úschovy a prísaha začne platiť. */
    static Refusal seal(MinecraftServer server, Oath o) {
        Judge j = judge(server);
        Refusal r = j.check(o);
        if (r != Refusal.NONE) return r;
        long day = day(server);
        if (o.bail > 0) {
            Ledger l = ledger(server);
            l.openAccount(ESCROW, AccountKind.CITY, "", "city.oath_escrow", day);
            List<Leg> legs = new ArrayList<>();
            legs.add(new Leg(account(o.a), ESCROW, o.bail));
            if (o.kind.mutual()) legs.add(new Leg(account(o.b), ESCROW, o.bail));
            for (Leg x : legs) if (l.balance(x.from()) < x.amount()) return Refusal.NO_MONEY;
            if (!l.post(TxType.CONTRACT, legs, "oath", null, day, EconomyService.time(server)).ok()) return Refusal.NO_MONEY;
        }
        j.seal(o, day);
        o.tx = ledger(server).nextTxId() - 1;
        dirty(server);
        Entity a = body(server, o.a), b = body(server, o.b);
        if (a != null && a.level() instanceof net.minecraft.server.level.ServerLevel level) {
            Fx fx = b == null || b == a ? Fx.on(Effect.SEAL, a, 90) : Fx.between(Effect.SEAL, a, b, 90);
            JudgeNetwork.around(level, a.position(), fx);
            level.playSound(null, a.getX(), a.getY(), a.getZ(), net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.PLAYERS, 1, 0.7F);
            level.playSound(null, a.getX(), a.getY(), a.getZ(), net.minecraft.sounds.SoundEvents.CHAIN_PLACE, net.minecraft.sounds.SoundSource.PLAYERS, 1, 0.8F);
        }
        for (Party p : List.of(o.a, o.b)) if (body(server, p) instanceof ServerPlayer sp) say(sp, "sealed", Component.translatable("realms_elite.judge.kind." + o.kind.key()));
        changed(server);
        return Refusal.NONE;
    }

    /** Vyplatí úschovu: {@code to} dostane všetko, {@code null} = každý svoje späť. Druhýkrát sa nevyplatí. */
    private static void pay(MinecraftServer server, Oath o, @Nullable Party to) {
        if (o.bail <= 0) return;
        List<Leg> legs = new ArrayList<>();
        legs.add(new Leg(ESCROW, account(to == null ? o.a : to), o.bail));
        if (o.kind.mutual()) legs.add(new Leg(ESCROW, account(to == null ? o.b : to), o.bail));
        ledger(server).post(TxType.CONTRACT, legs, "oath", "elite:oath:" + o.id, day(server), EconomyService.time(server));
    }

    /** Koľko dlžník od zapečatenia naozaj poslal veriteľovi. Ráta sa každý prevod medzi nimi, nie len tlačidlo v okne. */
    private static long paid(MinecraftServer server, Oath o) {
        String from = account(o.a), to = account(o.b);
        long sum = o.done;
        for (var tx : ledger(server).recent(o.sealed)) {
            if (tx.id() <= o.tx || tx.type() == TxType.CONTRACT && "oath".equals(tx.memo())) continue;
            for (Leg x : tx.legs()) if (x.from().equals(from) && x.to().equals(to)) sum += x.amount();
        }
        return sum;
    }

    // ------------------------------------------------------------------ splnenie

    /** Dlžník splní sľub: pošle peniaze alebo odovzdá veci, ktoré má pri sebe. */
    public static Refusal fulfil(ServerPlayer sp, int id) {
        MinecraftServer server = sp.level().getServer();
        Oath o = judge(server).oath(id);
        if (o == null || !o.active() || !o.kind.due() || !o.a.id.equals(sp.getUUID().toString())) return Refusal.EMPTY;
        if (o.kind == Kind.DEBT) {
            long pay = Math.min(o.goal - o.done, ledger(server).balance(account(o.a)));
            if (pay <= 0) return Refusal.NO_MONEY;
            if (!ledger(server).transfer(TxType.TRANSFER, account(o.a), account(o.b), pay, "oath", null, day(server), EconomyService.time(server)).ok()) return Refusal.NO_MONEY;
        } else {
            Entity to = body(server, o.b);
            if (to == null || to.level() != sp.level() || to.distanceToSqr(sp) > NEAR * NEAR) return Refusal.FAR;
            long left = o.goal - o.done, gave = 0;
            for (int i = 0; i < sp.getInventory().getContainerSize() && left > 0; i++) {
                ItemStack s = sp.getInventory().getItem(i);
                if (s.isEmpty() || !EconomyService.itemId(s).equals(o.item)) continue;
                ItemStack part = s.split((int) Math.min(left, s.getCount()));
                left -= part.getCount();
                gave += part.getCount();
                if (to instanceof ServerPlayer p) {
                    // Čo sa do batoha nezmestí, padne k nohám príjemcu; nič sa nestratí ani nezdvojí.
                    if (!p.getInventory().add(part) && !part.isEmpty()) p.drop(part, false);
                }
            }
            if (gave == 0) return Refusal.NO_ITEM;
            o.done += gave;
        }
        dirty(server);
        settle(server, o);
        changed(server);
        return Refusal.NONE;
    }

    /** Sudca (alebo ten, komu sa sľubovalo) prísahu rozviaže: nikto nič neporušil a kaucie sa vrátia. */
    public static Refusal release(ServerPlayer sp, int id) {
        MinecraftServer server = sp.level().getServer();
        Oath o = judge(server).oath(id);
        if (o == null || !o.active() || !is(sp) && (o.kind.mutual() || !o.b.id.equals(sp.getUUID().toString()))) return Refusal.EMPTY;
        end(server, o, State.RELEASED, "");
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ čo sa stalo

    /** Porovná prísahu so svetom a prípadne ju skončí. */
    static void settle(MinecraftServer server, Oath o) {
        if (!o.active()) return;
        long day = day(server);
        // Sľub sa končí smrťou človeka; hráč sa vracia, preto ho jeho smrť nezbaví.
        for (Party p : List.of(o.a, o.b)) if (!p.player && Folk.find(server, UUID.fromString(p.id)) == null) {
            end(server, o, State.RELEASED, "");
            return;
        }
        if (o.kind == Kind.DEBT) {
            long paid = paid(server, o);
            if (paid != o.done) {
                o.done = Math.min(o.goal, paid);
                o.tx = ledger(server).nextTxId() - 1;
                dirty(server);
            }
        }
        if (o.kind == Kind.TAX && Influence.chamber != null) {
            int now = Influence.chamber.tax(server, o.place);
            if (now > o.rate) {
                end(server, o, State.BROKEN, o.a.id);
                return;
            }
        }
        if (o.kind == Kind.PEACE && !o.a.player && !o.b.player) {
            String quarrel = quarrel(server, o);
            if (quarrel != null) {
                end(server, o, State.BROKEN, quarrel);
                return;
            }
        }
        State s = Judge.verdict(o, day);
        if (s != null) end(server, o, s, o.a.id);
    }

    /** Pohádali sa po zapečatení? Mier porušil ten vznetlivejší. */
    private static @Nullable String quarrel(MinecraftServer server, Oath o) {
        UUID a = UUID.fromString(o.a.id), b = UUID.fromString(o.b.id);
        String key = Happening.QUARREL.key();
        boolean yes = Minds.of(server, a).memories.stream().anyMatch(m -> m.key.equals(key) && m.about.equals(o.b.id) && m.day > o.sealed)
                || Minds.of(server, b).memories.stream().anyMatch(m -> m.key.equals(key) && m.about.equals(o.a.id) && m.day > o.sealed);
        if (!yes) return null;
        return Minds.of(server, a).trait(a, Trait.TEMPER) >= Minds.of(server, b).trait(b, Trait.TEMPER) ? o.a.id : o.b.id;
    }

    /** {@code by} naozaj zranil {@code victim}. */
    static void struck(MinecraftServer server, String by, String victim) {
        for (Oath o : judge(server).active()) {
            // V súboji, na ktorom sa obaja dohodli, rana mier neporuší.
            boolean broke = o.kind == Kind.PEACE && o.has(by) && o.has(victim) && !(Edict.dueling(by) && Edict.dueling(victim)) || o.kind == Kind.WARD && o.a.id.equals(by) && !Edict.dueling(by);
            if (broke) end(server, o, State.BROKEN, by);
        }
    }

    /** Raz za sekundu: kto prisahal, že na miesto nevkročí, a stojí tam. */
    private static void borders(MinecraftServer server) {
        for (Oath o : judge(server).active()) {
            if (o.kind != Kind.BORDER || !(body(server, o.a) instanceof ServerPlayer p)) continue;
            double dx = p.getX() - o.x - 0.5, dz = p.getZ() - o.z - 0.5;
            boolean in = p.level().dimension().identifier().toString().equals(o.level) && dx * dx + dz * dz < Judge.BORDER * Judge.BORDER;
            if (!in && !o.left) {
                // Kto prisahal na mieste, má čas odísť.
                o.left = true;
                dirty(server);
            } else if (in && o.left) end(server, o, State.BROKEN, o.a.id);
        }
    }

    // ------------------------------------------------------------------ následok

    static void end(MinecraftServer server, Oath o, State how, String breaker) {
        Judge j = judge(server);
        if (!j.end(o, how, breaker, day(server))) return;
        dirty(server);
        Component what = Component.translatable("realms_elite.judge.kind." + o.kind.key());
        if (how == State.BROKEN) {
            Party guilty = o.a.id.equals(breaker) ? o.a : o.b, hurt = o.other(breaker);
            pay(server, o, hurt);
            remember(server, hurt, Happening.OATH_BROKEN, guilty);
            // Zverenec príde len o ochranu, na inom sa nedohodol.
            if (o.kind != Kind.WARD) punish(server, guilty, o.penalty);
            Entity body = body(server, guilty);
            if (body != null) fx(body, Fx.on(Effect.BREAK, body, 70));
            for (Party p : List.of(o.a, o.b)) if (body(server, p) instanceof ServerPlayer sp) say(sp, p == guilty ? "broken.you" : "broken.other", what, Folk.name(guilty.name));
        } else {
            pay(server, o, null);
            if (how == State.KEPT) for (Party p : List.of(o.a, o.b)) {
                bless(server, p, o.other(p.id));
                if (body(server, p) instanceof ServerPlayer sp) say(sp, "kept", what);
            }
        }
        ServerPlayer judge = player(server);
        if (judge != null && !o.has(judge.getUUID().toString())) say(judge, "ended." + how.name().toLowerCase(java.util.Locale.ROOT), what, Folk.name(o.a.name), Folk.name(o.b.name));
        changed(server);
    }

    private static void remember(MinecraftServer server, Party who, Happening h, Party about) {
        if (!who.player) Minds.happen(server, UUID.fromString(who.id), h, about.face, about.name);
    }

    private static void bless(MinecraftServer server, Party p, Party other) {
        remember(server, p, Happening.OATH_KEPT, other);
        if (body(server, p) instanceof ServerPlayer sp) {
            sp.addEffect(new MobEffectInstance(MobEffects.HASTE, BLESSING, 0, true, false, true));
            sp.addEffect(new MobEffectInstance(MobEffects.LUCK, BLESSING, 0, true, false, true));
            fx(sp, Fx.on(Effect.KEPT, sp, 50));
        }
    }

    /** Vopred dohodnutý trest. Hráč, ktorý tu nie je, ho dostane po prihlásení; nikdy nezabíja. */
    static void punish(MinecraftServer server, Party who, Penalty penalty) {
        long day = day(server);
        // Človeka z osady Sudca nebije ani neoslabuje, znak si však odnesie vždy.
        if (!who.player || penalty == Penalty.MARK) {
            mark(server, who, day);
            return;
        }
        if (!(body(server, who) instanceof ServerPlayer sp) || !sp.isAlive()) {
            judge(server).pending.put(who.id, penalty);
            dirty(server);
            return;
        }
        punish(sp, penalty);
    }

    private static void punish(ServerPlayer sp, Penalty penalty) {
        if (penalty == Penalty.WEAKNESS) sp.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, BLESSING, 1, false, true, true));
        else {
            fx(sp, Fx.on(Effect.STRIKE, sp, 30));
            Edict.quiet(() -> sp.hurtServer(sp.level(), sp.damageSources().magic(), Math.min(10, Math.max(0, sp.getHealth() - 1))));
        }
    }

    static void mark(MinecraftServer server, Party who, long day) {
        judge(server).mark(who.id, day);
        dirty(server);
        Entity body = body(server, who);
        if (!who.player) Minds.happen(server, UUID.fromString(who.id), Happening.OATH_FAILED);
        // Kto znak vidí na vlastné oči, prestane dotyčnému veriť.
        if (body != null) for (LivingEntity e : body.level().getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(48), x -> x != body && !(x instanceof net.minecraft.world.entity.player.Player))) {
            UUID id = Folk.of(e);
            if (id != null) Minds.edit(server, id).bond(who.face, who.name, -12, -4, day);
        }
        sk.realms.elite.api.EliteApi.marked(server, who.face, who.name);
        changed(server);
    }

    /** Milosť: znak zmizne a porušenie je vybavené. */
    static Refusal pardon(MinecraftServer server, String who) {
        Judge j = judge(server);
        Oath o = j.breach(who, day(server));
        boolean had = j.marks.remove(who) != null | j.pending.remove(who) != null;
        if (o != null) o.judged = true;
        if (!had && o == null) return Refusal.NO_BREACH;
        ServerPlayer sp = server.getPlayerList().getPlayer(UUID.fromString(who));
        if (sp != null) {
            sp.removeEffect(MobEffects.WEAKNESS);
            say(sp, "pardoned");
        }
        dirty(server);
        changed(server);
        return Refusal.NONE;
    }

    static void fx(Entity at, Fx fx) { if (at.level() instanceof net.minecraft.server.level.ServerLevel l) JudgeNetwork.around(l, at.position(), fx); }

    // ------------------------------------------------------------------ priebeh

    /** Zmena, ktorú majú hneď vidieť otvorené okná a okolie. */
    static void changed(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (is(p)) hud(p);
            if (p.containerMenu instanceof JudgeMenu m) m.refresh(p);
            signs(p);
        }
    }

    /** Kto z ľudí v okolí nosí znak a kto je pod ochranou; dostane to každý, kto ich vidí. */
    static void signs(ServerPlayer to) {
        MinecraftServer server = to.level().getServer();
        Judge j = judge(server);
        Map<Integer, Integer> out = new LinkedHashMap<>();
        long day = day(server);
        if (!j.marks.isEmpty() || j.wards() > 0) for (LivingEntity e : to.level().getEntitiesOfClass(LivingEntity.class, to.getBoundingBox().inflate(64))) {
            String id = who(e);
            if (id == null) continue;
            int s = (j.marked(id, day) ? 1 : 0) | (j.ward(id) != null ? 2 : 0);
            if (s != 0) out.put(e.getId(), s);
        }
        JudgeNetwork.send(to, new JudgeNetwork.Signs(out));
    }

    private static final Map<UUID, Boolean> SIGNED = new HashMap<>();

    static void tick(MinecraftServer server) {
        Edict.tick(server);
        int now = server.getTickCount();
        if (now % 20 != 0) return;
        Judge j = judge(server);
        if (j.oaths.isEmpty() && j.marks.isEmpty() && OFFERS.isEmpty() && j.pending.isEmpty()) return;
        long day = day(server);
        borders(server);
        for (Pending p : List.copyOf(OFFERS)) if (now > p.until) {
            OFFERS.remove(p);
            ServerPlayer judge = player(server);
            if (judge != null) say(judge, "expired");
        }
        // Splatnosť, dane a hádky stačí pozrieť raz za päť sekúnd.
        if (now % 100 == 0) for (Oath o : j.active()) settle(server, o);
        if (j.marks.values().removeIf(d -> d <= day)) dirty(server);
        boolean any = !j.marks.isEmpty() || j.wards() > 0;
        if (now % 40 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (any || Boolean.TRUE.equals(SIGNED.get(p.getUUID()))) signs(p);
            SIGNED.put(p.getUUID(), any);
        }
    }

    static void login(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        hud(sp);
        signs(sp);
        Penalty p = judge(server).pending.remove(sp.getUUID().toString());
        if (p == null) return;
        dirty(server);
        punish(sp, p);
        say(sp, "late");
    }

    static void logout(ServerPlayer sp) {
        String id = sp.getUUID().toString();
        OFFERS.removeIf(p -> p.oath.has(id));
        SIGNED.remove(sp.getUUID());
        Edict.gone(sp);
    }
}
