package com.jacob.jjk.curse;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;

import java.util.function.Supplier;

/**
 * Every kind of curse, and everything the registries, renderers and spawn rules need to know about it.
 * Grade uses the sorcerer scale (0 = Grade 4 ... 4 = Special Grade).
 * absorbable marks curses Geto's Cursed Spirit Manipulation will be able to take in later.
 */
public enum CurseType {
    //            id                 name                grade  xp  absorb  w     h    scale shadow egg colours            factory                        attributes
    FLY_HEAD("fly_head", "Fly Head", 0, 3, true, 0.7f, 1.0f, 1.0f, 0.3f, 0x6B5A7A, 0xD02020, FlyHeadEntity::new, FlyHeadEntity::createAttributes),
    GNAWING_GRUB("gnawing_grub", "Gnawing Grub", 0, 4, true, 0.8f, 0.55f, 1.0f, 0.4f, 0xD6C6A8, 0x6A1020, GnawingGrubEntity::new, GnawingGrubEntity::createAttributes),
    LURKER("lurker", "Lurker", 1, 8, true, 0.8f, 2.3f, 1.0f, 0.5f, 0x4A3F5C, 0xE0C030, LurkerEntity::new, LurkerEntity::createAttributes),
    WEEPING_DOLL("weeping_doll", "Weeping Doll", 1, 10, true, 0.6f, 1.6f, 1.0f, 0.35f, 0xEAE4DA, 0x5C2E24, WeepingDollEntity::new, WeepingDollEntity::createAttributes),
    HUNDRED_EYE("hundred_eye", "Hundred-Eye", 1, 12, true, 1.0f, 1.75f, 1.0f, 0.5f, 0x9E707A, 0xB450FF, HundredEyeEntity::new, HundredEyeEntity::createAttributes),
    GLUTTON("glutton", "Glutton", 2, 20, true, 1.9f, 2.0f, 1.0f, 1.2f, 0x98808A, 0xF0F0E0, GluttonEntity::new, GluttonEntity::createAttributes),
    TEKE_TEKE("teke_teke", "Teke Teke", 2, 22, true, 0.9f, 0.9f, 1.0f, 0.5f, 0x282E4A, 0xD0D0D0, TekeTekeEntity::new, TekeTekeEntity::createAttributes),
    ROKUROKUBI("rokurokubi", "Rokurokubi", 2, 25, true, 0.6f, 2.6f, 1.0f, 0.4f, 0x2C2A4E, 0xA82428, RokurokubiEntity::new, RokurokubiEntity::createAttributes),
    KUCHISAKE_ONNA("kuchisake_onna", "Kuchisake-onna", 3, 45, true, 0.6f, 2.3f, 1.0f, 0.4f, 0x8B1A1A, 0xE8E8E8, KuchisakeOnnaEntity::new, KuchisakeOnnaEntity::createAttributes),
    TSUCHIGUMO("tsuchigumo", "Tsuchigumo", 3, 50, true, 1.8f, 1.1f, 1.0f, 1.0f, 0x3E322A, 0xE0D4BE, TsuchigumoEntity::new, TsuchigumoEntity::createAttributes),
    FINGER_BEARER("finger_bearer", "Finger Bearer", 4, 150, false, 1.6f, 3.8f, 1.45f, 1.4f, 0x1E1A24, 0x9B1B30, FingerBearerEntity::new, FingerBearerEntity::createAttributes),
    CINDER_DISASTER("jogo", "Jogo", 4, 220, true, 1.6f, 3.0f, 1.25f, 1.4f, 0x2E2826, 0xFF8A20, CinderDisasterEntity::new, CinderDisasterEntity::createAttributes),
    GROVE_DISASTER("hanami", "Hanami", 4, 220, true, 1.0f, 3.1f, 1.0f, 0.8f, 0x5A4430, 0xF0E080, GroveDisasterEntity::new, GroveDisasterEntity::createAttributes),
    TIDE_DISASTER("dagon", "Dagon", 4, 220, true, 1.8f, 2.8f, 1.0f, 1.3f, 0x30565E, 0x96FFEC, TideDisasterEntity::new, TideDisasterEntity::createAttributes),
    FLESH_DISASTER("mahito", "Mahito", 4, 250, true, 0.8f, 2.4f, 1.0f, 0.5f, 0xB0AABA, 0x3CF0DC, FleshDisasterEntity::new, FleshDisasterEntity::createAttributes),
    // only ever at her own site (no natural spawning, never absorbed)
    RIKA("rika", "Rika", 4, 400, false, 1.6f, 4.4f, 1.0f, 1.4f, 0xE8E2EE, 0xFF5FB4, RikaEntity::new, RikaEntity::createAttributes),
    // the King of Curses: only ever called up at a Finger Altar or out of a twenty-finger vessel
    SUKUNA("sukuna", "Ryomen Sukuna", 4, 1000, false, 1.1f, 3.0f, 1.0f, 1.0f, 0x1E1418, 0xC8102E,
            com.jacob.jjk.sukuna.SukunaEntity::new, com.jacob.jjk.sukuna.SukunaEntity::createAttributes),
    // JJK Additions: the secondary final boss. At the Sealed Gate, or taking over a cleared boss site; never absorbed
    KENJAKU("kenjaku", "Kenjaku", 4, 800, false, 0.6f, 1.8f, 1.0f, 0.5f, 0x15121A, 0x7A1E2E, KenjakuEntity::new, KenjakuEntity::createAttributes),
    // JJK Additions, Phase 7 (new entries only ever go at the end: servants are synced by position)
    NINE_TAILED_COURTESAN("nine_tailed_courtesan", "Nine-Tailed Courtesan", 4, 240, true, 0.8f, 2.6f, 1f, 0.6f, 0x3B1E4E, 0xF2B8C6, NineTailedCourtesanEntity::new, NineTailedCourtesanEntity::createAttributes),
    POX_MOTHER("pox_mother", "Pox Mother", 4, 240, true, 1.0f, 2.8f, 1f, 0.8f, 0x4A5A3A, 0xC9C2A8, PoxMotherEntity::new, PoxMotherEntity::createAttributes),
    GASHADOKURO("gashadokuro", "Gashadokuro", 4, 260, true, 2.6f, 4.8f, 2.0f, 2.5f, 0xD8CFB4, 0x7A1E1E, GashadokuroEntity::new, GashadokuroEntity::createAttributes),
    QUAKE_CATFISH("quake_catfish", "Quake Catfish", 4, 240, true, 2.6f, 2.2f, 1.4f, 2.0f, 0x3A3550, 0xE8C840, QuakeCatfishEntity::new, QuakeCatfishEntity::createAttributes),
    FALLING_DARUMA("falling_daruma", "Falling Daruma", 3, 50, true, 1.9f, 2.0f, 1f, 1.1f, 0xB3261E, 0xF0E2C0, FallingDarumaEntity::new, FallingDarumaEntity::createAttributes),
    HOLLOW_WORM("hollow_worm", "Hollow Worm", 3, 55, true, 1.7f, 1.8f, 1f, 1.2f, 0xB89A8C, 0x5A1A24, HollowWormEntity::new, HollowWormEntity::createAttributes),
    SKY_RAY("sky_ray", "Sky Ray", 2, 24, true, 1.9f, 0.8f, 1f, 1.0f, 0x35506E, 0xD8C9A0, SkyRayEntity::new, SkyRayEntity::createAttributes),
    ROC_WINGED_CURSE("roc_winged_curse", "Roc-Winged Curse", 3, 50, true, 1.7f, 1.9f, 1f, 1.3f, 0x4A3A34, 0xD9A441, RocWingedCurseEntity::new, RocWingedCurseEntity::createAttributes),
    RAINBOW_SERPENT("rainbow_serpent", "Rainbow Serpent", 3, 55, true, 1.4f, 1.3f, 1f, 1.1f, 0xE4E0EA, 0x4FB6B0, RainbowSerpentEntity::new, RainbowSerpentEntity::createAttributes),
    CLOTH_WRAITH("cloth_wraith", "Cloth Wraith", 2, 24, true, 0.8f, 1.6f, 1f, 0.3f, 0xE8E2D2, 0x8A2A36, ClothWraithEntity::new, ClothWraithEntity::createAttributes),
    PACK_OX("pack_ox", "Pack Ox", 1, 10, true, 1.4f, 1.7f, 1f, 0.9f, 0x3A2C24, 0x9FB05A, PackOxEntity::new, PackOxEntity::createAttributes),
    HASSHAKU_SAMA("hasshaku_sama", "Hasshaku-sama", 3, 55, false, 0.7f, 2.9f, 1f, 0.5f, 0xD9DEE6, 0x2E3A5A, HasshakuSamaEntity::new, HasshakuSamaEntity::createAttributes),
    TENOME("tenome", "Tenome", 2, 25, true, 0.7f, 1.9f, 1f, 0.5f, 0x8E7A5E, 0xE8D060, TenomeEntity::new, TenomeEntity::createAttributes),
    KUNEKUNE("kunekune", "Kunekune", 3, 48, true, 0.7f, 2.6f, 1f, 0.4f, 0xF4F4F0, 0xB8C4C0, KunekuneEntity::new, KunekuneEntity::createAttributes),
    OKIKU("okiku", "Okiku", 2, 24, true, 0.6f, 1.9f, 1f, 0.4f, 0x5A7A8A, 0xE8F0F4, OkikuEntity::new, OkikuEntity::createAttributes),
    PAPER_LANTERN("paper_lantern", "Paper Lantern", 0, 4, true, 0.6f, 0.9f, 1f, 0.3f, 0xE8B060, 0xA02018, PaperLanternEntity::new, PaperLanternEntity::createAttributes),
    GAKI("gaki", "Gaki", 1, 11, true, 0.7f, 1.5f, 1f, 0.4f, 0x7A5648, 0xE07030, GakiEntity::new, GakiEntity::createAttributes),
    NURE_ONNA("nure_onna", "Nure-onna", 3, 52, true, 1.0f, 2.2f, 1f, 0.9f, 0x24403A, 0xC8D8C0, NureOnnaEntity::new, NureOnnaEntity::createAttributes),
    OVERTIME_SALARYMAN("overtime_salaryman", "Overtime Salaryman", 2, 25, true, 0.6f, 2.0f, 1f, 0.4f, 0x2A2E38, 0xE2D3C0, OvertimeSalarymanEntity::new, OvertimeSalarymanEntity::createAttributes),
    // JJK Additions 0.61. The rival is a person: its real grade is rolled when it turns up (see RivalSorcererEntity)
    RIVAL_SORCERER("rival_sorcerer", "Rival Sorcerer", 3, 25, false, 0.6f, 1.8f, 1f, 0.5f, 0x20263A, 0xC8B48A, RivalSorcererEntity::new, RivalSorcererEntity::createAttributes),
    CANNONEER("cannoneer", "Cannoneer", 4, 250, false, 0.6f, 1.9f, 1f, 0.5f, 0x3A2A22, 0x60D8FF, CannoneerEntity::new, CannoneerEntity::createAttributes),
    FRAMEBOUND_HEIR("framebound_heir", "Framebound Heir", 4, 250, true, 1.0f, 3.0f, 1f, 0.8f, 0xD8CFC0, 0x5A1230, FrameboundHeirEntity::new, FrameboundHeirEntity::createAttributes),
    QUICKSILVER_ALCHEMIST("quicksilver_alchemist", "Quicksilver Alchemist", 4, 260, true, 0.8f, 2.7f, 1f, 0.6f, 0xB8C4CC, 0x3A2E5A, QuicksilverAlchemistEntity::new, QuicksilverAlchemistEntity::createAttributes),
    // Special Grade, but no boss: see isBoss
    STORMWAKE_LEVIATHAN("stormwake_leviathan", "Stormwake Leviathan", 4, 220, true, 1.8f, 1.6f, 1f, 1.4f, 0x33485A, 0xD8803A, StormwakeLeviathanEntity::new, StormwakeLeviathanEntity::createAttributes),
    // ordinary mobs' bodies: see CursedMob. They replace natural spawns of the mob they look like (CursedSwaps)
    WAILER("wailer", "Wailer", 1, 11, true, 0.6f, 1.7f, 1f, 0.5f, 0x8E9A92, 0x7A4FD0, WailerEntity::new, WailerEntity::createAttributes),
    MARROW_ARCHER("marrow_archer", "Marrow Archer", 1, 10, true, 0.6f, 1.99f, 1f, 0.5f, 0xC8C4BC, 0x96202C, MarrowArcherEntity::new, MarrowArcherEntity::createAttributes),
    ROT_HOUND("rot_hound", "Rot Hound", 0, 4, true, 0.6f, 0.85f, 1f, 0.5f, 0x9C9C84, 0xAAFF5A, RotHoundEntity::new, RotHoundEntity::createAttributes),
    HOLLOW_VILLAGER("hollow_villager", "Hollow Villager", 1, 12, true, 0.6f, 1.95f, 1f, 0.5f, 0x6A5444, 0x0C0812, HollowVillagerEntity::new, HollowVillagerEntity::createAttributes),
    WATCHER("watcher", "Watcher", 3, 50, true, 0.6f, 2.9f, 1f, 0.5f, 0x17101E, 0xFF285A, WatcherEntity::new, WatcherEntity::createAttributes),
    UNDERTOW("undertow", "Undertow", 2, 22, true, 0.6f, 1.95f, 1f, 0.5f, 0x2A5A5E, 0x6EF0FF, UndertowEntity::new, UndertowEntity::createAttributes),
    BLACK_SHEEP("black_sheep", "Black Sheep", 0, 3, true, 0.9f, 1.3f, 1f, 0.7f, 0xE6E6E6, 0x1A1420, BlackSheepEntity::new, BlackSheepEntity::createAttributes),
    GORGER("gorger", "Gorger", 1, 12, true, 2.08f, 2.08f, 1f, 1f, 0x5FA04E, 0x4A1430, GorgerEntity::new, GorgerEntity::createAttributes),
    BROOD_MOTHER("brood_mother", "Brood Mother", 2, 25, true, 1.4f, 0.9f, 1f, 0.8f, 0x342D27, 0xE8E2CE, BroodMotherEntity::new, BroodMotherEntity::createAttributes),
    SLEEPLESS("sleepless", "Sleepless", 2, 22, true, 0.9f, 0.5f, 1f, 0.75f, 0x43518A, 0xF4ECFA, SleeplessEntity::new, SleeplessEntity::createAttributes),
    FALLEN_IDOL("fallen_idol", "Fallen Idol", 3, 55, true, 1.4f, 2.7f, 1f, 0.7f, 0xCFC3B4, 0x5A2A78, FallenIdolEntity::new, FallenIdolEntity::createAttributes),
    MOURNER("mourner", "Mourner", 3, 50, true, 4f, 4f, 1f, 1.5f, 0xE4E2EA, 0x1A1424, MournerEntity::new, MournerEntity::createAttributes),
    // Special Grade, but no boss: see isBoss
    CALAMITY_BEAST("calamity_beast", "Calamity Beast", 4, 230, true, 1.95f, 2.2f, 1f, 1.1f, 0x4A4440, 0xE02838, CalamityBeastEntity::new, CalamityBeastEntity::createAttributes);

    public static final String[] GRADE_NAMES = {"Grade 4", "Grade 3", "Grade 2", "Grade 1", "Special Grade"};

    public final String id;
    public final String displayName;
    public final int grade;
    /** Sorcerer XP for exorcising one. */
    public final int xp;
    public final boolean absorbable;
    public final float width, height;
    /** Model scale in the renderer (hitbox already accounts for it). */
    public final float renderScale, shadow;
    public final int eggPrimary, eggSecondary;
    public final EntityType.EntityFactory<? extends CurseEntity> factory;
    public final Supplier<AttributeSupplier.Builder> attributes;

    CurseType(String id, String displayName, int grade, int xp, boolean absorbable, float width, float height, float renderScale, float shadow,
              int eggPrimary, int eggSecondary, EntityType.EntityFactory<? extends CurseEntity> factory, Supplier<AttributeSupplier.Builder> attributes) {
        this.id = id;
        this.displayName = displayName;
        this.grade = grade;
        this.xp = xp;
        this.absorbable = absorbable;
        this.width = width;
        this.height = height;
        this.renderScale = renderScale;
        this.shadow = shadow;
        this.eggPrimary = eggPrimary;
        this.eggSecondary = eggSecondary;
        this.factory = factory;
        this.attributes = attributes;
    }

    public String gradeName() {
        return GRADE_NAMES[grade];
    }

    public boolean isSpecial() {
        return grade == 4;
    }

    /** A boss bar, an arena, a talisman, an announcement: every Special Grade but these two. */
    public boolean isBoss() {
        return isSpecial() && this != STORMWAKE_LEVIATHAN && this != CALAMITY_BEAST;
    }

    /** The ids four curses had before 0.61. Worlds, stored curses, boss records and configs still hold them. */
    public static final java.util.Map<String, String> RENAMED = java.util.Map.of("cinder_disaster", "jogo", "grove_disaster", "hanami",
            "tide_disaster", "dagon", "flesh_disaster", "mahito");

    public static String currentId(String id) {
        return RENAMED.getOrDefault(id, id);
    }

    public static CurseType byId(String saved) {
        String id = currentId(saved);
        for (CurseType t : values()) if (t.id.equals(id)) return t;
        return null;
    }
}
