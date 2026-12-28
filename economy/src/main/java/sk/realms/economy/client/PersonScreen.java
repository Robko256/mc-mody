package sk.realms.economy.client;

import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.PersonMenu;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.net.PersonRequest;
import sk.realms.economy.net.PersonSnapshot;
import sk.realms.economy.net.PersonSnapshot.View;

/** Karta človeka: kto to je, aký je, ako sa má a čo zažil. Kto nemá dar vidieť dovnútra, vidí len to, čo dáva najavo. */
public class PersonScreen extends LedgerScreen<PersonMenu> {
    private static final int BAR = 60;

    public PersonScreen(PersonMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "mind"); }

    public static void updated() {
        if (Minecraft.getInstance().screen instanceof PersonScreen screen) screen.refreshView();
    }

    /** Otvorí kartu odkiaľkoľvek; či sa to smie, rozhodne server. */
    public static void open(UUID person) { ClientPacketDistributor.sendToServer(new PersonRequest(person, PersonRequest.CARD)); }

    /** Záložka so spomienkami a vzťahmi. */
    public void showLife() { reopen(tabs().size() - (told() ? 2 : 1)); }

    private PersonSnapshot.Plea plea() { return loaded() ? menu.view().plea : null; }

    /** Čo treba vybaviť (svedok, stráž), je prvá záložka; bez toho ostane len človek a jeho život. */
    @Override protected List<Component> tabs() { return plea() == null ? pages() : java.util.stream.Stream.concat(java.util.stream.Stream.of((Component) Component.translatable(plea().title())), pages().stream()).toList(); }

    private boolean told() { return loaded() && menu.view().story != null; }

    private List<Component> pages() { return told() ? List.of(tr("tab.person"), tr("tab.life"), tr("tab.story")) : List.of(tr("tab.person"), tr("tab.life")); }

    /** Poradie záložky človeka: 0 = človek, 1 = život, 2 = jeho príbeh, −1 = čo treba vybaviť. */
    private int page(int tab) { return plea() == null ? tab : tab - 1; }
    @Override protected boolean loaded() { return menu.view() != null; }
    @Override protected long balance() { return 0; }
    @Override protected Status message() { return null; }

    @Override
    protected List<Chip> chips() {
        View v = menu.view();
        return v != null && v.inside ? List.of(new Chip(tr("inside"), Ui.HEADER_TEXT)) : List.of();
    }

    @Override
    protected Component heading() { return loaded() ? Folk.name(menu.view().name) : super.heading(); }

    @Override
    protected Component subtitle() { return loaded() ? tr("age", menu.view().age, Component.translatable(sk.realms.economy.people.Life.phase(menu.view().body).key())) : super.subtitle(); }

    @Override
    protected void widgets(int tab) {
        View v = menu.view();
        if (page(tab) < 0) choices(v.plea);
        if (page(tab) != 0) return;
        UUID id = UUID.fromString(v.id);
        main = primary(PW, tr(!v.near ? "far" : v.talked ? "talk.more" : "talk"), () -> ClientPacketDistributor.sendToServer(new PersonRequest(id, PersonRequest.TALK)));
        main.active = v.near;
        if (v.book) button(LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("book"), UiButton.Kind.SECONDARY, () -> ClientPacketDistributor.sendToServer(new PersonRequest(id, PersonRequest.BOOK)));
    }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        View v = menu.view();
        if (page(tab) < 0) plea(g, v);
        else if (page(tab) == 0) person(g, v);
        else if (page(tab) == 1) life(g, v);
        else story(g, v.story);
    }

    private static final int CHOICE = 46;

    /** Každá možnosť je tlačidlo a pod ním jedna veta, čo sa stane. */
    private void choices(PersonSnapshot.Plea p) {
        UUID id = UUID.fromString(menu.view().id);
        int y = Ui.RTOP + 14;
        for (PersonSnapshot.Choice c : p.choices()) {
            UiButton b = button(RX0, y, PW, Ui.ACTION_H, Component.translatable(c.label(), money(c.sum())), y == Ui.RTOP + 14 ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY,
                    () -> ClientPacketDistributor.sendToServer(new PersonRequest(id, PersonRequest.CHOICE + c.id())));
            b.active = c.open() && menu.view().near;
            y += CHOICE;
        }
    }

    private void plea(GuiGraphicsExtractor g, View v) {
        PersonSnapshot.Plea p = v.plea;
        if (p.mark() > 0) g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, sk.realms.economy.client.people.Marks.TEXTURE, LX0, Ui.TOP, (p.mark() - 1) * 32, 0, 32, 32, 128, 32);
        int x = p.mark() > 0 ? 42 : 0, y = Ui.TOP + 2;
        Ui.wrap(g, font, Component.translatable(p.text(), p.args().toArray()), LX0 + x, y, PW - x, Ui.INK, 5);
        y = Ui.TOP + 62;
        if (!v.say.isEmpty()) y += Ui.wrap(g, font, Component.literal("„").append(sk.realms.economy.mind.Say.text(v.say)).append("“"), LX0, y, PW, Ui.STAMP, 3) + 8;
        if (!p.hint().isEmpty()) Ui.wrap(g, font, Component.translatable(p.hint()), LX0, y, PW, Ui.INK_SOFT, 4);
        label(g, tr("plea"), RX0, y = Ui.RTOP);
        y += 14;
        for (PersonSnapshot.Choice c : p.choices()) {
            Ui.wrap(g, font, Component.translatable(c.effect()), RX0, y + Ui.ACTION_H + 4, PW, Ui.INK_SOFT, 2);
            y += CHOICE;
        }
    }

    private void person(GuiGraphicsExtractor g, View v) {
        int y = Ui.TOP;
        for (int i = 0; i < v.roles.size() && i < 3; i++, y += 11) {
            Ui.text(g, font, Component.translatable(v.roles.get(i)), LX0, y, 110, Ui.INK);
            Ui.textRight(g, font, Ui.fit(font, v.places.get(i), 62), LX1, y, Ui.INK_SOFT);
        }
        if (v.inside) {
            bar(g, tr("wealth"), v.wealth, LX0, y, Ui.BRASS_DARK);
            bar(g, tr("standing"), v.standing, LX0, y + 11, Ui.BRASS_DARK);
            y += 22;
        }
        label(g, tr("nature"), LX0, y += 5);
        y += 12;
        for (PersonSnapshot.Trait t : v.traits) {
            bar(g, Component.translatable(t.trait()), t.percent(), LX0, y, Ui.INK_SOFT);
            y += 11;
        }
        if (v.traits.size() < 7) Ui.wrap(g, font, tr("nature.more"), LX0, y + 3, PW, Ui.INK_SOFT, 3);

        label(g, tr("mood"), RX0, y = Ui.RTOP);
        y += 12;
        if (v.feelings.isEmpty()) {
            Ui.text(g, font, tr("calm"), RX0, y, PW, Ui.INK);
            y += 11;
        }
        for (PersonSnapshot.Feeling f : v.feelings) {
            Component name = Component.translatable(f.emotion());
            if (v.inside) {
                bar(g, f.days() == 0 ? name : tr("held", name), f.level(), RX0, y, f.days() == 0 ? Ui.STAMP : Ui.BRASS);
            } else Ui.bold(g, font, tr(f.level() > 50 ? "strong" : "slight", name), RX0, y, PW, Ui.INK);
            y += 11;
        }
        if (!v.feelings.isEmpty()) {
            PersonSnapshot.Feeling f = v.feelings.getFirst();
            if (!f.cause().isEmpty()) y += Ui.wrap(g, font, tr("because", what(f.cause(), f.who())), RX0, y + 2, PW, Ui.INK_SOFT, 2) + 2;
            else if (f.days() != 0) y += Ui.wrap(g, font, f.days() < 0 ? tr("held.on") : tr("held.for", days(f.days())), RX0, y + 2, PW, Ui.INK_SOFT, 2) + 2;
        }
        if (!v.wish.isEmpty()) y += Ui.wrap(g, font, tr("wish", Component.translatable(v.wish)), RX0, y + 2, PW, Ui.INK_SOFT, 2) + 2;
        Ui.rule(g, RX0, RX1, y + 4);
        label(g, tr("you"), RX0, y += 9);
        both(g, tr("trust"), v.trust, y + 12);
        both(g, tr("affection"), v.affection, y + 23);
        y += 38;
        if (!v.say.isEmpty()) Ui.wrap(g, font, Component.literal("„").append(sk.realms.economy.mind.Say.text(v.say)).append("“"), RX0, y, PW, Ui.STAMP, 3);
    }

    /** O čo sa usiluje a čo má za sebou. */
    private void story(GuiGraphicsExtractor g, PersonSnapshot.Story s) {
        label(g, tr("goal"), LX0, Ui.TOP);
        int y = Ui.TOP + 13;
        if (s.goal().isEmpty()) y += Ui.wrap(g, font, tr("goal.closed", sk.realms.economy.mind.PersonTalk.OPEN), LX0, y, PW, Ui.INK_SOFT, 4);
        else {
            y += Ui.wrap(g, font, sk.realms.economy.mind.Say.text(s.goal()), LX0, y, PW, Ui.INK, 3) + 4;
            Ui.bar(g, LX0, y, PW, 5, s.percent() / 100.0, Ui.BRASS);
            y += 14;
        }
        for (String n : s.notes()) y += Ui.wrap(g, font, sk.realms.economy.mind.Say.text(n), LX0, y, PW, Ui.INK_SOFT, 3) + 5;
        label(g, tr("story"), RX0, y = Ui.RTOP);
        y += 13;
        if (s.steps().isEmpty()) Ui.wrap(g, font, tr("story.none"), RX0, y, PW, Ui.INK_SOFT, 4);
        for (PersonSnapshot.Step x : s.steps()) {
            if (y > Ui.BOTTOM - 14) break;
            Ui.text(g, font, x.ago() <= 0 ? common("today") : tr("ago", days(x.ago())), RX0, y, PW, Ui.INK_SOFT);
            y += 10 + Ui.wrap(g, font, sk.realms.economy.mind.Say.text(x.text()), RX0, y + 10, PW, Ui.INK, 2) + 5;
        }
    }

    private void life(GuiGraphicsExtractor g, View v) {
        boolean open = v.inside || v.trust >= sk.realms.economy.mind.PersonTalk.OPEN;
        label(g, tr("memories"), LX0, Ui.TOP);
        if (v.memories.isEmpty()) Ui.wrap(g, font, tr(open ? "memories.none" : "memories.closed", sk.realms.economy.mind.PersonTalk.OPEN), LX0, Ui.TOP + 13, PW, Ui.INK_SOFT, 5);
        int y = Ui.TOP + 13;
        for (PersonSnapshot.Memory m : v.memories) {
            Ui.text(g, font, what(m.key(), m.who()), LX0, y, PW, m.good() ? Ui.GREEN : Ui.RED);
            Ui.text(g, font, m.ago() <= 0 ? common("today") : tr("ago", days(m.ago())), LX0, y + 10, PW, Ui.INK_SOFT);
            y += 23;
        }
        label(g, tr("ties"), RX0, Ui.RTOP);
        if (v.ties.isEmpty()) Ui.wrap(g, font, tr(open ? "ties.none" : "memories.closed", sk.realms.economy.mind.PersonTalk.OPEN), RX0, Ui.RTOP + 13, PW, Ui.INK_SOFT, 5);
        y = Ui.RTOP + 13;
        for (PersonSnapshot.Tie t : v.ties) {
            Ui.bold(g, font, Folk.name(t.who()), RX0, y, PW, Ui.INK);
            both(g, tr("trust"), t.trust(), y + 11);
            both(g, tr("affection"), t.affection(), y + 22);
            y += 38;
        }
    }

    /** Zážitok a koho sa týkal: „Hádka: Ján Mráz“. */
    private static Component what(String key, String who) {
        return who.isEmpty() ? Component.translatable(key) : Component.translatable(key).append(": ").append(Folk.name(who));
    }

    /** Názov, pásik a percentá. */
    private void bar(GuiGraphicsExtractor g, Component name, int percent, int x, int y, int color) {
        Ui.text(g, font, name, x, y, PW - BAR - 32, Ui.INK);
        Ui.bar(g, x + PW - BAR - 28, y + 1, BAR, 6, percent / 100.0, color);
        Ui.textRight(g, font, percent + " %", x + PW, y, Ui.INK_SOFT);
    }

    /** Vzťah od −100 do 100 %. */
    private void both(GuiGraphicsExtractor g, Component name, int percent, int y) {
        Ui.text(g, font, name, RX0, y, PW - BAR - 40, Ui.INK);
        Ui.bar(g, RX0 + PW - BAR - 34, y + 1, BAR, 6, Math.abs(percent) / 100.0, percent < 0 ? Ui.RED : Ui.GREEN);
        Ui.textRight(g, font, (percent < 0 ? "−" + -percent : String.valueOf(percent)) + " %", RX1, y, percent < 0 ? Ui.RED : Ui.INK_SOFT);
    }
}
