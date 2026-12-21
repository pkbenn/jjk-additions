package com.jacob.jjk;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseScaling;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.JjkDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.UUID;

/**
 * JJK Additions phase checks for CI: run the dedicated server with -Djjk.additionstest=true (gradle runChecks). It
 * logs one PASS/FAIL line per check, a final "ADDITIONS CHECKS DONE: n passed, m failed" line, then stops the server.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class AdditionsChecks {
    public static final boolean ENABLED = Boolean.getBoolean("jjk.additionstest");
    private static final Logger LOG = LoggerFactory.getLogger("JJK-Additions");
    private static int ticks, pass, fail;

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (!ENABLED || ++ticks != 40) return;
        MinecraftServer server = event.getServer();
        try {
            phase1(server.overworld());
        } catch (Exception e) {
            LOG.error("FAIL exception", e);
            fail++;
        }
        LOG.info("ADDITIONS CHECKS DONE: {} passed, {} failed", pass, fail);
        server.halt(false);
    }

    static void check(String name, boolean ok, String detail) {
        if (ok) pass++; else fail++;
        LOG.info("{} {} - {}", ok ? "PASS" : "FAIL", name, detail);
    }

    static <T extends Entity> T spawn(ServerLevel level, EntityType<T> type, double x) {
        T e = type.create(level);
        e.moveTo(x, 201, 0.5, 0, 0);
        if (e instanceof Mob m) m.setNoAi(true);
        level.addFreshEntity(e);
        return e;
    }

    static void phase1(ServerLevel level) {
        level.setChunkForced(0, 0, true);
        level.setChunkForced(1, 0, true);
        for (int x = 0; x < 32; x++) for (int z = 0; z < 16; z++) level.setBlock(new BlockPos(x, 200, z), Blocks.STONE.defaultBlockState(), 3);

        // XP table before and after
        LOG.info("TABLE grade XP before (Jacob): {}", Arrays.toString(Grades.BASE_XP_REQUIRED));
        LOG.info("TABLE grade XP after (x{}): {}", com.jacob.jjk.config.ServerConfig.GRADE_XP_MULT.get(), Arrays.toString(Grades.XP_REQUIRED));
        boolean tripled = true;
        for (int i = 0; i < Grades.XP_REQUIRED.length; i++) tripled &= Grades.XP_REQUIRED[i] == Grades.BASE_XP_REQUIRED[i] * 3;
        check("grade XP is 3x at every grade", tripled, Arrays.toString(Grades.XP_REQUIRED));
        check("kill XP multiplier defaults to 1.0", Grades.killXp(45) == 45, "Kuchisake-onna 45 -> " + Grades.killXp(45));

        // Every curse: final max health, and special grades at >= 1500 and full health on spawn
        double x = 1.5;
        for (CurseType t : CurseType.values()) {
            CurseEntity c = spawn(level, ModEntities.type(t), x);
            x += 1.5;
            double base = c.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
            LOG.info("TABLE {} ({}): base {} -> max {} (health {})", t.displayName, t.gradeName(), (int) base, (int) c.getMaxHealth(), (int) c.getHealth());
            if (t.isSpecial()) {
                check(t.displayName + " max health >= 1500 and full on spawn", c.getMaxHealth() >= 1500 && c.getHealth() == c.getMaxHealth(),
                        (int) c.getHealth() + "/" + (int) c.getMaxHealth());
            } else {
                check(t.displayName + " max health is 2x", Math.abs(c.getMaxHealth() - base * 2) < 0.01, (int) base + " -> " + (int) c.getMaxHealth());
            }
            if (t == CurseType.SUKUNA) check("Sukuna override 5000", c.getMaxHealth() == 5000f, "" + c.getMaxHealth());
            c.discard();
        }

        // Unload and reload three times: still exactly 2x, one modifier, wounds kept
        Entity c = spawn(level, ModEntities.type(CurseType.GLUTTON), 20.5);
        ((CurseEntity) c).setHealth(100f);
        for (int i = 1; i <= 3; i++) {
            CompoundTag tag = new CompoundTag();
            c.save(tag);
            c.discard();
            c = EntityType.create(tag, level).orElseThrow();
            c.setUUID(UUID.randomUUID());
            level.addFreshEntity(c);
            CurseEntity g = (CurseEntity) c;
            AttributeInstance hp = g.getAttribute(Attributes.MAX_HEALTH);
            long mods = hp.getModifiers().stream().filter(m -> m.id().equals(CurseScaling.HEALTH_ID)).count();
            check("Glutton reload " + i + ": exactly 2x, one modifier, health kept", g.getMaxHealth() == 320f && mods == 1 && g.getHealth() == 100f,
                    "max " + g.getMaxHealth() + ", modifiers " + mods + ", health " + g.getHealth());
        }
        c.discard();

        // One melee hit and one technique hit each deal 2x
        CurseEntity glutton = spawn(level, ModEntities.type(CurseType.GLUTTON), 24.5);
        Pig pig = spawn(level, EntityType.PIG, 25.5);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        pig.setHealth(1000);
        float attack = (float) glutton.getAttributeValue(Attributes.ATTACK_DAMAGE);
        glutton.doHurtTarget(pig);
        float melee = 1000 - pig.getHealth();
        check("curse melee deals 2x", Math.abs(melee - attack * 2) < 0.01, "attack " + attack + " -> dealt " + melee);
        pig.invulnerableTime = 0;
        pig.setHealth(1000);
        pig.hurt(JjkDamage.technique(glutton, glutton), 5f);
        float tech = 1000 - pig.getHealth();
        check("curse technique deals 2x", Math.abs(tech - 10f) < 0.01, "technique 5 -> dealt " + tech);
        glutton.discard();
        pig.discard();
    }

    private AdditionsChecks() {}
}
