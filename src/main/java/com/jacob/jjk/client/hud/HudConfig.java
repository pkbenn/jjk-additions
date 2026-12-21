package com.jacob.jjk.client.hud;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client settings for the sorcerer HUD, so it can share the screen with other mods in a modpack: which corner it sits
 * in, how far in from the edges, how big, how dark its backdrop is, and where the RCT and domain key hints go.
 * Saved in config/jjk-client.toml; also editable in game (Mods > Jujutsu Sorcery > Config).
 */
public final class HudConfig {
    public enum Anchor { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

    public enum KeyHints { IN_PANEL, BOTTOM_RIGHT, HIDDEN }

    public enum Style { CARDS, CLASSIC }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue SHOW = B
            .comment("Show the sorcerer HUD (grade, cursed energy, techniques).")
            .define("show", true);
    public static final ModConfigSpec.EnumValue<Style> STYLE = B
            .comment("CARDS: icons, cooldown sweeps and bars. CLASSIC: the old compact text list.")
            .defineEnum("style", Style.CARDS);
    public static final ModConfigSpec.EnumValue<Anchor> ANCHOR = B
            .comment("Which corner of the screen the HUD sits in.")
            .defineEnum("anchor", Anchor.TOP_LEFT);
    public static final ModConfigSpec.IntValue OFFSET_X = B
            .comment("How far in from the left or right edge, in GUI pixels.")
            .defineInRange("offsetX", 4, 0, 4000);
    public static final ModConfigSpec.IntValue OFFSET_Y = B
            .comment("How far in from the top or bottom edge, in GUI pixels.")
            .defineInRange("offsetY", 4, 0, 4000);
    public static final ModConfigSpec.DoubleValue SCALE = B
            .comment("Size of the HUD (1.0 = normal text size).")
            .defineInRange("scale", 0.6, 0.25, 1.5);
    public static final ModConfigSpec.DoubleValue CARD_SCALE = B
            .comment("Size of the CARDS style HUD (1.0 = designed size).")
            .defineInRange("cardScale", 0.8, 0.25, 2.0);
    public static final ModConfigSpec.DoubleValue BACKGROUND = B
            .comment("Opacity of the dark backdrop behind the HUD (0 = none).")
            .defineInRange("backgroundOpacity", 0.35, 0.0, 1.0);
    public static final ModConfigSpec.EnumValue<KeyHints> KEY_HINTS = B
            .comment("Where the Reverse Cursed Technique and Domain key hints go: in the HUD panel, on their own in the bottom-right corner, or hidden.")
            .defineEnum("keyHints", KeyHints.IN_PANEL);
    public static final ModConfigSpec.BooleanValue CUTSCENES = B
            .comment("Domain Expansion cutscenes take over your camera for about three seconds. Off: you keep your own view (you're still held still while it plays, so fights stay fair).")
            .define("cutscenes", true);
    public static final ModConfigSpec.BooleanValue IMPACT_FRAMES = B
            .comment("Manga-style impact frames on signature hits (Black Flash, Hollow Purple, Fuga...): a split-second inverted flash with speed lines.")
            .define("impactFrames", true);

    public static final ModConfigSpec SPEC = B.build();

    public static boolean cutscenes() {
        return get(CUTSCENES, true);
    }

    public static boolean impactFrames() {
        return get(IMPACT_FRAMES, true);
    }

    /** Safe before the config has loaded (the HUD can draw on the title-screen frame where it hasn't). */
    static <T> T get(ModConfigSpec.ConfigValue<T> v, T fallback) {
        try {
            return SPEC.isLoaded() ? v.get() : fallback;
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    public static boolean show() { return get(SHOW, true); }
    public static Anchor anchor() { return get(ANCHOR, Anchor.TOP_LEFT); }
    public static int offsetX() { return get(OFFSET_X, 4); }
    public static int offsetY() { return get(OFFSET_Y, 4); }
    public static Style style() { return get(STYLE, Style.CARDS); }
    public static float scale() { return style() == Style.CARDS ? get(CARD_SCALE, 0.8).floatValue() : get(SCALE, 0.6).floatValue(); }
    /** The text-list size, for the classic panel and the corner key hints. */
    public static float classicScale() { return get(SCALE, 0.6).floatValue(); }
    public static float background() { return get(BACKGROUND, 0.35).floatValue(); }
    public static KeyHints keyHints() { return get(KEY_HINTS, KeyHints.IN_PANEL); }

    private HudConfig() {}
}
