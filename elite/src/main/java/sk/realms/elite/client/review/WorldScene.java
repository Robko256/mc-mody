package sk.realms.elite.client.review;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.RealmsElite;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.Holder;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Person;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.State;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.net.GovView;
import sk.realms.governance.world.GovService;

import java.util.List;
import java.util.Random;

/** Svet pre snímky záložiek Svet a Meno: firmy zakladateľa a štát s otvoreným návrhom zákona. Len pre snímanie. */
final class WorldScene {
    private WorldScene() {
    }

    static void firms(MinecraftServer srv, ServerPlayer p) {
        var eco = EconomySavedData.get(srv).state();
        String account = EconomyService.account(p).id(), me = p.getUUID().toString();
        long day = EconomyService.day(srv);
        eco.ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, account, 60_000_000)), "review", null, day, 0);
        Object[][] all = {{"Prvá motýlia banka", CompanyType.BANK, LegalForm.JOINT_STOCK}, {"Poisťovňa Kukla", CompanyType.INSURANCE, LegalForm.JOINT_STOCK},
                {"Nočný kapitál", CompanyType.INVESTMENT_COMPANY, LegalForm.LLC}, {"Krajčírstvo Hodváb", CompanyType.TAILOR, LegalForm.LLC}};
        for (Object[] f : all) {
            CompanyType type = (CompanyType) f[1];
            LegalForm form = (LegalForm) f[2];
            long capital = eco.companies().rules().minCapital(type, form) * 2;
            var r = eco.companies().found(new FoundingRequest((String) f[0], type, form, OwnerKind.PLAYER, me, account, capital, "city", "city", "review-" + f[0]), day, 0);
            if (r.company() == null) RealmsElite.LOGGER.warn("Snímanie: firma {} nevznikla: {}", f[0], r.refusal());
        }
        EconomySavedData.get(srv).setDirty();
    }

    /** Vydavateľstvo EliNews s lisom, bez stánkov. */
    static void paper(MinecraftServer srv, ServerPlayer p) {
        var eco = EconomySavedData.get(srv).state();
        String account = EconomyService.account(p).id();
        long day = EconomyService.day(srv);
        eco.ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, account, 500_000)), "review", null, day, 0);
        var r = eco.companies().found(new FoundingRequest("EliNews", CompanyType.PUBLISHER, LegalForm.LLC, OwnerKind.PLAYER, p.getUUID().toString(), account, 40_000, "city", "city", "review-polnoc"), day, 0);
        if (r.company() == null) throw new IllegalStateException("EliNews nevznikla: " + r.refusal());
        if (!sk.realms.economy.world.PowerService.state(srv).press.open(sk.realms.economy.world.FinanceService.ctx(srv), r.company().id(), "minecraft:overworld|0|64|0").ok()) throw new IllegalStateException("redakcia");
        EconomySavedData.get(srv).setDirty();
        sk.realms.economy.world.PowerSavedData.get(srv).setDirty();
    }

    static void state(MinecraftServer srv, ServerPlayer p) {
        GovMenu menu = GovMenu.of(0, sk.realms.governance.menu.Place.DESK, null, new BlockPos(900, 70, 900));
        GovView.Draft d = new GovView.Draft();
        d.name = "Levandulové kniežatstvo";
        d.constitution = Constitution.of(Form.PARLIAMENTARY_REPUBLIC);
        d.flag = new Flag();
        GovService.handle(p, menu, GovNetwork.Action.FOUND, GovNetwork.Request.of(0, GovNetwork.Action.FOUND, 0, GovNetwork.GSON.toJson(d)));
        State s = menu.state() == null ? null : GovService.realm(srv).byId(menu.state());
        if (s == null) {
            RealmsElite.LOGGER.warn("Snímanie: štát nevznikol");
            return;
        }
        s.constitution.council = true;
        s.constitution.initiative = false;
        s.constitution.powers.put(Power.LAWS, Holder.COUNCIL);
        long day = GovService.day(srv);
        if (s.council.isEmpty()) for (int i = 0; i < 31; i++) s.council.add(Person.random(new Random(i), day));
        GovService.handle(p, menu, GovNetwork.Action.LAW, GovNetwork.Request.of(0, GovNetwork.Action.LAW, Law.PRESS.ordinal() * 10 + (s.law(Law.PRESS) == 2 ? 0 : 2), ""));
    }
}
