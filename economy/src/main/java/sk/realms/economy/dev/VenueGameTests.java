package sk.realms.economy.dev;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.CentralSeat;
import sk.realms.economy.content.LiftBlock;
import sk.realms.economy.content.VenueBlock;
import sk.realms.economy.content.VenueContent;

/** GameTest stavebnej sady podnikov: tvary sa dajú otočiť, svietidlá svietia, na sedadlo sa dá sadnúť. */
public final class VenueGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SET = TESTS.register("venue_set", () -> VenueGameTests::set);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT = TESTS.register("venue_lift", () -> VenueGameTests::lift);

    private VenueGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    @SuppressWarnings("removal")
    private static void set(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        VenueContent.SET.forEach((id, block) -> {
            VenueBlock b = block.get();
            for (int part : b.part().getPossibleValues()) {
                BlockState s = b.defaultBlockState().setValue(b.part(), part);
                var full = s.getShape(h.getLevel(), at);
                var turned = s.rotate(h.getLevel(), at, Rotation.CLOCKWISE_180).rotate(h.getLevel(), at, Rotation.CLOCKWISE_180).getShape(h.getLevel(), at);
                h.assertTrue(full.equals(turned), id + " " + part + ": dvojité otočenie o 180° musí vrátiť ten istý tvar");
            }
        });
        h.assertTrue(VenueContent.SET.get("biz_lamp").get().defaultBlockState().getLightEmission(h.getLevel(), at) == 15, "Svietidlo svieti naplno");
        VenueBlock seat = VenueContent.SET.get("biz_seat").get();
        h.getLevel().setBlockAndUpdate(at, seat.defaultBlockState());
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(Vec3.atBottomCenterOf(at.south()));
        h.getLevel().getBlockState(at).useWithoutItem(h.getLevel(), p, new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
        h.assertTrue(p.getVehicle() instanceof CentralSeat, "Na stoličku podniku sa dá sadnúť");
        p.stopRiding();
        h.succeed();
    }

    @SuppressWarnings("removal")
    private static void lift(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 1, 1)), b = a.above(5), c = a.above(10);
        for (BlockPos q : new BlockPos[] {a, b, c}) h.getLevel().setBlockAndUpdate(q, VenueContent.LIFT.get().defaultBlockState());
        h.assertTrue(b.equals(LiftBlock.next(h.getLevel(), a, true)) && LiftBlock.next(h.getLevel(), a, false) == null && LiftBlock.next(h.getLevel(), c, true) == null,
                "Výťah ide na najbližšie poschodie a za posledným končí");
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(Vec3.atBottomCenterOf(a.above()));
        h.assertTrue(LiftBlock.ride(p, true) && p.blockPosition().equals(b.above()), "Skok vyvezie hráča o poschodie vyššie");
        h.assertTrue(!LiftBlock.ride(p, true), "Hneď po jazde výťah chvíľu počká");
        h.getLevel().setBlockAndUpdate(b.above(2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        h.assertTrue(c.equals(LiftBlock.next(h.getLevel(), a, true)), "Zastavané poschodie výťah preskočí");
        h.getLevel().setBlockAndUpdate(b.above(2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        h.runAfterDelay(12, () -> {
            p.setPos(Vec3.atBottomCenterOf(b.above()));
            h.assertTrue(LiftBlock.ride(p, false) && p.blockPosition().equals(a.above()), "Prikrčenie zvezie hráča nižšie");
            p.setPos(Vec3.atBottomCenterOf(a.above().east(3)));
            h.assertTrue(!LiftBlock.ride(p, true), "Mimo výťahu sa nič nedeje");
            h.succeed();
        });
    }
}
