package sk.realms.economy.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Denník ekonomických udalostí s obmedzenou dĺžkou (najstaršie sa zahadzujú). */
public final class EventJournal {
    public static final int DEFAULT_LIMIT = 2_000;

    private final ArrayDeque<EconomicEvent> events = new ArrayDeque<>();
    private final List<Consumer<EconomicEvent>> listeners = new ArrayList<>();
    private long nextId = 1;
    private int limit = DEFAULT_LIMIT;

    public EconomicEvent record(long day, String type, EventVisibility visibility, String subject, long amount, Map<String, String> data) {
        EconomicEvent event = new EconomicEvent(nextId++, day, type, visibility, subject, amount, data);
        events.addLast(event);
        while (events.size() > limit) events.removeFirst();
        for (Consumer<EconomicEvent> listener : listeners) listener.accept(event);
        return event;
    }

    public void addListener(Consumer<EconomicEvent> listener) { listeners.add(listener); }

    public void setLimit(int limit) {
        this.limit = Math.max(100, limit);
        while (events.size() > this.limit) events.removeFirst();
    }

    /** Udalosti s ID väčším ako {@code afterId}, v poradí vzniku (pre čitateľov ako nástenka či noviny). */
    public List<EconomicEvent> since(long afterId, Predicate<EconomicEvent> filter) {
        List<EconomicEvent> out = new ArrayList<>();
        for (EconomicEvent event : events) {
            if (event.id() > afterId && filter.test(event)) out.add(event);
        }
        return out;
    }

    /** Najnovšie udalosti, najnovšie prvé. */
    public List<EconomicEvent> recent(int max, Predicate<EconomicEvent> filter) {
        List<EconomicEvent> out = new ArrayList<>();
        Iterator<EconomicEvent> it = events.descendingIterator();
        while (it.hasNext() && out.size() < max) {
            EconomicEvent event = it.next();
            if (filter.test(event)) out.add(event);
        }
        return out;
    }

    public List<EconomicEvent> all() { return List.copyOf(events); }

    public long nextId() { return nextId; }

    public static EventJournal restore(List<EconomicEvent> saved, long nextId) {
        EventJournal journal = new EventJournal();
        journal.events.addAll(saved);
        journal.nextId = Math.max(nextId, saved.isEmpty() ? 1 : saved.getLast().id() + 1);
        return journal;
    }
}
