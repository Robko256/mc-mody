package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.TaleBlock;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Tale;
import sk.realms.civilization.core.Tale.Clue;
import sk.realms.civilization.core.Tale.Stage;
import sk.realms.economy.content.CentralSeat;
import sk.realms.economy.content.Gesture;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.PersonMenu;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Rumor;
import sk.realms.economy.net.PersonSnapshot;
import sk.realms.economy.people.Look;
import sk.realms.economy.people.Surnames;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.GuideTrack;

/**
 * Prvý príbeh: pekárka Etela (docs/civilization/41). Hráč má všetky moci, ale Hollow zaplatila ona: Supreme jej vzal smútok za synom.
 * Príde si po hráča sama, pri stole sedí na chlapcovom mieste, stopy v dome ho dovedú k zamknutej izbe a tam sa raz a navždy rozhodne.
 * Beží len pre člena Elity a len v prvom meste, kde jej dom stojí.
 */
public final class TaleService {
    public static final String ETELA = "etela", PLAN = "trade_house_etela", CHAPTER = "realms_civilization.tale";
    private static final int COME = 1, LATER = 2, ASK = 3, TAKE = 4, RETURN = 5, NOT_YET = 6;
    /** Koľko sekúnd po príchode do mesta sa ozve a na akú diaľku po hráča ide sama; ďalej sa objaví za jeho chrbtom. */
    private static final int SETTLE = 30, NEAR = 26, HOUSE = 20;

    /** Kde má človek z príbehu práve byť, kam sa pozerať, či tam sedí a čo pri tom robí. */
    public record Post(BlockPos at, @Nullable BlockPos look, boolean sit, @Nullable Gesture act) { }

    private record Cue(int at, Runnable what) { }

    private static final List<Cue> CUES = new ArrayList<>();
    /** Testy a snímky: hráč, pre ktorého príbeh beží aj bez Elity. */
    private static @Nullable UUID dev;
    /** Sekundy od rozhodnutia: ako dlho ešte smúti a ako dlho má hra mlčať o všetkom ostatnom. */
    private static int mourning, silence;
    /** Koľko sekúnd bez prestávky je hráč vo svete ľudí. Úvodná scéna Elity sa hrá v inej dimenzii, po nej sa ráta odznova. */
    private static final Map<UUID, Integer> HERE = new java.util.HashMap<>();
    /** Koľko sekúnd ešte počká pri hráčovi, kým jej na pozvanie odpovie. */
    private static int waiting;
    /** Koľko smúti spolu a koľko z toho ešte stojí pred hráčom, kým sa vyberie k hrobu. */
    private static final int MOURN = 120, STAY = 14;

    private TaleService() {
    }

    public static void register() {
        PersonMenu.addPleas(new PersonMenu.Pleas() {
            @Override public PersonSnapshot.@Nullable Plea plea(ServerPlayer sp, UUID person) { return TaleService.plea(sp, person); }
            @Override public void choose(ServerPlayer sp, UUID person, int choice) { TaleService.choose(sp, person, choice); }
        });
    }

    public static void reset() {
        CUES.clear();
        HERE.clear();
        mourning = silence = waiting = 0;
        dev = null;
    }

    // ------------------------------------------------------------------ záznam

    public static @Nullable Tale of(MinecraftServer server) { return TaleData.get(server).book.of(ETELA); }

    private static void save(MinecraftServer server) { TaleData.get(server).setDirty(); }

    private static @Nullable Citizen etela(MinecraftServer server, Tale t) { return t.person.isEmpty() ? null : CivilizationService.state(server).citizen(UUID.fromString(t.person)); }

    private static @Nullable CitizenEntity body(ServerLevel level, Tale t) {
        Citizen c = etela(level.getServer(), t);
        return c != null && c.body() != null && level.getEntity(c.body()) instanceof CitizenEntity e ? e : null;
    }

    private static @Nullable ServerPlayer hero(MinecraftServer server, Tale t) {
        ServerPlayer p = t.hero.isEmpty() ? null : server.getPlayerList().getPlayer(UUID.fromString(t.hero));
        return p != null && p.level().dimension() == Level.OVERWORLD && p.isAlive() ? p : null;
    }

    private static boolean chosen(MinecraftServer server, UUID player) {
        if (player.equals(dev)) return true;
        var circle = CivilizationApi.circle();
        return circle != null && circle.member(server, player);
    }

    private static @Nullable BlockPos spot(Tale t, String key) {
        Long at = t.spots.get(key);
        return at == null ? null : BlockPos.of(at);
    }

    private static boolean is(Tale t, String key, BlockPos pos) { return pos.equals(spot(t, key)); }

    /** Pre sprievodcu: kam má hráč ísť. */
    public static @Nullable BlockPos guide(MinecraftServer server, String key) {
        Tale t = of(server);
        if (t == null) return null;
        if (key.equals("clue")) return spot(t, t.clues.contains(Clue.MARKS) ? "grave" : "marks");
        if (!key.equals("etela")) return spot(t, key);
        return server.overworld() instanceof ServerLevel l && body(l, t) instanceof CitizenEntity e ? e.blockPosition() : spot(t, "seat");
    }

    /** Rozhodnutie práve padlo: sprievodca ešte neposiela hráča za ničím iným. */
    public static boolean silent() { return silence > 0; }

    public static boolean hero(MinecraftServer server, UUID player) {
        Tale t = of(server);
        return t != null && t.hero.equals(player.toString());
    }

    // ------------------------------------------------------------------ vznik mesta

    /** Nasťahuje Etelu do jej domu. Volá sa raz, pri stavbe prvého mesta, skôr než dostanú postele ostatní. */
    static void settle(ServerLevel level, Settlement s) {
        MinecraftServer server = level.getServer();
        if (of(server) != null) return;
        CivilizationState state = CivilizationService.state(server);
        Site house = state.sitesOf(s.id()).stream().filter(x -> x.plan().equals(PLAN) && x.done()).findFirst().orElse(null);
        if (house == null) return;
        Tale t = new Tale();
        List<BlockPos> plates = new ArrayList<>();
        var box = house.box().inflatedBy(1);
        BlockPos bed = null;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState b = level.getBlockState(p);
            String key = b.is(CivContent.LOW_CHAIR.get()) ? "chair" : b.is(CivContent.HEIGHT_MARKS.get()) ? "marks" : b.is(CivContent.CHILD_DRAWING.get()) ? "drawing" : b.is(CivContent.WOODEN_HORSE.get()) ? "horse"
                    : b.is(CivContent.CHILD_BED.get()) ? "bed" : b.is(CivContent.HEADSTONE.get()) ? "grave" : null;
            if (key != null) t.spots.put(key, p.asLong());
            else if (b.is(CivContent.PLACE_SETTING.get())) plates.add(p.immutable());
            else if (b.getBlock() instanceof BedBlock && b.getValue(BedBlock.PART) == BedPart.HEAD) bed = p.immutable();
        }
        BlockPos chair = spot(t, "chair"), drawing = spot(t, "drawing");
        if (chair == null || drawing == null || bed == null || plates.size() != 2) return;
        plates.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(chair)));
        t.spots.put("plate", plates.getFirst().asLong());
        t.spots.put("hers", plates.getLast().asLong());
        // Jej stolička je na druhom konci stola, dvere izby sú v tej istej stene ako kresba.
        BlockPos table = plates.getLast().below();
        t.spots.put("seat", table.offset(table.getX() - plates.getFirst().getX(), 0, table.getZ() - plates.getFirst().getZ()).asLong());
        for (BlockPos p : BlockPos.betweenClosed(drawing.offset(-4, -1, -4), drawing.offset(4, -1, 4)))
            if (level.getBlockState(p).getBlock() instanceof DoorBlock && level.getBlockState(p).getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) t.spots.put("door", p.asLong());
        if (spot(t, "door") == null) return;
        Direction out = level.getBlockState(drawing).getValue(HorizontalDirectionalBlock.FACING).getOpposite();
        t.spots.put("landing", spot(t, "door").relative(out, 2).asLong());
        // Pri hrobe stojí tvárou k menu, nie na ňom.
        BlockPos grave = spot(t, "grave");
        if (grave != null) t.spots.put("mourn", grave.relative(level.getBlockState(grave).getValue(HorizontalDirectionalBlock.FACING)).asLong());

        Citizen c = new Citizen(UUID.randomUUID(), s.id(), "Etela", Surnames.at(true, 17), true, Look.of(true, 1, 2, 4, 3, 0, 0, 1), 36, CivilizationService.time(server), Role.SETTLER);
        sk.realms.civilization.core.People.educate(c);
        c.setHome(bed);
        c.bound = true;
        state.sitesOf(s.id()).stream().filter(x -> x.kind() == sk.realms.civilization.build.Blueprint.Kind.BAKERY).findFirst().ifPresent(x -> {
            c.setJob(Job.BAKER);
            c.setWork(x.id());
            c.setSkill(Job.BAKER, 90);
        });
        state.addCitizen(c);
        Hooks.citizen(server, c, sk.realms.civilization.api.CitizenEvent.Kind.ARRIVED);
        MoneyService.arrived(server, s, c);
        t.person = c.id().toString();
        TaleData.get(server).book.tales.put(ETELA, t);
        save(server);
    }

    // ------------------------------------------------------------------ priebeh

    public static void tick(MinecraftServer server) {
        if (!CUES.isEmpty()) {
            int now = server.getTickCount();
            for (Cue c : List.copyOf(CUES)) if (c.at <= now) {
                CUES.remove(c);
                c.what.run();
            }
        }
        if (server.getTickCount() % 20 != 7) return;
        Tale t = of(server);
        if (t == null) return;
        Citizen c = etela(server, t);
        if (c != null) c.bound = true;
        else if (!t.stage.over() && t.stage != Stage.LOST) {
            // Umrela skôr, než sa čokoľvek vyriešilo. Smrť je konečná aj tu.
            move(server, t, Stage.LOST);
            ServerPlayer p = hero(server, t);
            if (p != null) scene(p, "lost", 0);
        }
        ServerLevel level = server.overworld();
        if (t.stage == Stage.WAIT) begin(level, t);
        else if (t.stage == Stage.TRUTH || t.stage == Stage.KEY) room(level, t);
        if (mourning > 0) mourning--;
        if (silence > 0) silence--;
        if (waiting > 0 && (hero(server, t) == null || !(hero(server, t).containerMenu instanceof PersonMenu))) waiting--;
        CitizenEntity e = body(level, t);
        if (e != null && t.stage != Stage.WAIT && !e.isSleeping() && level.getNearestPlayer(e, 24) != null) alive(level, t, e);
    }

    /** Prvé ráno, chvíľu po príchode: vyberie sa za hráčom. */
    private static void begin(ServerLevel level, Tale t) {
        MinecraftServer server = level.getServer();
        HERE.keySet().removeIf(id -> !(level.getPlayerByUUID(id) instanceof ServerPlayer p) || p.isRemoved());
        for (ServerPlayer p : level.players()) HERE.merge(p.getUUID(), 1, Integer::sum);
        CitizenEntity e = body(level, t);
        if (level.isDarkOutside() || e == null || e.isSleeping()) return;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || HERE.getOrDefault(p.getUUID(), 0) < SETTLE || !chosen(server, p.getUUID()) || p.containerMenu != p.inventoryMenu || p.isPassenger()) continue;
            Settlement s = CivilizationService.state(server).settlement(e.settlementId());
            if (s == null || !s.contains(p.blockPosition())) continue;
            if (e.distanceToSqr(p) > NEAR * NEAR) {
                BlockPos at = behind(level, p);
                if (at == null) continue;
                e.getNavigation().stop();
                e.sit(false);
                e.teleportTo(at.getX() + .5, at.getY(), at.getZ() + .5);
            }
            t.hero = p.getUUID().toString();
            move(server, t, Stage.COMING);
            return;
        }
    }

    /** Miesto pod oblohou v chrbte hráča, kam práve nevidí. */
    private static @Nullable BlockPos behind(ServerLevel level, ServerPlayer p) {
        float yaw = p.getYHeadRot();
        for (int far = 18; far >= 8; far -= 2) for (int side : new int[]{0, 25, -25, 50, -50}) {
            Vec3 way = Vec3.directionFromRotation(0, yaw + 180 + side).scale(far);
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(p.getX() + way.x, p.getY(), p.getZ() + way.z));
            if (Math.abs(at.getY() - p.getY()) <= 2 && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP) && level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return at;
        }
        return null;
    }

    private static void move(MinecraftServer server, Tale t, Stage to) {
        t.stage = to;
        save(server);
    }

    /** Za kým práve ide. */
    static @Nullable ServerPlayer visiting(CitizenEntity mob) {
        Tale t = tale(mob);
        ServerPlayer p = t == null || t.stage != Stage.COMING ? null : hero(((ServerLevel) mob.level()).getServer(), t);
        return p != null && !p.isSpectator() && p.distanceToSqr(mob) < 100 * 100 ? p : null;
    }

    /** Došla k hráčovi: pozve ho k stolu. {@code false} = tento človek príbeh nemá. */
    static boolean arrived(CitizenEntity mob, ServerPlayer p) {
        Tale t = tale(mob);
        if (t == null || t.stage != Stage.COMING) return false;
        move(p.level().getServer(), t, Stage.INVITED);
        waiting = 10;
        if (GuideTrack.chosen(p).isEmpty()) GuideTrack.choose(p, CHAPTER);
        mob.say("realms_civilization.tale.say.invite", 160);
        sk.realms.economy.mind.Reactions.act(p.level(), mob, Gesture.WAVE, SoundEvents.VILLAGER_YES);
        // Najprv ju má vidieť a počuť, karta príde až potom.
        after(p, 50, () -> { if (p.containerMenu == p.inventoryMenu && t.stage == Stage.INVITED && mob.isAlive() && mob.distanceToSqr(p) < 64) PersonMenu.open(p, mob.citizenId()); });
        return true;
    }

    private static @Nullable Tale tale(CitizenEntity mob) {
        if (mob.citizenId() == null || !(mob.level() instanceof ServerLevel l)) return null;
        Tale t = of(l.getServer());
        return t != null && t.person.equals(mob.citizenId().toString()) ? t : null;
    }

    /** Kde má byť, kým príbeh beží a po ňom; {@code null} = žije svoj bežný deň. */
    static @Nullable Post post(CitizenEntity mob) {
        Tale t = tale(mob);
        if (t == null || t.stage == Stage.WAIT || t.stage == Stage.COMING || t.stage == Stage.LOST) return null;
        ServerLevel level = (ServerLevel) mob.level();
        ServerPlayer p = hero(level.getServer(), t);
        int clock = WorkService.clock(level);
        boolean evening = WorkService.evening(clock);
        BlockPos grave = spot(t, "grave"), mourn = spot(t, "mourn");
        return switch (t.stage) {
            case INVITED, FED -> {
                if (waiting > 0 && p != null) yield new Post(mob.blockPosition(), p.blockPosition(), false, null);
                BlockPos hers = spot(t, "hers");
                yield p != null && p.blockPosition().closerThan(hers, 9) ? new Post(spot(t, "seat"), hers, true, null) : new Post(spot(t, "seat").relative(side(t)), hers, false, Gesture.WIPE);
            }
            case KEY -> new Post(spot(t, "seat").relative(side(t)), spot(t, "hers"), false, null);
            case TRUTH -> new Post(spot(t, "landing"), spot(t, "door"), false, null);
            // Keď sa jej smútok vráti, chvíľu len plače, potom ide k hrobu; potom tam chodí každý podvečer.
            case RETURNED -> mourning > MOURN - STAY ? new Post(spot(t, "landing"), spot(t, "door"), false, Gesture.SAD) : mourn != null && (mourning > 0 || evening && !level.isDarkOutside()) ? new Post(mourn, grave, false, mourning > 0 ? Gesture.SAD : null) : null;
            case TAKEN -> silence > 10 ? new Post(spot(t, "landing"), spot(t, "door"), false, null) : null;
            default -> null;
        };
    }

    /** Čím odpovie na ulici: kým nič necíti, nemá bežné reči ostatných. {@code null} = hovorí ako každý. */
    static @Nullable String voice(MinecraftServer server, Citizen c) {
        Tale t = c.bound ? of(server) : null;
        if (t == null || !t.person.equals(c.id().toString()) || t.stage == Stage.WAIT || t.stage == Stage.RETURNED) return null;
        return "realms_civilization.tale." + (t.stage == Stage.TAKEN ? "idle.serve." : "idle.empty.") + server.overworld().getRandom().nextInt(3);
    }

    /** Voľná strana vedľa jej stoličky, odkiaľ obsluhuje stôl. */
    private static Direction side(Tale t) {
        BlockPos a = spot(t, "seat"), b = spot(t, "hers").below();
        return Direction.getNearest(b.getX() - a.getX(), 0, b.getZ() - a.getZ(), Direction.NORTH).getCounterClockWise();
    }

    /** Raz za sekundu: aby nikdy nestála ako socha. */
    private static void alive(ServerLevel level, Tale t, CitizenEntity e) {
        Post at = post(e);
        if (at != null && at.act != null && e.blockPosition().closerThan(at.at, 1.6) && level.getServer().getTickCount() / 20 % 4 == 0) at.act.play(e);
        if (!e.said().isEmpty() || level.getRandom().nextInt(9) != 0) return;
        String idle = switch (t.stage) {
            case INVITED -> "idle.table";
            case FED, KEY -> "idle.empty";
            case RETURNED -> at != null ? "idle.grave" : null;
            case TAKEN -> hero(level.getServer(), t) instanceof ServerPlayer p && p.distanceToSqr(e) < 64 ? "idle.serve" : null;
            default -> null;
        };
        if (idle != null) e.say("realms_civilization.tale." + idle + "." + level.getRandom().nextInt(3), 90);
    }

    // ------------------------------------------------------------------ stopy

    /** Klik na vec v dome; {@code true} = klik patrí príbehu. */
    public static boolean use(ServerPlayer p, BlockPos pos) {
        MinecraftServer server = p.level().getServer();
        Tale t = of(server);
        if (t == null || p.level().dimension() != Level.OVERWORLD || p.isSpectator()) return false;
        BlockPos door = spot(t, "door");
        boolean mine = t.hero.equals(p.getUUID().toString());
        if (pos.equals(door) || pos.equals(door.above())) {
            if (!t.locked()) return false;
            p.level().playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, .8F, .9F);
            tell(p, "clue.door");
            if (mine && t.stage == Stage.FED) notice(p, t, Clue.DOOR);
            return true;
        }
        if (!mine || t.stage == Stage.LOST || t.stage == Stage.WAIT) return false;
        if (is(t, "plate", pos) || is(t, "chair", pos)) {
            if (t.stage == Stage.INVITED || t.stage == Stage.COMING || t.stage == Stage.RETURNED && is(t, "plate", pos)) return eat(p, t);
            if (is(t, "chair", pos) && t.stage == Stage.FED) notice(p, t, Clue.CHAIR);
            tell(p, is(t, "chair", pos) ? "clue.chair" : "clue.plate");
            return true;
        }
        if (is(t, "marks", pos)) return look(p, t, Clue.MARKS);
        if (is(t, "grave", pos)) {
            if (t.stage != Stage.TAKEN) return look(p, t, Clue.GRAVE);
            tell(p, "clue.nobody");
            return true;
        }
        if (is(t, "bed", pos) || is(t, "horse", pos)) {
            tell(p, is(t, "bed", pos) ? "clue.bed" : "clue.horse");
            return true;
        }
        if (is(t, "drawing", pos)) {
            if (t.stage == Stage.KEY) truth(p, t);
            else tell(p, "clue.drawing");
            return true;
        }
        return false;
    }

    private static boolean look(ServerPlayer p, Tale t, Clue c) {
        tell(p, "clue." + c.key());
        if (t.stage == Stage.FED) notice(p, t, c);
        return true;
    }

    private static void notice(ServerPlayer p, Tale t, Clue c) {
        boolean enough = t.notice(c);
        save(p.level().getServer());
        if (!enough) return;
        after(p, 70, () -> tell(p, "clue.enough"));
        CitizenEntity e = body(p.level(), t);
        if (e != null) after(p, 70, () -> Gesture.GASP.play(e));
    }

    /** Sadne si na chlapcovo miesto a zje jeho večeru. */
    private static boolean eat(ServerPlayer p, Tale t) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        BlockPos plate = spot(t, "plate");
        BlockState b = level.getBlockState(plate);
        boolean first = t.stage != Stage.RETURNED;
        if (!b.is(CivContent.PLACE_SETTING.get()) || !b.getValue(TaleBlock.Setting.FULL)) {
            tell(p, "clue.eaten");
            return true;
        }
        if (first) {
            BlockPos chair = spot(t, "chair");
            if (level.getBlockState(chair).is(CivContent.LOW_CHAIR.get())) CentralSeat.sit(p, chair);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(spot(t, "seat")).add(0, .7, 0));
        }
        level.setBlock(plate, b.setValue(TaleBlock.Setting.FULL, false), Block.UPDATE_ALL);
        level.playSound(null, plate, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, .8F, 1);
        p.getFoodData().eat(8, .8F);
        t.ate = CivilizationService.day(server);
        CitizenEntity e = body(level, t);
        if (!first) {
            // Domov, ktorý si zaslúžil: deň dlhší dych. Varuje ho, ak sa na neho niekto chystá.
            p.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 24_000, 1, false, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 0, false, false, true));
            save(server);
            var bad = CivilizationApi.whispers(server).stream().filter(w -> !w.kind().equals("back")).findFirst();
            tell(p, "hint.home");
            if (e != null) e.say(bad.map(w -> "realms_civilization.tale.say.warn|" + w.name()).orElse("realms_civilization.tale.say.home"), 140);
            return true;
        }
        move(server, t, Stage.FED);
        say(p, t, 15, "eat.0", Gesture.TALK);
        say(p, t, 110, "eat.1", null);
        after(p, 205, () -> tell(p, "hint.look"));
        return true;
    }

    /** Kto do izby len vošiel a na kresbu neklikol, uvidí ju po chvíli aj tak. */
    private static int inside;

    private static void room(ServerLevel level, Tale t) {
        ServerPlayer p = hero(level.getServer(), t);
        if (p == null || t.stage != Stage.KEY || !p.blockPosition().closerThan(spot(t, "drawing"), 2.6) || !inRoom(level, t, p)) {
            inside = 0;
            return;
        }
        if (inside == 0) tell(p, "hint.room");
        if (++inside >= 9) truth(p, t);
    }

    private static boolean inRoom(ServerLevel level, Tale t, ServerPlayer p) {
        BlockPos door = spot(t, "door"), landing = spot(t, "landing");
        Vec3 way = Vec3.atLowerCornerOf(door.subtract(landing));
        return p.position().subtract(Vec3.atBottomCenterOf(door)).dot(way) > .5 && Math.abs(p.getY() - door.getY()) < 2;
    }

    /** Kresba: mama, chlapec a niekto bez tváre. Hollow v hráčovi sa pohne. */
    private static void truth(ServerPlayer p, Tale t) {
        inside = 0;
        move(p.level().getServer(), t, Stage.TRUTH);
        hook(p, "truth", Vec3.atCenterOf(spot(t, "drawing")));
        p.level().playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 1.6F, .7F);
        for (int i = 0; i < 4; i++) scene(p, "truth." + i, 10 + i * 85);
        for (int i = 1; i < 5; i++) after(p, i * 70, () -> p.level().playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 1.4F, .7F));
        after(p, 360, () -> tell(p, "hint.decide"));
        say(p, t, 300, "found", null);
    }

    // ------------------------------------------------------------------ karta

    private static PersonSnapshot.Choice choice(int id, String key, boolean open) { return new PersonSnapshot.Choice(id, "realms_civilization.tale.choice." + key, "realms_civilization.tale.choice." + key + ".text", 0, open); }

    private static PersonSnapshot.@Nullable Plea plea(ServerPlayer sp, UUID person) {
        Tale t = of(sp.level().getServer());
        if (t == null || !t.person.equals(person.toString()) || !t.hero.equals(sp.getUUID().toString())) return null;
        List<PersonSnapshot.Choice> all = switch (t.stage) {
            case INVITED -> List.of(choice(COME, "come", true), choice(LATER, "later", true));
            case FED -> List.of(choice(ASK, t.ready() ? "ask" : "ask.early", t.ready()));
            case TRUTH -> List.of(choice(RETURN, "return", true), choice(TAKE, "take", true), choice(NOT_YET, "notyet", true));
            default -> List.of();
        };
        if (all.isEmpty()) return null;
        String at = "realms_civilization.tale.card." + t.stage.name().toLowerCase(java.util.Locale.ROOT);
        return new PersonSnapshot.Plea(at, at + ".text", List.of(), t.ready() ? at + ".ready" : at + ".hint", 0, all);
    }

    private static void choose(ServerPlayer sp, UUID person, int choice) {
        MinecraftServer server = sp.level().getServer();
        Tale t = of(server);
        CitizenEntity e = t == null ? null : body(sp.level(), t);
        if (e == null || !t.person.equals(person.toString()) || !t.hero.equals(sp.getUUID().toString()) || e.distanceToSqr(sp) > 100) return;
        switch (choice) {
            case COME, LATER -> {
                if (t.stage != Stage.INVITED) return;
                sp.closeContainer();
                waiting = 2;
                say(sp, t, 1, choice == COME ? "come" : "later", Gesture.POINT);
                after(sp, 60, () -> tell(sp, "hint.way"));
            }
            case ASK -> {
                if (!t.ready()) return;
                move(server, t, Stage.KEY);
                sp.closeContainer();
                if (sp.isPassenger()) sp.stopRiding();
                for (int i = 0; i < 4; i++) say(sp, t, 1 + i * 100, "vit." + i, i == 3 ? Gesture.DEAL : Gesture.TALK);
                after(sp, 330, () -> {
                    sp.level().playSound(null, sp.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, .8F, 1.6F);
                    tell(sp, "hint.key");
                });
            }
            case NOT_YET -> {
                sp.closeContainer();
                say(sp, t, 1, "wait", null);
            }
            case RETURN, TAKE -> {
                if (t.stage != Stage.TRUTH) return;
                sp.closeContainer();
                if (choice == RETURN) giveBack(sp, t, e);
                else takeRest(sp, t, e);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ rozhodnutie

    /** Smútok sa jej vráti. Moc hráčovi ostane, ale odteraz pri nej cíti to, čo cíti ona. */
    private static void giveBack(ServerPlayer p, Tale t, CitizenEntity e) {
        MinecraftServer server = p.level().getServer();
        t.day = CivilizationService.day(server);
        move(server, t, Stage.RETURNED);
        mourning = MOURN;
        Citizen c = e.citizen();
        Minds.Guise me = Minds.guise(p);
        c.grief = 30;
        Minds.happen(server, c.id(), Happening.LOSS, "", "Vít");
        Minds.happen(server, c.id(), Happening.HELPED, me.id(), me.name());
        LivesService.fate(server, c.id(), f -> {
            f.garb = "widow";
            f.tell(Minds.day(server), "tale.returned", me.name());
        });
        news(server, c, Rumor.Topic.KIND, me, 6);
        hook(p, "returned", e.position().add(0, 1.3, 0));
        Gesture.SAD.play(e);
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 200, 0, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 2, false, false, false));
        say(p, t, 20, "return.0", Gesture.SAD);
        say(p, t, 130, "return.1", Gesture.SAD);
        for (int i = 0; i < 3; i++) scene(p, "returned." + i, 60 + i * 85);
        noticed(p, 420);
        finish(p);
    }

    /** Vezme jej aj zvyšok: zabudne, že mala syna. Izba je prázdna, tanier jeden a ona poslúcha. */
    private static void takeRest(ServerPlayer p, Tale t, CitizenEntity e) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        t.day = CivilizationService.day(server);
        move(server, t, Stage.TAKEN);
        Citizen c = e.citizen();
        Minds.Guise me = Minds.guise(p);
        hook(p, "taken", e.position().add(0, 1.3, 0));
        for (String gone : List.of("plate", "chair", "marks", "drawing", "horse", "bed")) {
            BlockPos at = spot(t, gone);
            if (at != null && level.getBlockState(at).getBlock() instanceof TaleBlock) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        c.grief = 0;
        Minds.edit(server, c.id()).forget(0);
        Minds.edit(server, c.id()).bond(me.id(), me.name(), 100, 0, Minds.day(server));
        LivesService.fate(server, c.id(), f -> {
            f.garb = "";
            f.friend = "";
            f.goal = null;
            f.steps.clear();
            f.tell(Minds.day(server), "tale.taken", me.name());
        });
        news(server, c, Rumor.Topic.CRUEL, me, -14);
        level.playSound(null, e.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.NEUTRAL, 1.6F, .6F);
        Gesture.GASP.play(e);
        say(p, t, 60, "take.0", null);
        say(p, t, 170, "take.1", null);
        for (int i = 0; i < 3; i++) scene(p, "taken." + i, 90 + i * 85);
        noticed(p, 420);
        finish(p);
    }

    private static void finish(ServerPlayer p) {
        silence = 25;
        if (GuideTrack.chosen(p).equals(CHAPTER)) after(p, 520, () -> GuideTrack.choose(p, ""));
    }

    /** Mesto o tom počuje a podľa toho sa k hráčovi správa: pri vďake srdečnejšie, inak so strachom. */
    private static void news(MinecraftServer server, Citizen about, Rumor.Topic topic, Minds.Guise me, int trust) {
        Settlement s = CivilizationService.state(server).settlement(about.settlement());
        long day = Minds.day(server);
        for (Citizen o : CivilizationService.state(server).citizensOf(s)) {
            if (o == about || o.child()) continue;
            Minds.edit(server, o.id()).learn(topic, me.id(), me.name(), day);
            Minds.edit(server, o.id()).bond(me.id(), me.name(), trust, trust / 2, day);
        }
        CivilizationService.dirty(server);
    }

    /** Supreme si to všimol. Nič viac: kým hráč nemá majetok, nestojí mu za slovo. */
    private static void noticed(ServerPlayer p, int in) {
        after(p, in, () -> {
            hook(p, "noticed", p.position().add(0, 1.6, 0));
            p.level().playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 2, .5F);
        });
        scene(p, "noticed", in + 5);
    }

    // ------------------------------------------------------------------ po rozhodnutí

    /** Raz za deň: vrátená Etela nanovo prestrie, prázdna odovzdá, čo zarobila. */
    static void day(ServerLevel level, Settlement s, long day) {
        MinecraftServer server = level.getServer();
        Tale t = of(server);
        Citizen c = t == null ? null : etela(server, t);
        if (c == null || !c.settlement().equals(s.id())) return;
        if (t.stage == Stage.RETURNED) {
            for (String plate : List.of("plate", "hers")) {
                BlockPos at = spot(t, plate);
                BlockState b = level.isLoaded(at) ? level.getBlockState(at) : null;
                if (b != null && b.is(CivContent.PLACE_SETTING.get())) level.setBlock(at, b.setValue(TaleBlock.Setting.FULL, true), Block.UPDATE_ALL);
            }
        }
        ServerPlayer p = hero(server, t);
        if (t.stage != Stage.TAKEN || p == null || !s.budget().open) return;
        long sum = c.purse();
        if (sum <= 0 || !Purses.collect(MoneyService.bank(server), s, EconomyService.account(p).id(), TxType.TRANSFER, Map.of(c, sum), "realms_civilization.tx.tale")) return;
        p.sendSystemMessage(tr("wage", c.fullName(), sum).withStyle(ChatFormatting.GOLD));
        CivilizationService.dirty(server);
    }

    // ------------------------------------------------------------------ hlas a obraz

    private static MutableComponent tr(String key, Object... args) { return Component.translatable("realms_civilization.tale." + key, args); }

    private static void tell(ServerPlayer p, String key) { p.sendOverlayMessage(tr(key)); }

    private static void after(ServerPlayer p, int ticks, Runnable what) {
        MinecraftServer server = p.level().getServer();
        CUES.add(new Cue(server.getTickCount() + ticks, () -> {
            if (!p.isRemoved() && !p.hasDisconnected()) what.run();
        }));
    }

    private static void say(ServerPlayer p, Tale t, int in, String key, @Nullable Gesture g) {
        after(p, in, () -> {
            CitizenEntity e = body(p.level(), t);
            if (e == null) return;
            e.getLookControl().setLookAt(p, 60, 60);
            e.say("realms_civilization.tale.say." + key, 100);
            if (g != null) g.play(e);
            else e.level().playSound(null, e.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, .6F, 1.2F);
        });
    }

    /** Veta v strede obrazovky, len pre chvíle, na ktorých záleží. */
    private static void scene(ServerPlayer p, String key, int in) {
        after(p, in, () -> {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(12, 60, 12));
            p.connection.send(new ClientboundSetSubtitleTextPacket(tr("scene." + key)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        });
    }

    private static void hook(ServerPlayer p, String moment, Vec3 at) {
        var circle = CivilizationApi.circle();
        if (circle != null) circle.tale(p, ETELA, moment, at);
    }

    // ------------------------------------------------------------------ testy a snímky

    /** Príbeh sa začne pre daného hráča aj bez Elity; {@code null} = koniec skúšky. */
    public static void devHero(@Nullable UUID player) { dev = player; }

    /** Uvedie príbeh rovno do daného stavu. */
    public static void devStage(MinecraftServer server, ServerPlayer p, Stage to) {
        Tale t = of(server);
        t.hero = p.getUUID().toString();
        if (to.ordinal() >= Stage.KEY.ordinal()) t.clues = new HashSet<>(List.of(Clue.values()));
        move(server, t, to);
    }

    public static void devDay(ServerLevel level, Settlement s) { day(level, s, CivilizationService.day(level.getServer())); }

    public static void devForget(MinecraftServer server) {
        TaleData.get(server).book.tales.clear();
        reset();
    }

    public static @Nullable BlockPos devSpot(MinecraftServer server, String key) { return spot(of(server), key); }

    public static @Nullable CitizenEntity devBody(ServerLevel level) { return body(level, of(level.getServer())); }
}
