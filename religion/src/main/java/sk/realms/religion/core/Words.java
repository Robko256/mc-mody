package sk.realms.religion.core;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Slová kultu: každý boh môže mať vlastné znenie vety, ináč platí spoločné. */
public final class Words {
    private Words() {
    }

    public static MutableComponent tr(God g, String key, Object... args) { return Component.translatable(g.text("realms_religion." + key, Language.getInstance()::has), args); }

    public static MutableComponent tr(Cult c, String key, Object... args) { return tr(c.kind(), key, args); }
}
