package sk.realms.governance.core;

/** Čistenie textov od hráča (mená, tituly). */
public final class Text {
    private Text() {
    }

    public static String clean(String s, int max) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '§') i++;
            else if (!Character.isISOControl(c)) out.append(c);
        }
        String t = out.toString().strip().replaceAll("\\s+", " ");
        return t.length() > max ? t.substring(0, max).strip() : t;
    }
}
