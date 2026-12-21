package com.jacob.jjk.compat.ftbquests;

import com.jacob.jjk.quest.Milestones;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.reward.ItemReward;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.task.AdvancementTask;
import dev.ftb.mods.ftbquests.quest.task.CheckmarkTask;
import dev.ftb.mods.ftbquests.quest.task.ItemTask;
import dev.ftb.mods.ftbquests.quest.task.KillTask;
import dev.ftb.mods.ftbquests.quest.task.Task;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dev-only check of the whole quest book against a real player (run with -Djjk.questtest=true, then /jjk questtest).
 *
 * 1. Every task and reward points at something real: items, entities, milestone advancements.
 * 2. Every quest is completed the way a player would: kill tasks by actually killing the curse with the player's
 *    attack, item tasks by putting the items in the player's inventory, milestone tasks through Milestones.grant (what
 *    the game's own hooks call; the self-test checks those hooks), the welcome checkmark as its button would. Quests are
 *    worked through in rounds, so each only starts once FTB Quests says its dependencies are done.
 * 3. Every reward is claimed, and the Sorcerer XP paid out must match the book's total.
 */
public final class QuestBookTest {
    public static final boolean ENABLED = Boolean.getBoolean("jjk.questtest");
    static final Logger LOG = LoggerFactory.getLogger("JJK-QuestTest");

    static ServerPlayer player;
    static java.util.UUID playerId;
    static int tick, rounds, fails, xpBefore, xpExpected;
    /** Phase 0 (before the walkthrough): a real domain clash inside a curse's domain. */
    static int clashTicks;
    static boolean clashCast;
    static com.jacob.jjk.curse.CurseEntity clashCurse;
    static final Map<Long, String> STUCK = new LinkedHashMap<>();
    static int lastXp;
    static List<String> lastWorked = new ArrayList<>();

    private QuestBookTest() {}

    static void fail(String what) {
        fails++;
        LOG.error("QUESTTEST FAIL {}", what);
    }

    static List<Quest> quests() {
        long group = QuestObjectBase.parseCodeString(FtbQuestsCompat.GROUP_ID);
        List<Quest> out = new ArrayList<>();
        for (Chapter c : ServerQuestFile.INSTANCE.getAllChapters())
            if (c.getGroup() != null && c.getGroup().id == group) out.addAll(c.getQuests());
        return out;
    }

    static String name(Quest q) {
        return q.getQuestChapter().getRawTitle() + " / " + q.getRawTitle();
    }

    static CompoundTag data(Task t) {
        CompoundTag tag = new CompoundTag();
        t.writeData(tag, player.registryAccess());
        return tag;
    }

    public static void start(ServerPlayer p) {
        player = p;
        playerId = p.getUUID();
        // a clean slate: nothing left over from earlier runs to interfere (a stray Rika once killed the test player)
        for (var e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(96), x -> !(x instanceof ServerPlayer))) e.discard();
        ServerLevel arena = p.server.getLevel(com.jacob.jjk.domain.Domains.DIM);
        if (arena != null) for (Entity e : List.copyOf((java.util.Collection<Entity>) (java.util.Collection<?>) com.google.common.collect.Lists.newArrayList(arena.getAllEntities())))
            if (e instanceof LivingEntity && !(e instanceof ServerPlayer)) e.discard();
        tick = rounds = fails = 0;
        STUCK.clear();
        SorcererData d = Sorcery.data(p);
        xpExpected = 0;
        for (String k : Milestones.ALL) {   // start from nothing, so every milestone has to be earned again
            var h = p.server.getAdvancements().get(Milestones.id(k));
            if (h != null) p.getAdvancements().revoke(h, "done");
        }
        List<Quest> qs = quests();
        int chapters = (int) qs.stream().map(Quest::getQuestChapter).distinct().count();
        LOG.info("QUESTTEST start: {} chapters, {} quests", chapters, qs.size());
        if (chapters != 7 || qs.size() != 83) fail("expected 7 chapters and 83 quests, found " + chapters + " and " + qs.size());
        // ---- 1. everything points at something real
        for (Quest q : qs) {
            if (q.getTasks().isEmpty()) fail(name(q) + ": no tasks");
            for (Task t : q.getTasks()) {
                if (t instanceof ItemTask it) {
                    ItemStack s = it.getItemStack();
                    if (s.isEmpty() || BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("ftbquests"))
                        fail(name(q) + ": item task with a missing item " + data(t));
                } else if (t instanceof KillTask) {
                    ResourceLocation id = ResourceLocation.tryParse(data(t).getString("entity"));
                    if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) fail(name(q) + ": kill task for unknown entity " + id);
                } else if (t instanceof AdvancementTask) {
                    ResourceLocation id = ResourceLocation.tryParse(data(t).getString("advancement"));
                    if (id == null || p.server.getAdvancements().get(id) == null) fail(name(q) + ": advancement task for missing " + id);
                } else if (!(t instanceof CheckmarkTask)) {
                    fail(name(q) + ": unexpected task type " + t.getType().getTypeId());
                }
            }
            for (Reward r : q.getRewards()) {
                if (r instanceof ItemReward ir) {
                    ItemStack s = ir.getItem();
                    if (s.isEmpty() || BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("ftbquests"))
                        fail(name(q) + ": item reward with a missing item");
                } else if (r instanceof SorcererXpReward) {
                    CompoundTag tag = new CompoundTag();
                    r.writeData(tag, p.registryAccess());
                    xpExpected += tag.getInt("xp");
                } else {
                    fail(name(q) + ": unexpected reward type " + r.getType().getTypeId());
                }
            }
        }
        p.sendSystemMessage(Component.literal("Quest book test started: " + qs.size() + " quests"));
        startClash(p);
    }

    /**
     * The two milestones the self-test's fake player can't reach, because they need a player taken into the domain
     * dimension: a Tide Disaster closes its domain over the player, the player opens their own inside it (the real
     * keypress handler), the more refined domain wins, the curse's domain shatters and the player is put back outside.
     */
    static void startClash(ServerPlayer p) {
        SorcererData d = Sorcery.data(p);
        if (com.jacob.jjk.domain.DomainType.of(d.innate) == null) {
            fail("domain clash: the test player's technique has no domain (" + d.innate + ")");
            clashTicks = -1;
            return;
        }
        d.domainReadyAt = 0;
        d.burnoutUntil = 0;
        d.energy = d.maxEnergy();
        p.setHealth(p.getMaxHealth() * 0.3f);   // desperation adds refinement: enough that the player's domain always wins
        // and full Resistance, so the swarm's sure-hit can't break the player's sign or kill them while they're that low
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 2000, 4, false, false));
        ServerLevel level = p.serverLevel();
        clashCurse = com.jacob.jjk.registry.ModEntities.type(com.jacob.jjk.curse.CurseType.TIDE_DISASTER).create(level);
        clashCurse.moveTo(p.getX() + 4, p.getY(), p.getZ(), 0, 0);
        clashCurse.setNoAi(true);
        level.addFreshEntity(clashCurse);
        boolean ok = com.jacob.jjk.domain.Domains.castCurse(clashCurse, com.jacob.jjk.domain.DomainType.HORIZON_OF_THE_CAPTIVATING_SKANDHA);
        if (!ok) fail("domain clash: the Tide Disaster wouldn't cast");
        clashTicks = 0;
        clashCast = false;
        LOG.info("QUESTTEST clash: Tide Disaster signing");
    }

    /** Hits until it dies, the way a player's attacks would. False if it wouldn't die. */
    static boolean beat(ServerPlayer p, LivingEntity e) {
        for (int i = 0; i < 400 && e.isAlive(); i++) {
            e.invulnerableTime = 0;
            e.hurt(p.damageSources().playerAttack(p), Math.max(1000f, e.getMaxHealth()));
        }
        return !e.isAlive();
    }

    /** Two milestones that look for players around them: clearing a cursed site, and Sukuna falling. */
    static void siteAndSukuna(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        // a cursed site's seal: wake it, exorcise what comes out, and the offering is revealed
        net.minecraft.core.BlockPos at = p.blockPosition().offset(6, 0, 0);
        level.setBlock(at, com.jacob.jjk.registry.ModBlocks.CURSE_SEAL.get().defaultBlockState(), 3);
        if (level.getBlockEntity(at) instanceof com.jacob.jjk.world.CurseSealBlockEntity seal) {
            seal.wakeForTest(level);
            int killed = 0;
            for (var id : List.copyOf(seal.held())) if (level.getEntity(id) instanceof LivingEntity le && beat(p, le)) killed++;
            seal.tickForTest(level);
            LOG.info("QUESTTEST site: {} curses let out and exorcised, offering revealed: {}", killed, level.getBlockState(at).is(net.minecraft.world.level.block.Blocks.CHEST));
            level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        } else fail("site: no seal block entity");
        if (!Milestones.has(p, Milestones.SITE_CLEARED)) fail("clearing a cursed site didn't reach its milestone");
        // Sukuna, beaten
        var sk = (com.jacob.jjk.sukuna.SukunaEntity) com.jacob.jjk.registry.ModEntities.type(com.jacob.jjk.curse.CurseType.SUKUNA).create(level);
        sk.moveTo(p.getX() - 6, p.getY(), p.getZ(), 0, 0);
        sk.setNoAi(true);
        level.addFreshEntity(sk);
        sk.skipEmerge();
        boolean dead = beat(p, sk);
        for (var it : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(16))) it.discard();
        if (!dead) { fail("Sukuna wouldn't die to the test's attacks"); sk.discard(); }
        if (!Milestones.has(p, Milestones.SUKUNA_DEFEATED)) fail("beating Sukuna didn't reach its milestone");
        LOG.info("QUESTTEST real-play milestones: site {}, sukuna {}", Milestones.has(p, Milestones.SITE_CLEARED), Milestones.has(p, Milestones.SUKUNA_DEFEATED));
    }

    /** Returns true while the clash phase is still running. */
    static boolean tickClash(ServerPlayer p) {
        if (clashTicks < 0) return false;
        clashTicks++;
        SorcererData d = Sorcery.data(p);
        var held = com.jacob.jjk.domain.Domains.holding(p);
        if (clashCast && !com.jacob.jjk.domain.Domains.casting(p) && !Milestones.has(p, Milestones.DOMAIN_CLASH) && held != null) {
            // lost the clash (refinement has a luck term): the game puts the player in burnout; the test lets them try again
            LOG.info("QUESTTEST clash: lost a clash at tick {}, trying again", clashTicks);
            d.burnoutUntil = 0;
            d.domainReadyAt = 0;
            clashCast = false;
        }
        if (!clashCast && held != null && held.inside && p.level().dimension() == com.jacob.jjk.domain.Domains.DIM && clashTicks % 10 == 0) {
            d.energy = d.maxEnergy();
            p.setHealth(p.getMaxHealth() * 0.3f);
            com.jacob.jjk.domain.Domains.key(p);   // what pressing X does
            clashCast = com.jacob.jjk.domain.Domains.casting(p);
            if (clashCast) LOG.info("QUESTTEST clash: player signing inside the curse's domain at tick {}", clashTicks);
        }
        boolean done = Milestones.has(p, Milestones.DOMAIN_CLASH) && Milestones.has(p, Milestones.SURVIVED_CURSE_DOMAIN)
                && com.jacob.jjk.domain.Domains.owned(p) == null && p.level().dimension() != com.jacob.jjk.domain.Domains.DIM;
        if (done || clashTicks > 1400) {
            if (!Milestones.has(p, Milestones.DOMAIN_CLASH)) fail("domain clash: the player won no clash (cast " + clashCast + ")");
            if (!Milestones.has(p, Milestones.SURVIVED_CURSE_DOMAIN)) fail("domain clash: surviving the curse's domain wasn't recorded");
            if (!Milestones.has(p, Milestones.DOMAIN_EXPANSION)) fail("domain clash: the player's own domain never opened");
            LOG.info("QUESTTEST clash: done at tick {} (clash {}, survived {}, expansion {})", clashTicks, Milestones.has(p, Milestones.DOMAIN_CLASH),
                    Milestones.has(p, Milestones.SURVIVED_CURSE_DOMAIN), Milestones.has(p, Milestones.DOMAIN_EXPANSION));
            if (clashCurse != null) {   // (moving between dimensions made a new copy of it: find it by id)
                for (var lvl : p.server.getAllLevels()) {
                    Entity e = lvl.getEntity(clashCurse.getUUID());
                    if (e != null) e.discard();
                }
            }
            p.setHealth(p.getMaxHealth());
            p.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
            clashTicks = -1;
            siteAndSukuna(p);
            xpBefore = Sorcery.data(p).xp;   // (the site pays XP of its own; count only what the book pays from here)
            return false;
        }
        return true;
    }

    /** Server tick. One round every 20 ticks: work on every quest that can start now. */
    public static void tick() {
        if (player == null) return;
        ServerPlayer live = player.server.getPlayerList().getPlayer(playerId);   // (a respawn makes a new player object)
        if (live == null) return;
        if (live != player) {
            fail("the test player died or changed dimension mid-test (" + player.getHealth() + " hp)");
            player = live;
        }
        if (tickClash(player)) return;
        if (++tick % 20 != 0) return;
        ServerPlayer p = player;
        TeamData data = TeamData.get(p);
        List<Quest> qs = quests();
        List<Quest> open = qs.stream().filter(q -> !data.isCompleted(q)).toList();
        if (open.isEmpty() || rounds++ > 40) {
            finish(data, qs, open);
            return;
        }
        int xpNow = Sorcery.data(p).xp;
        if (rounds > 1 && xpNow != lastXp) LOG.info("QUESTTEST xp +{} during round {} while working on {}", xpNow - lastXp, rounds - 1, lastWorked);
        lastXp = xpNow;
        lastWorked = new ArrayList<>();
        p.getInventory().clearContent();
        ServerLevel level = p.serverLevel();
        for (Quest q : open) {
            if (!data.canStartTasks(q, false)) continue;
            lastWorked.add(q.getRawTitle());
            for (Task t : q.getTasks()) {
                if (data.isCompleted(t)) continue;
                if (t instanceof ItemTask it) {
                    long n = data(t).getLong("count");
                    ItemStack s = it.getItemStack().copy();
                    s.setCount((int) Math.max(1, n));
                    if (!p.getInventory().add(s)) STUCK.put(q.id, name(q) + ": no room for " + s);
                } else if (t instanceof KillTask) {
                    CompoundTag tag = data(t);
                    EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(tag.getString("entity")));
                    long need = tag.getLong("value") - data.getProgress(t);
                    for (int i = 0; i < need; i++) killOne(p, level, type, q);
                } else if (t instanceof AdvancementTask) {
                    String adv = data(t).getString("advancement");
                    Milestones.grant(p, adv.substring(adv.lastIndexOf('/') + 1));
                } else if (t instanceof CheckmarkTask) {
                    ServerQuestFile.INSTANCE.withPlayerContext(p, () -> data.addProgress(t, 1L));
                }
            }
        }
        p.inventoryMenu.broadcastChanges();
    }

    static void killOne(ServerPlayer p, ServerLevel level, EntityType<?> type, Quest q) {
        Entity e = type.create(level);
        if (!(e instanceof LivingEntity le)) {
            STUCK.put(q.id, name(q) + ": " + type + " isn't a living entity");
            return;
        }
        le.moveTo(p.getX() + 3, p.getY(), p.getZ() + 3, 0, 0);
        if (le instanceof Mob m) {
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.COMMAND, null);
            m.setNoAi(true);
        }
        level.addFreshEntity(le);
        for (int i = 0; i < 20 && le.isAlive(); i++) {
            le.invulnerableTime = 0;
            le.hurt(p.damageSources().playerAttack(p), Math.max(1000f, le.getMaxHealth() * 2));
        }
        if (le.isAlive()) {
            STUCK.put(q.id, name(q) + ": " + type + " survived the player's attacks");
            le.discard();
        }
    }

    static void finish(TeamData data, List<Quest> qs, List<Quest> open) {
        ServerPlayer p = player;
        player = null;
        for (Quest q : open) fail("not completed: " + name(q) + (STUCK.containsKey(q.id) ? " (" + STUCK.get(q.id) + ")" : "")
                + (data.canStartTasks(q, false) ? "" : " [dependencies not done]"));
        // ---- 3. claim every reward
        p.getInventory().clearContent();
        int beforeClaims = Sorcery.data(p).xp;
        if (beforeClaims != xpBefore) LOG.info("QUESTTEST xp +{} from play during the walkthrough (not rewards)", beforeClaims - xpBefore);
        int claimed = 0, total = 0;
        for (Quest q : qs) {
            for (Reward r : q.getRewards()) {
                total++;
                data.claimReward(p, r, false);
                if (data.isRewardClaimed(p.getUUID(), r)) claimed++;
                else fail("reward not claimed: " + name(q) + " / " + r.getType().getTypeId());
                p.getInventory().clearContent();   // room for the next one
            }
        }
        int gained = Sorcery.data(p).xp - beforeClaims;
        if (gained != xpExpected) fail("claiming paid " + gained + " Sorcerer XP, the book lists " + xpExpected);
        int done = qs.size() - open.size();
        LOG.info("QUESTTEST DONE: {}/{} quests completed in {} rounds, {}/{} rewards claimed, {} Sorcerer XP, {} failures",
                done, qs.size(), rounds, claimed, total, gained, fails);
        p.sendSystemMessage(Component.literal("Quest book test: " + done + "/" + qs.size() + " quests, " + claimed + "/" + total + " rewards, " + fails + " failures"));
    }
}
