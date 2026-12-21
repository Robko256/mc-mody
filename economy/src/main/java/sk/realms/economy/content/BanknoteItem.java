package sk.realms.economy.content;

import net.minecraft.world.item.Item;
import sk.realms.economy.core.Denomination;

/**
 * Bankovka (€) – fyzická hotovosť. Nedá sa vyrobiť; vzniká len výberom z účtu (bankomat, pobočka)
 * a zaniká vkladom, vždy cez účtovnú knihu. Mince zakladateľ zrušil 21.12.2026.
 */
public class BanknoteItem extends Item {
    private final Denomination denomination;

    public BanknoteItem(Denomination denomination, Properties properties) {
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
