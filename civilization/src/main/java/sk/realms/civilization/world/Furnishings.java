package sk.realms.civilization.world;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.BuildSite;
import sk.realms.civilization.content.Furniture;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.menu.Place;

/**
 * Zariadenie hotových stavieb osady robí to, na čo vyzerá (docs/civilization/27): truhlice a sudy sú sklad osady,
 * v krčme výčap, knižnice, pulty na čítanie a mapové stoly otvoria knihu sídla. Platí pre vlastníka sídla prázdnou
 * rukou; v podrepe ostáva blok obyčajným blokom (truhlica sa otvorí ako truhlica).
 */
public final class Furnishings {
    public enum Use { STORE, TAVERN, BOOK }

    private Furnishings() {
    }

    /** Čo zariadenie robí, alebo {@code null} pre obyčajný blok. */
    public static Use of(BlockState s, Blueprint.Kind building) {
        if (s.getBlock() instanceof ChestBlock || s.getBlock() instanceof BarrelBlock) return building == Blueprint.Kind.TAVERN ? Use.TAVERN : Use.STORE;
        if (s.getBlock() instanceof Furniture.Wardrobe || s.getBlock() instanceof Furniture.Dressed d && d.form() == Furniture.Dressed.Form.COUNTER) return building == Blueprint.Kind.TAVERN ? Use.TAVERN : Use.STORE;
        if (s.getBlock() instanceof LecternBlock || s.is(Blocks.BOOKSHELF) || s.is(Blocks.CHISELED_BOOKSHELF) || s.is(Blocks.CARTOGRAPHY_TABLE)) return Use.BOOK;
        return null;
    }

    /** Klik na zariadenie; vráti, či sa spotreboval. */
    public static boolean use(ServerPlayer p, BlockPos pos) {
        if (p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || p.isSpectator() || p.level().dimension() != Level.OVERWORLD) return false;
        CivilizationState state = CivilizationService.state(p.level().getServer());
        Optional<Settlement> at = state.at(pos);
        if (at.isEmpty() || !at.get().owner().equals(p.getUUID())) return false;
        Site x = BuildSite.siteAt(state, at.get(), pos);
        if (x == null || !x.done() || x.kind() == null) return false;
        Use use = of(p.level().getBlockState(pos), x.kind());
        if (use == null) return false;
        switch (use) {
            case STORE -> CivilizationService.openBlock(p, pos, Place.STORE);
            case TAVERN -> CivilizationService.openBlock(p, pos, Place.TAVERN);
            case BOOK -> CivilizationService.openChronicle(p);
        }
        return true;
    }
}
