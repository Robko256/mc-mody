package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.WantedPosterBlockEntity;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Law;
import sk.realms.civilization.core.Law.Case;
import sk.realms.civilization.core.Law.Crime;
import sk.realms.civilization.core.Law.Sight;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Settlement;
import sk.realms.economy.content.Gesture;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.PersonMenu;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Reactions;
import sk.realms.economy.mind.Trait;
import sk.realms.economy.net.PersonSnapshot;
import sk.realms.economy.world.BankService;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;

/**
 * Zločin na ulici osady: kto ho videl, čo videl, svedok na ceste za strážou, dohoda s ním a pokuta (docs/civilization/38). Pravidlá
 * a čísla má {@link Law}, prípady ukladá {@link LawData}. Svedectvo mení len to, čo si o hráčovi myslia ľudia a či ho stráž spozná.
 */
public final class LawService {
    private static final int AMENDS = 0, BRIBE = 1, THREAT = 2, FINE = 3, HUSH = 4;
    /** Ako dlho (tiky) stráž prenasleduje, ako dlho čaká na peniaze a ako dlho si po úteku oddýchne. */
    private static final int CHASE = 400, WAIT = 200, REST = 600, ALARM = 600;

    /** Čo robí jeden svedok. */
    public static final class Witness {
        final UUID citizen;
        Sight sight;
        int left = Law.REPORT_TICKS, gone;
        /** Ponuky, ktoré už odmietol. */
        final Set<Integer> tried = new HashSet<>();
        boolean silent;

        Witness(UUID citizen, Sight sight) {
            this.citizen = citizen;
            this.sight = sight;
        }

        boolean runs() { return !silent && sight.ordinal() >= Sight.COAT.ordinal(); }
    }

    /** Zločin, o ktorom stráž ešte nevie (alebo naň práve beží svedok). */
    static final class Incident {
        final UUID player, settlement, victim;
        final String who, name, coat;
        final Crime crime;
        final BlockPos at;
        long stolen;
        final Map<UUID, Witness> seen = new LinkedHashMap<>();
        @Nullable Case known;

        Incident(ServerPlayer p, Settlement s, Citizen victim, Crime crime, long stolen) {
            player = p.getUUID();
            settlement = s.id();
            this.victim = victim.id();
            Minds.Guise g = Minds.guise(p);
            who = g.id();
            name = g.name();
            coat = coat(p);
            this.crime = crime;
            this.stolen = stolen;
            at = p.blockPosition();
        }
    }

    /** Stráž ide po hráčovi. */
    static final class Hunt {
        final UUID guard, player;
        final Case what;
        int ticks, caught = -1;

        Hunt(UUID guard, UUID player, Case what) {
            this.guard = guard;
            this.player = player;
            this.what = what;
        }
    }

    private record Alarm(BlockPos at, long until) {
    }

    private static final List<Incident> INCIDENTS = new ArrayList<>();
    private static final Map<UUID, Hunt> HUNTS = new HashMap<>();
    private static final Map<UUID, Long> RESTING = new HashMap<>();
    private static final Map<UUID, Alarm> ALARMS = new HashMap<>();
    private static final Map<UUID, Long> STRUCK = new HashMap<>();

    private LawService() {
    }

    public static void register() {
        PersonMenu.addPleas(new PersonMenu.Pleas() {
            @Override public PersonSnapshot.@Nullable Plea plea(ServerPlayer sp, UUID person) { return LawService.plea(sp, person); }
            @Override public void choose(ServerPlayer sp, UUID person, int choice) { LawService.choose(sp, person, choice); }
        });
        sk.realms.economy.world.HubService.notes((p, notes) -> {
            long owed = cases(p.level().getServer()).stream().filter(c -> c.who.equals(p.getUUID().toString())).mapToLong(c -> c.fine).sum();
            if (owed > 0) notes.put("realms_civilization.hub#realms_civilization.tab.law", "realms_civilization.hub.note.wanted|" + owed);
        });
    }

    public static void reset() {
        INCIDENTS.clear();
        HUNTS.clear();
        RESTING.clear();
        ALARMS.clear();
        STRUCK.clear();
    }

    public static List<Case> cases(MinecraftServer server) { return LawData.get(server).book.cases; }

    // ------------------------------------------------------------------ ako kto vyzerá

    /** Kabát hráča: predmet na hrudi a jeho farba; prázdne = bežný odev. */
    public static String coat(LivingEntity p) {
        ItemStack s = p.getItemBySlot(EquipmentSlot.CHEST);
        if (s.isEmpty()) return "";
        int dye = DyedItemColor.getOrDefault(s, 0) & 0xFFFFFF;
        return BuiltInRegistries.ITEM.getKey(s.getItem()) + (dye == 0 ? "" : "#" + dye);
    }

    /** Predmet, ktorý kabát predstavuje (na plagát). */
    public static ItemStack coatItem(String coat) {
        if (coat.isEmpty()) return ItemStack.EMPTY;
        String[] p = coat.split("#");
        var id = net.minecraft.resources.Identifier.tryParse(p[0]);
        if (id == null) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
        if (p.length > 1) s.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new DyedItemColor(Integer.parseInt(p[1])));
        return s;
    }

    /** Zakrytá tvár: čokoľvek na hlave. */
    public static boolean covered(LivingEntity p) { return !p.getItemBySlot(EquipmentSlot.HEAD).isEmpty(); }

    private static double cos(LivingEntity from, Vec3 to) {
        Vec3 look = Vec3.directionFromRotation(0, from.getYHeadRot()), way = to.subtract(from.position()).multiply(1, 0, 1);
        return way.lengthSqr() < 1e-4 ? 1 : look.dot(way.normalize());
    }

    // ------------------------------------------------------------------ zločin

    private static Purses.Bank bank(MinecraftServer server) { return MoneyService.bank(server); }

    private static long wage(MinecraftServer server) { return MoneyService.cityWage(server); }

    private static void dirty(MinecraftServer server) {
        LawData.get(server).setDirty();
        EconomySavedData.get(server).setDirty();
        CivilizationService.dirty(server);
    }

    /** Môže hráč tomuto človeku siahnuť do vrecka: v podrepe, s prázdnou rukou a zblízka. */
    public static boolean reaching(ServerPlayer p, CitizenEntity body) {
        Citizen c = body.citizen();
        return c != null && !c.child() && p.isShiftKeyDown() && p.getMainHandItem().isEmpty() && !p.isSpectator() && p.distanceToSqr(body) < 12;
    }

    /** Šanca v %, že si to človek všimne. */
    public static int notice(ServerPlayer p, CitizenEntity body) {
        if (body.isSleeping()) return 10;
        return Law.notice(Minds.of(p.level().getServer(), body.citizenId()).trait(body.citizenId(), Trait.WIT), cos(body, p.position()) < -.2);
    }

    /** Siahne človeku do vrecka. */
    public static void pocket(ServerPlayer p, CitizenEntity body) { pocket(p, body, p.getRandom().nextInt(100) < notice(p, body)); }

    public static void pocket(ServerPlayer p, CitizenEntity body, boolean noticed) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        Citizen c = body.citizen();
        Settlement s = c == null ? null : CivilizationService.state(server).settlement(c.settlement());
        if (s == null) return;
        Law.Book book = LawData.get(server).book;
        long day = CivilizationService.day(server);
        long sum = !s.budget().open || book.robbed.getOrDefault(c.id().toString(), -1L) >= day ? 0 : Law.loot(c.purse(), wage(server));
        if (sum > 0 && Purses.collect(bank(server), s, Ledger.CASH, TxType.CASH_WITHDRAWAL, Map.of(c, sum), "realms_civilization.tx.pocket")) {
            BankService.giveCoins(p, sum);
            book.robbed.put(c.id().toString(), day);
            dirty(server);
            level.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, .4F, 1.5F);
            p.sendOverlayMessage(Component.translatable("realms_civilization.law.stole", sum));
        } else {
            sum = 0;
            p.sendOverlayMessage(Component.translatable("realms_civilization.law.empty"));
        }
        if (sum > 0 || noticed) commit(p, body, s, c, Crime.POCKET, sum, noticed);
    }

    /** Hráč udrel človeka: on aj okolie na to nezabudnú. */
    public static void struck(ServerPlayer p, CitizenEntity body) {
        MinecraftServer server = p.level().getServer();
        Citizen c = body.citizen();
        Settlement s = c == null ? null : CivilizationService.state(server).settlement(c.settlement());
        long now = p.level().getGameTime();
        if (s == null || p.isSpectator() || STRUCK.getOrDefault(c.id(), -1_000L) > now - 100) return;
        STRUCK.put(c.id(), now);
        if (body.isSleeping()) body.stopSleeping();
        // Ten istý bitkár a tá istá obeť sú jeden zločin, aj keď úderov bolo viac.
        for (Incident i : INCIDENTS) if (i.player.equals(p.getUUID()) && i.victim.equals(c.id()) && i.crime == Crime.ASSAULT) return;
        commit(p, body, s, c, Crime.ASSAULT, 0, true);
    }

    /** Hráč zabil človeka: bitka sa mení na zabitie a mŕtvy už svedčiť nebude. */
    static void slain(ServerPlayer p, CitizenEntity body) {
        Citizen c = body.citizen();
        Settlement s = c == null ? null : CivilizationService.state(p.level().getServer()).settlement(c.settlement());
        if (s == null || p.isSpectator()) return;
        for (Incident i : List.copyOf(INCIDENTS)) if (i.player.equals(p.getUUID()) && i.victim.equals(c.id())) end(p.level(), i);
        // Kto niesol iné svedectvo, bežať už nemusí.
        Found f = find(c.id());
        if (f != null) drop(p.level(), f.incident, f.witness);
        commit(p, body, s, c, Crime.MURDER, 0, false);
    }

    private static void commit(ServerPlayer p, CitizenEntity body, Settlement s, Citizen victim, Crime crime, long stolen, boolean noticed) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        Incident i = new Incident(p, s, victim, crime, stolen);
        List<Witness> all = new ArrayList<>();
        boolean covered = covered(p), dark = level.getMaxLocalRawBrightness(p.blockPosition()) < 6;
        for (CitizenEntity e : level.getEntitiesOfClass(CitizenEntity.class, p.getBoundingBox().inflate(Law.COAT_RANGE, 8, Law.COAT_RANGE))) {
            Citizen c = e.citizen();
            boolean own = e == body;
            if (c == null || !s.id().equals(e.settlementId()) || own && !noticed || e.isSleeping() || c.child() && !own || errand(e.citizenId()) != null) continue;
            Sight sight = own ? covered ? Sight.COAT : Sight.FACE : Law.sight(crime, e.distanceTo(p), e.hasLineOfSight(p), cos(e, p.position()), cos(p, e.position()), covered, dark);
            if (sight != Sight.NONE) all.add(new Witness(c.id(), sight));
        }
        if (noticed) {
            Minds.happen(server, victim.id(), crime == Crime.ASSAULT ? Happening.BEATEN : Happening.ROBBED, covered ? "" : i.who, covered ? "" : i.name);
        }
        all.sort(Comparator.comparingInt((Witness w) -> w.citizen.equals(victim.id()) ? 0 : 1).thenComparingInt(w -> -w.sight.ordinal()));
        int runners = 0;
        for (Witness w : all) {
            // Za strážou bežia najviac traja; ostatní sa len zľaknú.
            if (w.runs() && ++runners > Law.REPORTERS) continue;
            if (!w.runs()) w.left = 200;
            i.seen.put(w.citizen, w);
        }
        for (Witness w : all) {
            CitizenEntity e = body(level, w.citizen);
            if (e == null) continue;
            if (e.sitting()) e.sit(false);
            e.getLookControl().setLookAt(p, 60, 60);
            Reactions.act(level, e, Gesture.GASP, w.citizen.equals(victim.id()) ? SoundEvents.VILLAGER_HURT : SoundEvents.VILLAGER_NO);
            if (i.seen.containsKey(w.citizen)) e.mark(w.sight.mark);
        }
        if (i.seen.isEmpty()) return;
        INCIDENTS.add(i);
        if (runners == 0) ALARMS.put(s.id(), new Alarm(i.at, level.getGameTime() + ALARM));
        p.sendSystemMessage(Component.translatable(runners == 0 ? "realms_civilization.law.heard" : "realms_civilization.law.seen", Math.min(runners, Law.REPORTERS)));
    }

    private static @Nullable CitizenEntity body(ServerLevel level, UUID citizen) {
        Citizen c = CivilizationService.state(level.getServer()).person(citizen);
        return c != null && c.body() != null && level.getEntity(c.body()) instanceof CitizenEntity e ? e : null;
    }

    // ------------------------------------------------------------------ svedok na ceste

    private record Found(Incident incident, Witness witness) {
    }

    private static @Nullable Found find(UUID citizen) {
        for (Incident i : INCIDENTS) {
            Witness w = i.seen.get(citizen);
            if (w != null) return new Found(i, w);
        }
        return null;
    }

    /** Svedectvo, ktoré človek práve nesie; {@code null} = žiadne. */
    public static @Nullable Witness errand(UUID citizen) {
        Found f = find(citizen);
        return f == null ? null : f.witness;
    }

    /** Kam má svedok bežať: k najbližšej stráži v službe, inak k radnici. {@code null} = nikam nebeží. */
    static @Nullable BlockPos refuge(CitizenEntity mob) {
        Found f = find(mob.citizenId());
        if (f == null || !f.witness.runs() || f.witness.gone < Law.GASP_TICKS) return null;
        Settlement s = CivilizationService.state(((ServerLevel) mob.level()).getServer()).settlement(f.incident.settlement);
        if (s == null) return null;
        CitizenEntity guard = guards((ServerLevel) mob.level(), s, mob).stream().min(Comparator.comparingDouble(g -> g.distanceToSqr(mob))).orElse(null);
        return guard != null ? guard.blockPosition() : s.hall();
    }

    /** Hráč sa s ním práve rozpráva: stojí a počúva. */
    static @Nullable ServerPlayer talking(CitizenEntity mob) {
        for (ServerPlayer p : ((ServerLevel) mob.level()).players()) {
            if (p.containerMenu instanceof PersonMenu m && mob.citizenId().equals(m.person()) && p.distanceToSqr(mob) < 64) return p;
        }
        return null;
    }

    private static List<CitizenEntity> guards(ServerLevel level, Settlement s, @Nullable CitizenEntity not) {
        List<CitizenEntity> out = new ArrayList<>();
        for (Citizen c : CivilizationService.state(level.getServer()).citizensOf(s)) {
            if (c.job() != Job.GUARD || c.body() == null || !(level.getEntity(c.body()) instanceof CitizenEntity e) || e == not || e.isSleeping() || e.resting()) continue;
            out.add(e);
        }
        return out;
    }

    /** Každé štyri tiky; bez zločinu a prípadu nerobí nič. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 4 != 0) return;
        ServerLevel level = server.overworld();
        if (!INCIDENTS.isEmpty()) {
            Map<UUID, Integer> soonest = new HashMap<>();
            for (Incident i : List.copyOf(INCIDENTS)) {
                Settlement s = CivilizationService.state(server).settlement(i.settlement);
                if (s == null) {
                    end(level, i);
                    continue;
                }
                for (Witness w : List.copyOf(i.seen.values())) {
                    CitizenEntity e = body(level, w.citizen);
                    if (e != null) e.mark(w.silent ? 0 : w.sight.mark);
                    if (e != null && talking(e) != null) continue;
                    w.left -= 4;
                    w.gone += 4;
                    if (!w.runs()) {
                        if (w.left <= 0) drop(level, i, w);
                        continue;
                    }
                    if (w.left <= 0 || w.gone >= Law.LEAST_TICKS && e != null && arrived(e)) report(level, s, i, w);
                    else soonest.merge(i.player, w.left, Math::min);
                }
                if (i.seen.isEmpty()) INCIDENTS.remove(i);
            }
            if (server.getTickCount() % 20 == 0) soonest.forEach((id, left) -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null && !HUNTS.containsKey(id)) p.sendOverlayMessage(Component.translatable("realms_civilization.law.running", (left + 19) / 20));
            });
        }
        hunts(level);
        Law.Book book = LawData.get(server).book;
        long day = CivilizationService.day(server);
        if (book.day == day) return;
        book.day = day;
        STRUCK.clear();
        book.robbed.values().removeIf(d -> d < day);
        for (Case c : List.copyOf(book.cases)) if (day - c.day >= Law.FORGET_DAYS || CivilizationService.state(server).settlement(UUID.fromString(c.settlement)) == null) close(level, c);
        LawData.get(server).setDirty();
    }

    private static boolean arrived(CitizenEntity e) {
        BlockPos to = refuge(e);
        return to != null && e.blockPosition().distSqr(to) < 12;
    }

    private static void drop(ServerLevel level, Incident i, Witness w) {
        i.seen.remove(w.citizen);
        CitizenEntity e = body(level, w.citizen);
        if (e != null) e.mark(0);
        if (i.seen.isEmpty()) INCIDENTS.remove(i);
    }

    private static void end(ServerLevel level, Incident i) {
        for (Witness w : List.copyOf(i.seen.values())) drop(level, i, w);
        INCIDENTS.remove(i);
    }

    /** Svedok dobehol: stráž vie presne to, čo videl on. */
    private static void report(ServerLevel level, Settlement s, Incident i, Witness w) {
        MinecraftServer server = level.getServer();
        CitizenEntity e = body(level, w.citizen);
        if (e != null) Reactions.act(level, e, Gesture.POINT, SoundEvents.VILLAGER_NO);
        boolean face = w.sight == Sight.FACE;
        if (!w.citizen.equals(i.victim)) Minds.happen(server, w.citizen, Happening.SAW_CRIME, face ? i.who : "", face ? i.name : "");
        Citizen victim = CivilizationService.state(server).person(i.victim);
        Case c = i.known;
        if (c == null || !cases(server).contains(c)) {
            c = new Case();
            c.id = UUID.randomUUID().toString();
            c.settlement = s.id().toString();
            c.victim = i.victim.toString();
            c.victimName = victim == null ? "" : victim.fullName();
            c.who = i.who;
            c.name = i.name;
            c.coat = i.coat;
            c.crime = i.crime;
            c.sight = w.sight;
            c.day = CivilizationService.day(server);
            c.stolen = i.stolen;
            c.fine = c.base = Law.fine(i.crime, i.stolen, wage(server));
            cases(server).add(c);
            i.known = c;
            hang(level, s, c);
            // Hliadka sa ide pozrieť na miesto, kde sa to stalo.
            ALARMS.put(s.id(), new Alarm(i.at, level.getGameTime() + ALARM));
            ServerPlayer p = server.getPlayerList().getPlayer(i.player);
            if (p != null) p.sendSystemMessage(Component.translatable("realms_civilization.law.reported." + w.sight.key(), c.fine));
            level.playSound(null, s.hall(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2, 1);
        } else if (face && c.sight != Sight.FACE) {
            c.sight = Sight.FACE;
            show(level, c);
            ServerPlayer p = server.getPlayerList().getPlayer(i.player);
            if (p != null) p.sendSystemMessage(Component.translatable("realms_civilization.law.reported.face", c.fine));
        }
        dirty(server);
        drop(level, i, w);
    }

    // ------------------------------------------------------------------ plagát

    /** Plagát visí na stene pri radnici tak, aby naň hráč dovidel; keď vhodná stena nie je, prípad platí aj bez neho. */
    private static void hang(ServerLevel level, Settlement s, Case c) {
        BlockPos best = null, hall = s.hall();
        Direction side = Direction.NORTH;
        double least = 1e9;
        if (!level.isLoaded(hall)) return;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) for (int y = -1; y <= 3; y++) {
            m.set(hall.getX() + x, hall.getY() + y, hall.getZ() + z);
            if (!level.isLoaded(m) || !level.getBlockState(m).isAir() || !level.getBlockState(m.below()).isAir() || !level.getBlockState(m.below(2)).isFaceSturdy(level, m.below(2), Direction.UP)) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos wall = m.relative(d.getOpposite()), front = m.relative(d);
                if (!level.getBlockState(wall).isFaceSturdy(level, wall, d) || !level.getBlockState(wall).canOcclude() || !level.getBlockState(front).isAir() || !level.getBlockState(front.below()).isAir()) continue;
                double cost = m.distSqr(hall) + (level.canSeeSky(front) ? 0 : 150);
                if (cost < least) {
                    least = cost;
                    best = m.immutable();
                    side = d;
                }
            }
        }
        if (best == null) return;
        level.setBlockAndUpdate(best, CivContent.WANTED_POSTER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, side));
        c.poster = best.asLong();
        show(level, c);
        level.playSound(null, best, SoundEvents.PAINTING_PLACE, SoundSource.BLOCKS, 1, 1);
    }

    private static void show(ServerLevel level, Case c) {
        if (c.poster == null || !level.isLoaded(BlockPos.of(c.poster))) return;
        if (level.getBlockEntity(BlockPos.of(c.poster)) instanceof WantedPosterBlockEntity be) be.show(c.sight == Sight.FACE ? c.who : "", c.sight == Sight.FACE ? c.name : "", c.coat, c.fine, c.crime.ordinal());
    }

    /** Prípad je vybavený: plagát zmizne a stráž dá pokoj. */
    private static void close(ServerLevel level, Case c) {
        cases(level.getServer()).remove(c);
        HUNTS.values().removeIf(h -> {
            if (h.what != c) return false;
            calm(level, h);
            return true;
        });
        for (Incident i : INCIDENTS) if (i.known == c) i.known = null;
        if (c.poster != null && level.getBlockState(BlockPos.of(c.poster)).is(CivContent.WANTED_POSTER.get())) level.removeBlock(BlockPos.of(c.poster), false);
        dirty(level.getServer());
    }

    /** Čo je na plagáte, povie aj klik. Pre opustený plagát (starý svet) vráti {@code false}. */
    public static boolean read(ServerPlayer p, BlockPos at) {
        for (Case c : cases(p.level().getServer())) if (c.poster != null && c.poster == at.asLong()) {
            p.sendOverlayMessage(Component.translatable("realms_civilization.law.poster." + (c.sight == Sight.FACE ? "face" : c.coat.isEmpty() ? "plain" : "coat"), c.sight == Sight.FACE ? c.name : coatItem(c.coat).getHoverName(), c.fine));
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ stráž

    /** Prípad, pre ktorý by táto stráž hráča zastavila. */
    public static @Nullable Case wanted(ServerPlayer p, UUID settlement) {
        MinecraftServer server = p.level().getServer();
        List<Case> all = cases(server);
        if (all.isEmpty()) return null;
        String who = Minds.guise(p).id(), wears = coat(p), town = settlement.toString();
        boolean covered = covered(p);
        long day = CivilizationService.day(server);
        for (Case c : all) if (c.settlement.equals(town) && c.free < day && c.fits(who, wears, covered)) return c;
        return null;
    }

    /** Hliadka sa rozhliadne; vráti hráča, po ktorom ide. */
    static @Nullable ServerPlayer hunt(CitizenEntity guard) {
        ServerLevel level = (ServerLevel) guard.level();
        for (Hunt h : HUNTS.values()) if (h.guard.equals(guard.citizenId())) return level.getPlayerByUUID(h.player) instanceof ServerPlayer p ? p : null;
        if (cases(level.getServer()).isEmpty() || guard.resting() || guard.isSleeping()) return null;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || HUNTS.containsKey(p.getUUID()) || RESTING.getOrDefault(p.getUUID(), 0L) > level.getGameTime() || p.distanceToSqr(guard) > 18 * 18) continue;
            Case c = wanted(p, guard.settlementId());
            if (c == null || !guard.hasLineOfSight(p) || cos(guard, p.position()) < -.3) continue;
            HUNTS.put(p.getUUID(), new Hunt(guard.citizenId(), p.getUUID(), c));
            guard.mark(4);
            Reactions.act(level, guard, Gesture.POINT, SoundEvents.VILLAGER_NO);
            level.playSound(null, guard.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1, 1.5F);
            p.sendOverlayMessage(Component.translatable(c.sight == Sight.FACE && c.who.equals(Minds.guise(p).id()) && !covered(p) ? "realms_civilization.law.spotted.face" : "realms_civilization.law.spotted.coat"));
            return p;
        }
        return null;
    }

    /** Kam sa má hliadka ísť pozrieť, lebo niekto počul krik. */
    static @Nullable BlockPos alarm(CitizenEntity guard) {
        Alarm a = ALARMS.get(guard.settlementId());
        return a == null || a.until < guard.level().getGameTime() || guard.resting() ? null : a.at;
    }

    private static void calm(ServerLevel level, Hunt h) {
        CitizenEntity e = body(level, h.guard);
        if (e != null) e.mark(0);
    }

    private static void hunts(ServerLevel level) {
        if (HUNTS.isEmpty()) return;
        for (Hunt h : List.copyOf(HUNTS.values())) {
            CitizenEntity guard = body(level, h.guard);
            ServerPlayer p = level.getPlayerByUUID(h.player) instanceof ServerPlayer x ? x : null;
            if (guard == null || p == null || p.isSpectator() || p.isDeadOrDying()) {
                stop(level, h, false);
                continue;
            }
            h.ticks += 4;
            double far = p.distanceToSqr(guard);
            if (h.caught < 0) {
                if (far < 7.5) {
                    h.caught = 0;
                    guard.getNavigation().stop();
                    Reactions.act(level, guard, Gesture.POINT, SoundEvents.VILLAGER_NO);
                    if (p.containerMenu == p.inventoryMenu) PersonMenu.open(p, h.guard);
                } else if (h.ticks > CHASE || far > 40 * 40) stop(level, h, true);
                continue;
            }
            if (far > 81) {                                     // vytrhol sa
                h.caught = -1;
                continue;
            }
            // Kým si hráč číta možnosti, stráž čaká trikrát dlhšie.
            boolean reads = p.containerMenu instanceof PersonMenu m && h.guard.equals(m.person());
            h.caught += 4;
            if (h.caught >= (reads ? WAIT * 3 : WAIT)) seize(level, p, h);
        }
    }

    private static void stop(ServerLevel level, Hunt h, boolean escaped) {
        HUNTS.remove(h.player);
        calm(level, h);
        RESTING.put(h.player, level.getGameTime() + REST);
        if (!escaped) return;
        h.what.fine = Law.raise(h.what.fine, h.what.base);
        show(level, h.what);
        LawData.get(level.getServer()).setDirty();
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(h.player);
        if (p != null) p.sendOverlayMessage(Component.translatable("realms_civilization.law.escaped", h.what.fine));
    }

    /** Kto stojí a neplatí, tomu stráž vezme, čo má; zvyšok dlhuje, ale dnes má pokoj. */
    private static void seize(ServerLevel level, ServerPlayer p, Hunt h) {
        MinecraftServer server = level.getServer();
        Case c = h.what;
        long sum = Math.min(c.fine, funds(p));
        if (sum > 0) pay(p, c, sum);
        if (sum >= c.fine) {
            close(level, c);
        } else {
            c.fine -= sum;
            c.free = CivilizationService.day(server);
            show(level, c);
            stop(level, h, false);
        }
        p.sendSystemMessage(Component.translatable("realms_civilization.law.seized", sum));
        if (p.containerMenu instanceof PersonMenu m && h.guard.equals(m.person())) p.closeContainer();
        dirty(server);
    }

    // ------------------------------------------------------------------ peniaze

    private static long cash(ServerPlayer p) {
        long sum = 0;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) sum += EconomyService.cashValue(s);
        return sum;
    }

    /** Koľko vie hráč zaplatiť: účet a bankovky v batohu. */
    public static long funds(ServerPlayer p) { return MoneyService.ledger(p.level().getServer()).balance(EconomyService.account(p).id()) + cash(p); }

    /** Pripraví sumu na účte hráča; čo tam chýba, doplní bankovkami z batohu. */
    private static @Nullable String ready(ServerPlayer p, long sum) {
        String own = EconomyService.account(p).id();
        long short_ = sum - MoneyService.ledger(p.level().getServer()).balance(own);
        if (short_ > cash(p) || short_ > 0 && !BankService.depositFromInventory(p, short_, false).ok()) return null;
        return own;
    }

    /** Zaplatí obyvateľovi. */
    private static boolean give(ServerPlayer p, Settlement s, @Nullable Citizen to, TxType type, long sum, String memo) {
        MinecraftServer server = p.level().getServer();
        if (sum <= 0) return true;
        String own = ready(p, sum);
        if (own == null) return false;
        if (to != null && s.budget().open && CivilizationService.state(server).citizen(to.id()) != null) return Purses.gain(bank(server), s, to, own, type, sum, memo);
        String other = s.budget().open ? Purses.treasury(s) : HouseService.town(server);
        return !other.isEmpty() && MoneyService.ledger(server).transfer(type, own, other, sum, memo, null, CivilizationService.day(server), CivilizationService.time(server)).ok();
    }

    /** Pokuta: najprv dostane svoje okradnutý, potom ľudia, ktorým sa krivda stala, zvyšok ide do pokladnice. */
    private static boolean pay(ServerPlayer p, Case c, long sum) {
        MinecraftServer server = p.level().getServer();
        CivilizationState state = CivilizationService.state(server);
        Settlement s = state.settlement(UUID.fromString(c.settlement));
        if (s == null || ready(p, sum) == null) return false;
        long back = Math.min(sum, c.stolen + (c.base - c.stolen) / 4);
        if (!give(p, s, state.citizen(UUID.fromString(c.victim)), TxType.FINE, back, "realms_civilization.tx.fine")) return false;
        if (sum > back && give(p, s, null, TxType.FINE, sum - back, "realms_civilization.tx.fine") && s.budget().open) s.budget().book(CivilizationService.day(server), Budget.Flow.FINES, sum - back);
        c.stolen = Math.max(0, c.stolen - back);
        return true;
    }

    // ------------------------------------------------------------------ rozhovor

    private static PersonSnapshot.Choice choice(int id, String key, long sum, boolean open) {
        return new PersonSnapshot.Choice(id, "realms_civilization.law.choice." + key, "realms_civilization.law.choice." + key + ".text", sum, open);
    }

    private static PersonSnapshot.@Nullable Plea plea(ServerPlayer sp, UUID person) {
        MinecraftServer server = sp.level().getServer();
        Found f = find(person);
        long have = funds(sp);
        if (f != null && f.incident.player.equals(sp.getUUID()) && f.witness.runs()) {
            Incident i = f.incident;
            Witness w = f.witness;
            long fine = Law.fine(i.crime, i.stolen, wage(server)), amends = Law.amends(i.crime, i.stolen, wage(server)), bribe = Law.bribe(fine);
            Mind m = Minds.of(server, person);
            int honest = m.trait(person, Trait.HONESTY), brave = m.trait(person, Trait.COURAGE);
            String hint = Math.abs(honest - 50) >= Math.abs(brave - 50) ? honest >= 55 ? "honest" : "greedy" : brave >= 50 ? "brave" : "timid";
            return new PersonSnapshot.Plea("realms_civilization.law.witness", "realms_civilization.law.saw." + w.sight.key() + "." + i.crime.key(), List.of(), "realms_civilization.law.hint." + hint, w.sight.mark, List.of(
                    choice(AMENDS, "amends", amends, have >= amends),
                    choice(BRIBE, "bribe", bribe, have >= bribe && !w.tried.contains(BRIBE)),
                    choice(THREAT, "threat", 0, !w.tried.contains(THREAT))));
        }
        Citizen c = CivilizationService.state(server).citizen(person);
        if (c == null || c.job() != Job.GUARD || cases(server).isEmpty()) return null;
        Case k = charge(sp, c);
        if (k == null) return null;
        long hush = k.fine * 3 / 4;
        List<PersonSnapshot.Choice> all = new ArrayList<>();
        all.add(choice(FINE, "fine", k.fine, have >= k.fine));
        all.add(choice(HUSH, "hush", hush, have >= hush && !HUSHED.contains(person + k.id)));
        return new PersonSnapshot.Plea("realms_civilization.law.guard", "realms_civilization.law.charge." + k.crime.key(), List.of(k.victimName), "realms_civilization.law.hint.guard", 4, all);
    }

    /** Stráže, ktoré v tomto prípade už úplatok odmietli. */
    private static final Set<String> HUSHED = new HashSet<>();

    /** Za čo môže hráč u tejto stráže zaplatiť: prípad, pre ktorý ho stíha, alebo ku ktorému sa prizná sám. */
    private static @Nullable Case charge(ServerPlayer sp, Citizen guard) {
        Hunt h = HUNTS.get(sp.getUUID());
        if (h != null && h.guard.equals(guard.id())) return h.what;
        Case c = wanted(sp, guard.settlement());
        if (c != null) return c;
        String me = Minds.guise(sp).id(), town = guard.settlement().toString();
        for (Case k : cases(sp.level().getServer())) if (k.settlement.equals(town) && k.who.equals(me)) return k;
        return null;
    }

    private static void choose(ServerPlayer sp, UUID person, int choice) {
        ServerLevel level = sp.level();
        MinecraftServer server = level.getServer();
        CitizenEntity body = body(level, person);
        if (body == null || body.distanceToSqr(sp) > 100) return;
        Minds.Guise me = Minds.guise(sp);
        Mind m = Minds.of(server, person);
        long day = Minds.day(server);
        int fear = m.level(Emotion.FEAR, me.id(), day);
        Found f = find(person);
        if (choice <= THREAT) {
            if (f == null) return;
            Incident i = f.incident;
            Settlement s = CivilizationService.state(server).settlement(i.settlement);
            if (s == null) return;
            long fine = Law.fine(i.crime, i.stolen, wage(server));
            CivilizationState state = CivilizationService.state(server);
            boolean done = false;
            String say = "";
            switch (choice) {
                case AMENDS -> {
                    long sum = Law.amends(i.crime, i.stolen, wage(server));
                    if (!give(sp, s, state.citizen(i.victim), TxType.FINE, sum, "realms_civilization.tx.amends")) return;
                    Minds.happen(server, i.victim, Happening.AMENDS, me.id(), me.name());
                    // Vec je vybavená pre všetkých, ktorí ešte neboli pri stráži.
                    for (Witness w : i.seen.values()) if (!w.citizen.equals(i.victim)) Minds.happen(server, w.citizen, Happening.AMENDS, me.id(), me.name());
                    if (i.known != null) close(level, i.known);
                    end(level, i);
                    done = true;
                    say = "amends";
                }
                case BRIBE -> {
                    if (Law.bribed(m.trait(person, Trait.HONESTY), m.tie(me.id()).trust, fear)) {
                        if (!give(sp, s, state.citizen(person), TxType.BRIBE, Law.bribe(fine), "realms_civilization.tx.hush")) return;
                        Minds.happen(server, person, Happening.BRIBED, me.id(), me.name());
                        drop(level, i, f.witness);
                        done = true;
                        say = "bribed";
                    } else say = "honest";
                }
                default -> {
                    if (Law.scared(m.trait(person, Trait.COURAGE), fear, Reactions.armed(sp))) {
                        Minds.happen(server, person, Happening.THREATENED, me.id(), me.name());
                        drop(level, i, f.witness);
                        done = true;
                        say = "scared";
                    } else {
                        Minds.happen(server, person, Happening.QUARREL, me.id(), me.name());
                        say = "brave";
                    }
                }
            }
            if (!done) f.witness.tried.add(choice);
            Reactions.act(level, body, say.equals("scared") ? Gesture.COWER : done ? Gesture.TALK : Gesture.FIST, done && choice != THREAT ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO);
            dirty(server);
            PersonMenu.send(sp, "realms_civilization.law.say." + say);
            return;
        }
        Citizen c = CivilizationService.state(server).citizen(person);
        Case k = c == null ? null : charge(sp, c);
        if (k == null) return;
        if (choice == FINE) {
            if (!pay(sp, k, k.fine)) return;
            close(level, k);
            Reactions.act(level, body, Gesture.TALK, SoundEvents.VILLAGER_YES);
            PersonMenu.send(sp, "realms_civilization.law.say.paid");
        } else if (Law.bribed(m.trait(person, Trait.HONESTY) + 5, m.tie(me.id()).trust, fear)) {
            Settlement s = CivilizationService.state(server).settlement(c.settlement());
            if (s == null || !give(sp, s, c, TxType.BRIBE, k.fine * 3 / 4, "realms_civilization.tx.hush")) return;
            close(level, k);
            Reactions.act(level, body, Gesture.TALK, SoundEvents.VILLAGER_YES);
            PersonMenu.send(sp, "realms_civilization.law.say.bribed");
        } else {
            HUSHED.add(person + k.id);
            k.fine = Law.raise(k.fine, k.base);
            show(level, k);
            dirty(server);
            Reactions.act(level, body, Gesture.FIST, SoundEvents.VILLAGER_NO);
            PersonMenu.send(sp, "realms_civilization.law.say.guard");
        }
    }

    // ------------------------------------------------------------------ skúšobné

    public static int devIncidents() { return INCIDENTS.size(); }

    public static @Nullable Sight devSight(UUID citizen) {
        Witness w = errand(citizen);
        return w == null ? null : w.sight;
    }
}
