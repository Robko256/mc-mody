package sk.realms.elite.phantom;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.phantom.Phantom.Face;
import sk.realms.elite.phantom.Phantom.Refusal;

/** Okno Prízraka bez slotov: sieň zrkadiel s tvárami a klamy. Údaje dostane len on. */
public class PhantomMenu extends AbstractContainerMenu {
    public static final class Row {
        public int id, look, stage, known, trust;
        public String name = "", garb = "";
        public boolean stolen;
    }

    public static final class View {
        public boolean mine, ok;
        public int selected, chosen, worn;
        public long fooled;
        public List<Row> faces = new ArrayList<>();
        public String message = "";
    }

    private static final String[] NAMES = {"Ondrej", "Barbora", "Jakub", "Dorota", "Štefan", "Žofia", "Martin", "Alžbeta"},
            SURNAMES = {"Kováč", "Vlčková", "Bystrický", "Lipová", "Tichý", "Brezinová", "Oravec", "Zlatá"};

    private @Nullable View view;

    public PhantomMenu(int containerId) { super(PhantomContent.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) {
        if (!PhantomService.is(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new PhantomMenu(id), Component.translatable("container.realms_elite.phantom")));
        if (sp.containerMenu instanceof PhantomMenu m) m.send(sp, Refusal.NONE);
    }

    public @Nullable View view() { return view; }

    public void setView(View view) { this.view = view; }

    void handle(ServerPlayer sp, PhantomNetwork.Action action, int face, long number, String text) {
        if (!PhantomService.is(sp)) return;
        MinecraftServer server = sp.level().getServer();
        Phantom ph = PhantomService.phantom(server);
        Face f = ph.face(face);
        Refusal r = switch (action) {
            case CHOOSE -> {
                if (f == null) yield Refusal.EMPTY;
                ph.chosen = f.id;
                yield Refusal.NONE;
            }
            case WEAR -> {
                if (f == null) yield Refusal.EMPTY;
                if (ph.worn == f.id) yield Guile.unmask(sp, false);
                yield Guile.ready(sp, f);
            }
            case CREATE -> {
                int i = sp.getRandom().nextInt(NAMES.length);
                boolean female = i % 2 == 1;
                yield ph.create(NAMES[i] + " " + SURNAMES[sp.getRandom().nextInt(4) * 2 + (female ? 1 : 0)], Phantom.another(sp.getRandom().nextLong(), female), 1, "") == null ? Refusal.FULL : Refusal.NONE;
            }
            case RENAME -> ph.rename(face, text);
            case LOOK -> f == null ? Refusal.EMPTY : ph.reshape(face, (int) number, f.stage, f.garb);
            case STAGE -> f == null ? Refusal.EMPTY : ph.reshape(face, f.look, (int) number, f.garb);
            case GARB -> f == null ? Refusal.EMPTY : ph.reshape(face, f.look, f.stage, Phantom.GARBS[Math.floorMod((int) number, Phantom.GARBS.length)]);
            case BURN -> ph.burn(face);
            case SELECT -> Guile.select(sp, (int) number);
            default -> null;
        };
        if (r == null) return;
        PhantomService.dirty(server);
        PhantomService.hud(sp);
        send(sp, r);
    }

    private void send(ServerPlayer sp, Refusal r) {
        View v = view(sp);
        v.ok = r == Refusal.NONE;
        v.message = v.ok ? "" : "realms_elite.phantom." + PhantomService.key(r);
        PhantomNetwork.send(sp, new PhantomNetwork.Snapshot(containerId, PhantomNetwork.GSON.toJson(v)));
    }

    public static View view(ServerPlayer sp) {
        View v = new View();
        MinecraftServer server = sp.level().getServer();
        Phantom ph = PhantomService.phantom(server);
        v.mine = ph.is(sp.getUUID());
        if (!v.mine) return v;
        v.selected = ph.selected.ordinal();
        v.chosen = ph.chosen;
        v.worn = ph.worn;
        v.fooled = ph.fooled;
        for (Face f : ph.faces) {
            Row r = new Row();
            r.id = f.id;
            r.look = f.look;
            r.stage = f.stage;
            r.name = f.name;
            r.garb = f.garb;
            r.stolen = f.stolen();
            Minds.Standing s = Minds.standing(server, f.person);
            r.known = s.known();
            r.trust = s.trust();
            v.faces.add(r);
        }
        return v;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}
