package sk.realms.economy.menu;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.PersonContent;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.PersonTalk;
import sk.realms.economy.net.PersonSnapshot;

/** Karta človeka: kto to je, akú má povahu a čo si o hráčovi myslí. Bez slotov. */
public class PersonMenu extends AbstractContainerMenu {
    private @Nullable UUID person;
    private PersonSnapshot.@Nullable View view;

    public PersonMenu(int containerId) { super(PersonContent.MENU.get(), containerId); }

    /** Iný mod vie o človeku viac (osada: práca a bývanie). Vráti {@code null}, ak to nie je jeho človek. */
    public interface Book { @Nullable Runnable open(ServerPlayer sp, UUID person); }

    private static final java.util.List<Book> BOOKS = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addBook(Book book) { BOOKS.add(book); }

    public static @Nullable Runnable book(ServerPlayer sp, UUID person) {
        for (Book b : BOOKS) {
            Runnable r = b.open(sp, person);
            if (r != null) return r;
        }
        return null;
    }

    /** Čo treba s človekom vybaviť (svedok zločinu, stráž). Možnosť vykoná ten istý mod; server znova overí, či platí. */
    public interface Pleas {
        PersonSnapshot.@Nullable Plea plea(ServerPlayer sp, UUID person);

        void choose(ServerPlayer sp, UUID person, int choice);
    }

    private static final java.util.List<Pleas> PLEAS = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addPleas(Pleas pleas) { PLEAS.add(pleas); }

    public static PersonSnapshot.@Nullable Plea plea(ServerPlayer sp, UUID person) {
        for (Pleas p : PLEAS) {
            PersonSnapshot.Plea x = p.plea(sp, person);
            if (x != null) return x;
        }
        return null;
    }

    /** Hráč vybral možnosť na otvorenej karte. */
    public static void choose(ServerPlayer sp, UUID person, int choice) {
        if (!(sp.containerMenu instanceof PersonMenu m) || !person.equals(m.person)) return;
        for (Pleas p : PLEAS) {
            PersonSnapshot.Plea x = p.plea(sp, person);
            if (x == null) continue;
            if (x.choices().stream().anyMatch(c -> c.id() == choice && c.open())) p.choose(sp, person, choice);
            return;
        }
    }

    /** Otvorí kartu; {@code false}, ak človek neexistuje alebo ho hráč nemá odkiaľ poznať. */
    public static boolean open(ServerPlayer sp, UUID person) {
        if (Folk.find(sp.level().getServer(), person) == null || !Folk.reaches(sp, person) && !Minds.sees(sp)) return false;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> {
            PersonMenu m = new PersonMenu(id);
            m.person = person;
            return m;
        }, Component.translatable("container.realms_economy.person")));
        PersonSnapshot.Plea x = plea(sp, person);
        // Svedok ani stráž sa nezdravia; pozdrav im určuje ten, kto kartu ponúka.
        send(sp, x == null ? PersonTalk.greet(sp, person) : x.title() + ".hello");
        return true;
    }

    /** Pošle čerstvú kartu; {@code say} = čo človek práve povedal. */
    public static void send(ServerPlayer sp, String say) {
        if (!(sp.containerMenu instanceof PersonMenu menu) || menu.person == null || sp.connection == null || !sp.connection.hasChannel(PersonSnapshot.TYPE)) return;
        PersonSnapshot.View v = PersonTalk.view(sp, menu.person);
        if (v == null) {
            sp.closeContainer();
            return;
        }
        v.say = say;
        PacketDistributor.sendToPlayer(sp, new PersonSnapshot(menu.containerId, v));
    }

    public @Nullable UUID person() { return person; }
    public PersonSnapshot.@Nullable View view() { return view; }
    public void setView(PersonSnapshot.View view) { this.view = view; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}
