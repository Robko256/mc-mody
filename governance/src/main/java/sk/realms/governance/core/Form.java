package sk.realms.governance.core;

import static sk.realms.governance.core.Holder.COUNCIL;
import static sk.realms.governance.core.Holder.GOVERNMENT;
import static sk.realms.governance.core.Holder.HEAD;
import static sk.realms.governance.core.Holder.PEOPLE;

/**
 * Formy vlády, ktoré zakladateľ vybral (docs/governance/01, kap. 2). Forma je len šablóna ústavy: určí východiskové
 * rozdelenie moci v poradí {@link Power}, radu a výber hlavy štátu; potom sa dá všetko zmeniť.
 */
public enum Form {
    ABSOLUTE_MONARCHY(Choice.INHERIT, false, HEAD, HEAD, HEAD, HEAD, HEAD, HEAD),
    CONSTITUTIONAL_MONARCHY(Choice.INHERIT, true, COUNCIL, COUNCIL, GOVERNMENT, GOVERNMENT, GOVERNMENT, COUNCIL),
    PRESIDENTIAL_REPUBLIC(Choice.PEOPLE, true, COUNCIL, COUNCIL, HEAD, HEAD, HEAD, PEOPLE),
    PARLIAMENTARY_REPUBLIC(Choice.COUNCIL, true, COUNCIL, COUNCIL, GOVERNMENT, GOVERNMENT, COUNCIL, COUNCIL),
    ARISTOCRACY(Choice.COUNCIL, true, COUNCIL, COUNCIL, COUNCIL, HEAD, HEAD, COUNCIL),
    PLUTOCRACY(Choice.WEALTH, true, COUNCIL, HEAD, HEAD, HEAD, HEAD, COUNCIL),
    MERCHANT_REPUBLIC(Choice.COUNCIL, true, COUNCIL, COUNCIL, GOVERNMENT, COUNCIL, HEAD, COUNCIL),
    MERITOCRACY(Choice.MERIT, true, GOVERNMENT, GOVERNMENT, GOVERNMENT, HEAD, GOVERNMENT, COUNCIL),
    DICTATORSHIP(Choice.FORCE, false, HEAD, HEAD, HEAD, HEAD, HEAD, HEAD),
    THEOCRACY(Choice.FAITH, false, HEAD, GOVERNMENT, GOVERNMENT, HEAD, HEAD, HEAD),
    CHURCH_STATE(Choice.FAITH, true, HEAD, COUNCIL, GOVERNMENT, HEAD, HEAD, COUNCIL),
    NECROCRACY(Choice.ETERNAL, false, HEAD, HEAD, GOVERNMENT, HEAD, HEAD, HEAD);

    public final Choice choice;
    public final boolean council;
    private final Holder[] powers;

    Form(Choice choice, boolean council, Holder... powers) {
        this.choice = choice;
        this.council = council;
        this.powers = powers;
    }

    public Holder holder(Power p) { return powers[p.ordinal()]; }
}
