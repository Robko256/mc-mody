package sk.realms.civilization.core;

import java.util.Locale;

/** Dôležitosť pracoviska: kto prvý dostane ľudí, suroviny a kuriéra. */
public enum Priority {
    CRITICAL, HIGH, NORMAL, LOW;

    public String translationKey() { return "realms_civilization.priority." + name().toLowerCase(Locale.ROOT); }
}
