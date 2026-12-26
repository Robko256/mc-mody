package sk.realms.elite.core;

import java.util.List;
import sk.realms.economy.mind.Emotion;

/** Druh služobníka s vlastným pravidlom a telom: amok ({@link Senti}) alebo akuma ({@link Akuma}). */
public interface Kind {
    String key();

    /** Začiatok kľúčov textov; tak sa volá aj moc, ktorou drží ľudí. */
    String tag();

    /** Cesta k modelu, textúre a pohybom. */
    String model();

    int health();

    int damage();

    /** Rýchlosť v % človeka a zväčšenie modelu v %. */
    int speed();

    int scale();

    float width();

    float height();

    List<Emotion> feels();

    /** Stojí alebo sa vznáša na mieste, chodiť nevie. */
    boolean rooted();

    /** Vie konať, aj keď pri ňom nie je hráč (stačia záznamy ľudí). */
    boolean distant();

    /** Rozkaz naň potrebuje ukázaného človeka, hráča alebo tvora. */
    boolean aims();
}
