package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Workplace;

/**
 * Kúpele a aréna (docs/civilization/35). Kúpele kúria drevom zo skladu, umytí ľudia sú zdravší a spokojnejší. V aréne sú hry každý
 * siedmy deň večer: diváci si kúpia lístok, sadnú si do hľadiska a tri dni majú lepšiu náladu.
 */
public final class LeisureService {
    /** Každý koľký deň sú hry a koľko dní si ich ľudia pamätajú. */
    public static final int EVERY = 7, REMEMBERED = 3;

    private record Key(String plan, Direction facing) {
    }

    private static final Map<Key, List<BlockPos>> SPOTS = new java.util.concurrent.ConcurrentHashMap<>();

    private LeisureService() {
    }

    /** O koľko dní sú v aréne hry; 0 = dnes večer. */
    public static int daysToGames(Site arena, long day) { return (int) Math.floorMod(arena.id().hashCode() - day, (long) EVERY); }

    /** Drevo, ktoré zoberie jeden deň kúrenia, v dieloch suroviny. */
    static int firewood(int people) { return 8 + people / 4; }

    // ------------------------------------------------------------------ denná dávka

    /** Kto bol včera v teplých kúpeľoch, kto si pamätá hry a kto ide na dnešné. */
    static void daily(ServerLevel level, CivilizationState state, Settlement s, List<Citizen> people, long day) {
        int baths = 0, recent = 0, tonight = 0;
        for (Site x : state.sitesOf(s.id())) {
            if (!x.working() || x.kind() != Blueprint.Kind.BATHS && x.kind() != Blueprint.Kind.ARENA || InstitutionService.replaced(x.kind())) continue;
            int staff = (int) people.stream().filter(c -> x.id().equals(c.work()) && !c.laid() && !c.away).count(), room = staff * x.kind().care();
            if (x.kind() == Blueprint.Kind.BATHS) {
                if (x.workplace().fuel > 0) baths += room;
                x.workplace().fuel = 0;
            } else if (staff >= 2) {
                int left = daysToGames(x, day);
                if (left == 0) tonight += room;
                if (left >= EVERY - REMEMBERED) recent += room;
            }
        }
        for (int i = 0; i < people.size(); i++) {
            Citizen c = people.get(i);
            c.bathed = i < baths;
            c.amused = i < recent;
            c.ticket = i < tonight && !c.laid();
        }
        if (tonight > 0) CivilizationService.tell(level.getServer(), s, Component.translatable("realms_civilization.games.today"));
    }

    // ------------------------------------------------------------------ sekunda budovy

    /** Kúpeľník zakúri raz za deň; hráčovi v teplej vode sa hoja rany. */
    static void baths(ServerLevel level, Settlement s, Site x, int people, long day) {
        Workplace w = x.workplace();
        if (w.fuel <= 0 && s.stock().takeUnits(Material.WOOD, firewood(people), day)) w.fuel = 1;
        if (w.fuel <= 0 || x.box() == null) return;
        for (ServerPlayer p : level.players()) if (p.isInWater() && x.box().isInside(p.blockPosition())) p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false, true));
    }

    /** Hrajú sa práve teraz v tejto aréne hry? */
    public static boolean playing(Site x, long day, int clock) {
        return x.kind() == Blueprint.Kind.ARENA && x.working() && WorkService.evening(clock) && daysToGames(x, day) == 0 && x.workplace().staff.size() >= 2;
    }

    // ------------------------------------------------------------------ kde kto je

    /** Večerné miesto v hľadisku alebo v bazéne, alebo {@code null}. */
    static @Nullable BlockPos place(CivilizationState state, Settlement s, Citizen c, long day, int clock) {
        if (!WorkService.evening(clock)) return null;
        if (c.ticket) for (Site x : state.sitesOf(s.id())) {
            if (!playing(x, day, clock)) continue;
            int i = x.workplace().staff.indexOf(c);
            if (i >= 0) return sand(x, i);
            List<BlockPos> seats = spots(x);
            int n = new ArrayList<>(s.citizens()).indexOf(c.id());
            if (n >= 0 && n < seats.size()) return x.origin().offset(seats.get(n));
        }
        if (!c.bathed || c.child() || Math.floorMod(c.id().hashCode() + day, 5L) != 0) return null;
        Site x = CivilizationService.firstOf(state, s, Blueprint.Kind.BATHS);
        if (x == null || x.workplace().fuel <= 0) return null;
        List<BlockPos> water = spots(x);
        return water.isEmpty() ? null : x.origin().offset(water.get(Math.floorMod(c.id().hashCode(), water.size())));
    }

    /** Miesto bojovníka na piesku: dvojice stoja oproti sebe. */
    static BlockPos sand(Site x, int i) {
        BlockPos mid = x.box().getCenter();
        return new BlockPos(mid.getX() + (i % 2 == 0 ? -1 : 1), x.origin().getY(), mid.getZ() + (i / 2 == 0 ? 2 : -2));
    }

    /** Súper z dvojice, alebo {@code null}. */
    static @Nullable UUID rival(Site x, UUID who) {
        List<Citizen> staff = x.workplace().staff;
        for (int i = 0; i < staff.size(); i++) if (staff.get(i).id().equals(who)) return (i ^ 1) < staff.size() ? staff.get(i ^ 1).id() : null;
        return null;
    }

    /** Je blok stupňom hľadiska? */
    static boolean seat(BlockState b) { return b.is(CivContent.town("marble_stairs")) && b.getValue(BlockStateProperties.HALF) == Half.BOTTOM; }

    /** Sedadlá arény od najlepších (spredu) alebo hlbšia voda kúpeľov; počíta sa raz pre plán a natočenie. */
    static List<BlockPos> spots(Site x) {
        return SPOTS.computeIfAbsent(new Key(x.plan(), x.facing()), k -> {
            Blueprint plan = Blueprint.get(k.plan);
            if (plan == null || plan.own()) return List.of();
            List<Blueprint.Part> parts = plan.layout(k.facing);
            List<BlockPos> out = new ArrayList<>();
            if (plan.kind() == Blueprint.Kind.ARENA) {
                for (Blueprint.Part p : parts) if (p.at().getY() > 0 && seat(p.state())) out.add(p.at());
                // Ob dve miesta, aby si ľudia nesedeli na kolenách; najprv spodné rady.
                out.removeIf(p -> (p.getX() + p.getZ() & 1) != 0);
                out.sort(java.util.Comparator.comparingInt((BlockPos p) -> p.getY()).thenComparingInt(p -> p.hashCode() * 31 >>> 7));
            } else {
                java.util.Set<BlockPos> floor = new java.util.HashSet<>();
                for (Blueprint.Part p : parts) if (p.at().getY() == -2) floor.add(p.at());
                for (Blueprint.Part p : parts) if (p.at().getY() == -1 && p.state().liquid() && floor.contains(p.at().below())) out.add(p.at());
            }
            return List.copyOf(out);
        });
    }
}
