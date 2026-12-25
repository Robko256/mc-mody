package sk.realms.religion.crypt;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.CultData;

/** Stena vyvolených v sieni: za každého, koho si boh vzal, horí štyri týždne sviečka vo farbe jeho emócie, pod ňou je jeho meno. */
public final class Wall {
    private Wall() {
    }

    private static Block candle(Emotion e) {
        return switch (e) {
            case ANGER -> Blocks.RED_CANDLE;
            case REVENGE -> Blocks.BLACK_CANDLE;
            case SADNESS -> Blocks.BLUE_CANDLE;
            case FEAR -> Blocks.LIGHT_GRAY_CANDLE;
            case ENVY -> Blocks.MAGENTA_CANDLE;
            case INJUSTICE -> Blocks.ORANGE_CANDLE;
            case FRUSTRATION -> Blocks.PINK_CANDLE;
            default -> Blocks.PURPLE_CANDLE;
        };
    }

    /** Zosúladí stenu so záznamom kultu; bez siene alebo v nenačítanom svete nič neurobí. */
    public static void show(MinecraftServer server) {
        archive(server);
        power(server);
        Cult c = CultData.get(server).cult();
        Cult.Site s = c.site;
        ServerLevel level = s == null || s.built < 2 || s.plan < CryptPlan.VERSION ? null : Crypt.level(server, s);
        if (level == null || !level.isLoaded(Crypt.pos(s, CryptPlan.niche(4))) || !level.isLoaded(Crypt.pos(s, CryptPlan.niche(5)))) return;
        for (int i = 0; i < Cult.CANDLES; i++) {
            BlockPos local = CryptPlan.niche(i), at = Crypt.pos(s, local), under = Crypt.pos(s, local.offset(0, -1, 1));
            Cult.Candle x = i < c.candles.size() ? c.candles.get(i) : null;
            // Sviečka sa v poslednej polovici času skracuje z dvoch na jednu.
            BlockState light = x == null ? Blocks.AIR.defaultBlockState()
                    : candle(x.emotion).defaultBlockState().setValue(CandleBlock.CANDLES, c.day - x.since < Cult.BURN / 2 ? 2 : 1).setValue(CandleBlock.LIT, !c.dark);
            BlockState plate = x == null ? Blocks.AIR.defaultBlockState()
                    : Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Crypt.rotation(s.turn).rotate(Direction.SOUTH));
            put(level, at, light);
            put(level, under, plate);
            if (x == null || !(level.getBlockEntity(under) instanceof SignBlockEntity sign)) continue;
            Component[] lines = {Component.empty(), Folk.name(x.name), Component.translatable(x.emotion.key()), Component.empty()};
            if (sign.getFrontText().getMessage(1, false).equals(lines[1]) && sign.getFrontText().getMessage(2, false).equals(lines[2])) continue;
            sign.setText(new SignText(lines, lines, DyeColor.WHITE, true), true);
            sign.setWaxed(true);
        }
    }

    /** Koľko tajomstiev sa zmestí do jednej skrine. */
    private static final int DRAWER = 3;

    /** Skrine archívu: každé tri tajomstvá rozsvietia ďalšiu. */
    static void archive(MinecraftServer server) {
        Cult c = CultData.get(server).cult();
        Cult.Site s = c.site;
        ServerLevel level = s == null || s.built < 3 ? null : Crypt.level(server, s);
        if (level == null) return;
        int full = c.dark ? 0 : Math.ceilDiv(c.confessed.size(), DRAWER);
        for (int i = 0; i < CryptPlan.SHELVES.size(); i++) {
            BlockPos p = Crypt.pos(s, CryptPlan.SHELVES.get(i));
            if (!level.isLoaded(p)) return;
            BlockState b = level.getBlockState(p);
            if (b.is(CultContent.ARCHIVE) && b.getValue(CryptFurniture.LIT) != i < full) level.setBlockAndUpdate(p, b.setValue(CryptFurniture.LIT, i < full));
        }
    }

    /** V kabinete kardinála svieti znak moci, ktorú práve drží. */
    static void power(MinecraftServer server) {
        Cult c = CultData.get(server).cult();
        Cult.Site s = c.site;
        ServerLevel level = s == null || s.built < 4 ? null : Crypt.level(server, s);
        if (level == null) return;
        for (Cult.Power p : Cult.Power.values()) {
            BlockPos at = Crypt.pos(s, CryptPlan.POWERS.get(p.ordinal()));
            if (!level.isLoaded(at)) return;
            BlockState b = level.getBlockState(at);
            boolean on = !c.dark && c.holds(p);
            if (b.getBlock() instanceof CryptFurniture.Emblem && b.getValue(CryptFurniture.LIT) != on) level.setBlockAndUpdate(at, b.setValue(CryptFurniture.LIT, on));
        }
    }

    /** Vlastné bloky hráča na týchto miestach ostanú. */
    private static void put(ServerLevel level, BlockPos p, BlockState b) {
        BlockState old = level.getBlockState(p);
        if (old == b || !old.isAir() && !(old.getBlock() instanceof CandleBlock) && !old.is(Blocks.DARK_OAK_WALL_SIGN)) return;
        level.setBlock(p, b, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
