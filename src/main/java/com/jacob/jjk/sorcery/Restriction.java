package com.jacob.jjk.sorcery;

/**
 * Heavenly Restriction: a trade forced on someone at birth, not something they choose (that's a Binding Vow).
 * PHYSICAL is Toji/Maki's kind (no cursed energy at all, a body far past human limits);
 * CURSED is Mechamaru's kind (a frail body, but an enormous reserve of cursed energy).
 */
public enum Restriction {
    NONE("None", ""),
    PHYSICAL("Heavenly Restriction (Body)", "No cursed energy. A body beyond human limits."),
    CURSED("Heavenly Restriction (Cursed Energy)", "A frail body. A vast sea of cursed energy.");

    public final String displayName;
    public final String blurb;

    Restriction(String displayName, String blurb) {
        this.displayName = displayName;
        this.blurb = blurb;
    }

    public static Restriction byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : NONE;
    }
}
