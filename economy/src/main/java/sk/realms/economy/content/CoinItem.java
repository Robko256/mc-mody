package sk.realms.economy.content;

import net.minecraft.world.item.Item;
import sk.realms.economy.core.Denomination;

/**
 * Minca – fyzická hotovosť. Nedá sa vyrobiť ani vykovať; vzniká len výberom z účtu v pokladni
 * centrálnej banky a zaniká vkladom (vždy cez účtovnú knihu).
 */
public class CoinItem extends Item {
    private final Denomination denomination;

    public CoinItem(Denomination denomination, Properties properties) {
        super(properties);
        this.denomination = denomination;
    }

    public Denomination denomination() {
        return denomination;
    }

    public long value() {
        return denomination.value();
    }
}
