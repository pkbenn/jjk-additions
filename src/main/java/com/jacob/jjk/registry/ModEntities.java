package com.jacob.jjk.registry;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, JJKMod.MODID);

    /** One entity type per curse, built from its CurseType. */
    public static final Map<CurseType, DeferredHolder<EntityType<?>, EntityType<? extends CurseEntity>>> CURSES = new EnumMap<>(CurseType.class);

    static {
        for (CurseType t : CurseType.values()) {
            CURSES.put(t, ENTITIES.register(t.id, () -> {
                EntityType.Builder<? extends CurseEntity> b = EntityType.Builder.of(t.factory, MobCategory.MONSTER)
                        .sized(t.width, t.height).clientTrackingRange(t.isSpecial() ? 12 : 10);
                if (t == CurseType.CINDER_DISASTER || t == CurseType.FINGER_BEARER || t == CurseType.POX_MOTHER || t == CurseType.GASHADOKURO || t == CurseType.GAKI || t == CurseType.FRAMEBOUND_HEIR) b.fireImmune();
                return b.build(t.id);
            }));
        }
        CurseType.RENAMED.forEach((old, now) -> ENTITIES.addAlias(JJKMod.id(old), JJKMod.id(now)));
    }

    public static final DeferredHolder<EntityType<?>, EntityType<com.jacob.jjk.tool.last.VeilEntity>> VEIL = ENTITIES.register("veil",
            () -> EntityType.Builder.<com.jacob.jjk.tool.last.VeilEntity>of(com.jacob.jjk.tool.last.VeilEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(16).updateInterval(20).noSummon().build("veil"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.jacob.jjk.tool.last.BroomEntity>> BROOM = ENTITIES.register("broom",
            () -> EntityType.Builder.<com.jacob.jjk.tool.last.BroomEntity>of(com.jacob.jjk.tool.last.BroomEntity::new, MobCategory.MISC)
                    .sized(1.0f, 0.4f).clientTrackingRange(10).noSummon().build("broom"));

    /** Puppet Manipulation: the battle puppet and the giant mech. Never saved, never spawn naturally. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.jacob.jjk.puppet.PuppetEntity>> PUPPET = ENTITIES.register("battle_puppet",
            () -> EntityType.Builder.<com.jacob.jjk.puppet.PuppetEntity>of(com.jacob.jjk.puppet.PuppetEntity::new, MobCategory.MISC)
                    .sized(0.7f, 1.8f).clientTrackingRange(10).noSummon().build("battle_puppet"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.jacob.jjk.puppet.MechEntity>> MECH = ENTITIES.register("cursed_mech",
            () -> EntityType.Builder.<com.jacob.jjk.puppet.MechEntity>of(com.jacob.jjk.puppet.MechEntity::new, MobCategory.MISC)
                    .sized(3.0f, 5.4f).clientTrackingRange(12).noSummon().build("cursed_mech"));

    /** Ten Shadows shikigami. Never saved with the world and never spawn naturally: only a summoner calls them. */
    public static final Map<com.jacob.jjk.shadows.Shiki, DeferredHolder<EntityType<?>, EntityType<? extends com.jacob.jjk.shadows.ShikigamiEntity>>> SHIKI =
            new EnumMap<>(com.jacob.jjk.shadows.Shiki.class);

    static {
        shiki(com.jacob.jjk.shadows.Shiki.DOG_WHITE, 0.7f, 1.0f, (t, l) -> new com.jacob.jjk.shadows.DivineDogEntity(t, l, com.jacob.jjk.shadows.Shiki.DOG_WHITE));
        shiki(com.jacob.jjk.shadows.Shiki.DOG_BLACK, 0.7f, 1.0f, (t, l) -> new com.jacob.jjk.shadows.DivineDogEntity(t, l, com.jacob.jjk.shadows.Shiki.DOG_BLACK));
        shiki(com.jacob.jjk.shadows.Shiki.TOTALITY, 1.2f, 1.6f, (t, l) -> new com.jacob.jjk.shadows.DivineDogEntity(t, l, com.jacob.jjk.shadows.Shiki.TOTALITY));
        shiki(com.jacob.jjk.shadows.Shiki.NUE, 1.0f, 1.3f, com.jacob.jjk.shadows.NueEntity::new);
        shiki(com.jacob.jjk.shadows.Shiki.TOAD, 1.5f, 1.4f, com.jacob.jjk.shadows.ToadEntity::new);
        shiki(com.jacob.jjk.shadows.Shiki.RABBITS, 0.4f, 0.6f, com.jacob.jjk.shadows.RabbitEscapeEntity::new);
        shiki(com.jacob.jjk.shadows.Shiki.MAHORAGA, 1.5f, 3.2f, com.jacob.jjk.shadows.MahoragaEntity::new);
    }

    private static void shiki(com.jacob.jjk.shadows.Shiki k, float w, float h, EntityType.EntityFactory<? extends com.jacob.jjk.shadows.ShikigamiEntity> f) {
        SHIKI.put(k, ENTITIES.register(k.id, () -> EntityType.Builder.<com.jacob.jjk.shadows.ShikigamiEntity>of(
                (EntityType.EntityFactory<com.jacob.jjk.shadows.ShikigamiEntity>) (EntityType.EntityFactory<?>) f, MobCategory.MISC)
                .sized(w, h).clientTrackingRange(10).noSummon().build(k.id)));
    }

    @SuppressWarnings("unchecked")
    public static <T extends CurseEntity> EntityType<T> type(CurseType t) {
        return (EntityType<T>) CURSES.get(t).get();
    }

    public static void attributes(EntityAttributeCreationEvent event) {
        for (CurseType t : CurseType.values()) event.put(type(t), t.attributes.get().build());
        event.put(PUPPET.get(), com.jacob.jjk.puppet.PuppetEntity.attrs().build());
        event.put(MECH.get(), com.jacob.jjk.puppet.MechEntity.attrs().build());
        for (var en : SHIKI.entrySet()) {
            var a = switch (en.getKey()) {
                case DOG_WHITE, DOG_BLACK -> com.jacob.jjk.shadows.DivineDogEntity.dog();
                case TOTALITY -> com.jacob.jjk.shadows.DivineDogEntity.totality();
                case NUE -> com.jacob.jjk.shadows.NueEntity.attrs();
                case TOAD -> com.jacob.jjk.shadows.ToadEntity.attrs();
                case RABBITS -> com.jacob.jjk.shadows.RabbitEscapeEntity.attrs();
                case MAHORAGA -> com.jacob.jjk.shadows.MahoragaEntity.attrs();
            };
            event.put(en.getValue().get(), a.build());
        }
    }

    /** Curses spawn like other monsters: in the dark, on solid ground. Special grades are much rarer on top of their tiny weight. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        for (CurseType t : CurseType.values()) {
            EntityType<Monster> type = (EntityType) CURSES.get(t).get();
            event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    t == CurseType.KUNEKUNE ? (et, level, reason, pos, random) -> level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
                            && level.getLevel().isDay() && level.canSeeSky(pos) && Monster.checkMobSpawnRules(et, level, reason, pos, random) && gradeAllows(t, level, pos, reason)
                            : t == CurseType.ROT_HOUND ? (et, level, reason, pos, random) -> Monster.checkMonsterSpawnRules(et, level, reason, pos, random) && gradeAllows(t, level, pos, reason)
                            && (reason != net.minecraft.world.entity.MobSpawnType.NATURAL || !level.getLevel().isDay() && level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) > 0
                            && random.nextFloat() < com.jacob.jjk.config.CurseNumbers.get("rot_hound.spawnChance"))   // out in the woods at night, not in the caves under them
                            : (et, level, reason, pos, random) -> Monster.checkMonsterSpawnRules(et, level, reason, pos, random)
                            && (!t.isSpecial() || random.nextInt(4) == 0) && gradeAllows(t, level, pos, reason),
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

    /**
     * The world grows with you: a curse only appears naturally near a sorcerer at most one grade below it, so a new
     * player meets Grade 4 and Grade 3 curses, and the Special Grades only come for Grade 1s. (Spawners, eggs and the
     * cursed sites aren't limited.)
     */
    public static boolean gradeAllows(CurseType t, net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.core.BlockPos pos,
                                      net.minecraft.world.entity.MobSpawnType reason) {
        if (reason != net.minecraft.world.entity.MobSpawnType.NATURAL && reason != net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION) return true;
        if (level.getRandom().nextFloat() >= com.jacob.jjk.config.CurseNumbers.get("curseSpawning.rate")) return false;
        var p = level.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 128, false);
        return p != null && gradeAllows(t, com.jacob.jjk.sorcery.Sorcery.data(p).grade());
    }

    public static boolean gradeAllows(CurseType t, int playerGrade) {
        return t.grade <= playerGrade + 1;
    }

    private ModEntities() {}
}
