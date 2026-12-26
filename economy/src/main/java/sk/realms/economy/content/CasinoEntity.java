package sk.realms.economy.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import sk.realms.economy.casino.Odds;

/** Pohyb automatu, rulety a obrieho kolesa: klient si pamätá, kedy sa hra začala a na čom zastane. Nič sa neukladá. */
public class CasinoEntity extends BlockEntity {
    static final int PLAY = 1;
    /** Kedy zastane ktorý valec a kedy guľôčka (v tikoch); valce sedia so {@code SlotsScreen}. */
    public static final int[] STOPS = {18, 30, 44};
    public static final int BALL = 100;

    /** Začiatok poslednej hry v čase sveta; záporné = ešte sa nehralo. */
    public long start = -1;
    public int result;

    public CasinoEntity(BlockPos pos, BlockState state) {
        super(CasinoContent.MOVING.get(), pos, state);
        int h = Math.floorMod(pos.hashCode() * 31 + 7, 216);
        result = state.getBlock() instanceof CasinoBlock b && b.piece.slots() ? h : h % 37;
    }

    public static int reels(Odds.Pull p) { return p.a() + p.b() * 6 + p.c() * 36; }

    /** Tri rovnaké. */
    public boolean won() { return result % 6 == result / 6 % 6 && result % 6 == result / 36; }

    @Override
    public boolean triggerEvent(int id, int value) {
        if (id != PLAY) return super.triggerEvent(id, value);
        if (level != null) start = level.getGameTime();
        result = value;
        return true;
    }
}
