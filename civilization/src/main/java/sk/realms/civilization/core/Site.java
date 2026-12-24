package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;

/**
 * Stavba osady: rozostavaná, hotová alebo búraná. Hotová stavba je zároveň budova (domácnosti, úrad, sklad).
 * Poradie rozostavaných stavieb v zozname osady je poradie, v akom ich čaty robia.
 */
public final class Site {
    public enum State { BUILDING, DONE, RAZING }

    /** Čo sa na stavbe práve deje (radnica a tabuľa stavby). Neukladá sa, počíta sa každú sekundu. */
    public enum Status {
        WORKING, WAITING_MATERIAL, NIGHT, NO_BUILDER, QUEUED, BLOCKED, DONE;

        public String translationKey() { return "realms_civilization.site." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Budova v úplnom poriadku (stav sa vedie v stotinách percenta). */
    public static final int FULL = 10_000;
    /** Najviac zapísaných vybúraných blokov jednej budovy. */
    public static final int MAX_BROKEN = 400;

    public static final Codec<Site> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(s -> s.id),
            UUIDUtil.CODEC.fieldOf("settlement").forGetter(s -> s.settlement),
            Codec.STRING.fieldOf("plan").forGetter(s -> s.plan),
            BlockPos.CODEC.fieldOf("origin").forGetter(s -> s.origin),
            Direction.CODEC.fieldOf("facing").forGetter(s -> s.facing),
            Codec.STRING.xmap(State::valueOf, State::name).fieldOf("state").forGetter(s -> s.state),
            Codec.INT.optionalFieldOf("step", 0).forGetter(s -> s.step),
            Codec.INT.optionalFieldOf("credit", 0).forGetter(s -> s.credit),
            BlockPos.CODEC.optionalFieldOf("board").forGetter(s -> Optional.ofNullable(s.board)),
            Workplace.CODEC.optionalFieldOf("work").forGetter(s -> Optional.ofNullable(s.workplace)),
            Codec.INT.optionalFieldOf("condition", FULL).forGetter(s -> s.condition),
            BlockPos.CODEC.listOf().optionalFieldOf("broken", java.util.List.of()).forGetter(s -> s.broken)
    ).apply(i, (id, settlement, plan, origin, facing, state, step, credit, board, work, condition, broken) -> {
        Site s = new Site(id, settlement, plan, origin, facing);
        s.state = state;
        s.step = step;
        s.credit = credit;
        s.board = board.orElse(null);
        s.workplace = work.orElse(null);
        s.condition = condition;
        s.broken.addAll(broken);
        return s;
    }));

    private final UUID id;
    private final UUID settlement;
    private final String plan;
    private final BlockPos origin;
    private final Direction facing;
    private State state = State.BUILDING;
    private int step;
    /** Kroky odpracované, kým hráč nebol pri stavbe; dostavajú sa pri jeho návrate. */
    private int credit;
    private BlockPos board;
    private Workplace workplace;
    /** Stav budovy v stotinách percenta; chátra časom a výbuchmi, zlepšujú ho údržbári. */
    public int condition = FULL;
    /** Bloky vybúrané výbuchom, ktoré majú údržbári doplniť. */
    public final java.util.List<BlockPos> broken = new java.util.ArrayList<>();
    private net.minecraft.world.level.levelgen.structure.BoundingBox box;
    private BlockPos desk;

    // Neukladá sa:
    public Status status = Status.QUEUED;
    public int crew;
    public int work;
    public int percent;
    /** 1 = čata je ešte na ceste. */
    public int walking;
    public int passes;
    /** Posledný spravený blok: sem sa stavitelia pozerajú a držia jeho materiál. */
    public BlockPos focus;
    public net.minecraft.world.level.block.state.BlockState held;
    public long worked;
    /** Zostávajúca potreba surovín v dieloch. */
    public final Map<Material, Integer> need = new EnumMap<>(Material.class);

    public Site(UUID id, UUID settlement, String plan, BlockPos origin, Direction facing) {
        this.id = id;
        this.settlement = settlement;
        this.plan = plan;
        this.origin = origin.immutable();
        this.facing = facing;
    }

    public UUID id() { return id; }
    public UUID settlement() { return settlement; }
    public String plan() { return plan; }
    public BlockPos origin() { return origin; }
    public Direction facing() { return facing; }
    public State state() { return state; }
    public boolean done() { return state == State.DONE; }
    public void setState(State state) { this.state = state; }
    public int step() { return step; }
    public void setStep(int step) { this.step = step; }
    public int credit() { return credit; }
    public void setCredit(int credit) { this.credit = Math.max(0, credit); }
    /** Pracovisko tejto budovy (vznikne pri prvom použití). */
    public Workplace workplace() { return workplace == null ? workplace = new Workplace() : workplace; }

    /** Pozemok stavby; poloha sa nemení, preto sa počíta raz. {@code null} = neznámy plán. */
    public net.minecraft.world.level.levelgen.structure.BoundingBox box() {
        if (box == null) {
            var b = sk.realms.civilization.build.Blueprint.get(plan);
            if (b != null) box = b.box(origin, facing);
        }
        return box;
    }

    /** Druh budovy, alebo {@code null} pri neznámom pláne. */
    public sk.realms.civilization.build.Blueprint.Kind kind() {
        var b = sk.realms.civilization.build.Blueprint.get(plan);
        return b == null ? null : b.kind();
    }

    /** Budova, ktorú postavil hráč a osade ju len zapísal. */
    public boolean own() { return sk.realms.civilization.build.Blueprint.own(plan); }
    public int conditionPercent() { return (condition + 50) / 100; }
    /** Výkon pracoviska podľa stavu: do 50 % plný, zanedbaná budova klesne až na 60 %. */
    public int fitness() { return condition >= FULL / 2 ? 100 : 60 + condition * 80 / FULL; }

    /** Hotové pracovisko? */
    public boolean working() { return done() && kind() != null && kind().workplace(); }

    /** Koľko ľudí tu má teraz robiť. */
    public int wanted() { return workplace().wanted < 0 ? kind().seats() : Math.min(kind().seats(), workplace().wanted); }

    /** Pracovný stôl budovy vo svete. */
    public BlockPos desk() {
        if (desk == null) {
            var b = sk.realms.civilization.build.Blueprint.get(plan);
            BlockPos at = b == null ? null : b.desk(origin, facing);
            desk = at == null ? origin : at;
        }
        return desk;
    }

    public BlockPos board() { return board; }
    public void setBoard(BlockPos board) { this.board = board; }
}
