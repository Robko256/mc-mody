package sk.realms.civilization.client.review;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.world.EconomyService;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Tax;
import sk.realms.governance.world.GovService;

/** Štát s daňou z príjmu okolo osady; oddelené, aby sa typy Governance načítali len vtedy, keď je v hre. */
final class StateScene {
    private StateScene() {
    }

    static void found(MinecraftServer srv, UUID player, BlockPos at, int tax) {
        State s = GovService.realm(srv).found(player, "Hráč", "Kráľovstvo Dvora", Constitution.of(Form.values()[0]), new Flag(), at.getX(), at.getY(), at.getZ(), 200, 0, EconomyService.day(srv));
        EconomyService.state(srv).ledger().openAccount(s.account(), AccountKind.CITY, player.toString(), s.name, EconomyService.day(srv));
        s.taxes.put(Tax.INCOME, tax);
    }
}
