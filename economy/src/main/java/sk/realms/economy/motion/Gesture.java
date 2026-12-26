package sk.realms.economy.motion;

import java.util.Locale;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Spoločná súprava giest (tools/art/motion/gesta.py). Nové gesto pridaj sem aj do súpravy; zhodu stráži MotionTest. */
public enum Gesture {
    /** Ukáže pred seba. */ UKAZ,
    /** Švihom ruky pošle ostatných vpred. */ POVEL,
    /** Zdvihne obe ruky k nebu. */ ZDVIH,
    /** Udrie do zeme. */ UDER,
    /** Pritiahne si niečo k sebe. */ PRITIAHNI,
    /** Odtlačí oboma dlaňami. */ ODTLAC,
    /** Presekne vzduch pred sebou. */ ROZMACH,
    /** Krúži rukami okolo neviditeľnej gule. */ TKAJ,
    /** Rozhrnie priestor ako oponu. */ OTVOR,
    /** Zovrie päsť natiahnutej ruky. */ ZOVRI,
    /** Zastaví dlaňou. */ ZASTAV,
    /** Privolá k sebe otvorenou dlaňou. */ PRIVOLAJ,
    /** Ruka na srdce a potom hore. */ PRISAHA,
    /** Prsty na spánky. */ SPANKY,
    /** Pomaly spustí ruky, akoby niekoho uspával. */ USPI,
    /** Prejde si dlaňou po tvári. */ TVAR,
    /** Kľakne a dotkne sa zeme. */ KLAK,
    /** Zakloní sa a zareve. */ REV,
    /** Úklon. */ POKLONA,
    /** Stiahne páku automatu. */ PAKA,
    /** Posunie žetóny na stôl. */ STAVKA,
    /** Skáče rukami hore. */ VYHRA,
    /** Chytí sa za hlavu. */ PREHRA;

    public final Identifier id = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "gesto_" + name().toLowerCase(Locale.ROOT));
}
