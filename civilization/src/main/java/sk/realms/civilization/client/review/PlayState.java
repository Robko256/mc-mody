package sk.realms.civilization.client.review;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.world.EconomyService;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Tax;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.net.GovView;
import sk.realms.governance.world.GovService;

/** Skúšobné hranie: kroky hráča v Governance cez tie isté správy, aké posiela okno štátu. Oddelené kvôli načítaniu typov. */
final class PlayState {
    private PlayState() {
    }

    static boolean open(Minecraft mc) { return mc.player != null && mc.player.containerMenu instanceof GovMenu m && m.view() != null; }

    static String message(Minecraft mc) {
        return mc.player.containerMenu instanceof GovMenu m && m.view() != null ? m.view().message + (m.view().ok ? " (ok)" : " (odmietnuté)") : "okno štátu nie je otvorené";
    }

    static void found(Minecraft mc, String name) {
        GovView.Draft d = new GovView.Draft();
        d.name = name;
        d.constitution = Constitution.of(Form.ABSOLUTE_MONARCHY);
        d.flag = new Flag();
        ClientPacketDistributor.sendToServer(GovNetwork.Request.of(mc.player.containerMenu.containerId, GovNetwork.Action.FOUND, 0, GovNetwork.GSON.toJson(d)));
    }

    static void send(Minecraft mc, GovNetwork.Action action, int number, String text) {
        ClientPacketDistributor.sendToServer(GovNetwork.Request.of(mc.player.containerMenu.containerId, action, number, text));
    }

    static void incomeTax(Minecraft mc, int rate) { send(mc, GovNetwork.Action.TAX, Tax.INCOME.ordinal() * 100 + rate, ""); }

    static String report(MinecraftServer srv, ServerPlayer p) {
        State s = GovService.realm(srv).ofHead(p.getUUID());
        if (s == null) return "štát: žiadny";
        return "štát " + s.name + ": obyvatelia " + GovService.population(srv, s) + ", pokladnica " + EconomyService.state(srv).ledger().balance(s.account()) + " €, daň z príjmu "
                + s.taxes.getOrDefault(Tax.INCOME, 0) + " %, polomer " + s.radius + ", občania-hráči " + s.citizens.size() + ", návrhy " + s.motions.size();
    }
    /** Odkiaľ tečú dane: čo mesto vyplatilo, čo štát vybral a kde stojí jeho čítanie knihy. */
    static String diagnose(MinecraftServer srv, ServerPlayer p) {
        var realm = GovService.realm(srv);
        State s = realm.ofHead(p.getUUID());
        if (s == null) return "dane: štát nie je";
        var ledger = EconomyService.state(srv).ledger();
        var city = sk.realms.economy.world.NpcService.city(srv);
        long day = EconomyService.day(srv), wages = 0, wageTx = 0, tax = 0, taxTx = 0, all = 0;
        for (var t : ledger.recent(day - 1)) {
            all++;
            for (var l : t.legs()) {
                if (t.type() == sk.realms.economy.core.TxType.WAGE && l.to().startsWith("household:")) wages += l.amount();
                if (t.type() == sk.realms.economy.core.TxType.TAX) tax += l.amount();
            }
            if (t.type() == sk.realms.economy.core.TxType.WAGE) wageTx++;
            if (t.type() == sk.realms.economy.core.TxType.TAX) taxTx++;
        }
        StringBuilder b = new StringBuilder("dane | deň ").append(day).append(", mesto spracovalo deň ").append(city.lastProcessedDay()).append(", pohyby za 2 dni ").append(all).append(", mzdy domácnostiam ")
                .append(wageTx).append("× = ").append(wages).append(" €, dane ").append(taxTx).append("× = ").append(tax).append(" €, čítanie knihy ").append(s.taxCursor).append(" z ").append(ledger.nextTxId())
                .append(", peniaze domácností ").append(city.householdMoney(ledger)).append(" €, prvý štát ").append(realm.states.getFirst() == s);
        for (var d : s.fiscal) b.append(" | deň ").append(d.day).append(": zárobok ľudí ").append(d.earned).append(", vybrané ").append(java.util.Arrays.toString(d.in)).append(", zatajené ").append(d.evaded);
        return b.toString();
    }
}
