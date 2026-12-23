package com.jacob.jjk;

import com.jacob.jjk.sorcery.Restriction;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = JJKMod.MODID)
public final class ServerEvents {

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        SorcererData d = Sorcery.data(p);
        if (!d.rolledRestriction) {
            d.rolledRestriction = true;
            if (!d.sixEyes) {
                Restriction r = com.jacob.jjk.sorcery.HeavenlyBody.roll(p.getRandom());
                if (r != Restriction.NONE) com.jacob.jjk.sorcery.HeavenlyBody.grant(p, d, r);
            }
        }
        if (!d.rolledInnate) {   // the innate technique: Limitless or Ten Shadows
            var rolled = com.jacob.jjk.sorcery.Innate.roll(p.getRandom());
            while (rolled == com.jacob.jjk.sorcery.Innate.PUPPET_MANIPULATION && d.restriction == Restriction.PHYSICAL)
                rolled = com.jacob.jjk.sorcery.Innate.roll(p.getRandom());   // no cursed energy: no puppets
            d.setInnate(rolled);
            com.jacob.jjk.sorcery.HeavenlyBody.bindToInnate(p, d);
            if (d.restriction != Restriction.PHYSICAL)
                p.sendSystemMessage(Component.literal("Your innate technique: " + d.innate.displayName + ".").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (!d.rolledSixEyes) {
            d.rolledSixEyes = true;
            String keys = d.innate.keys();
            p.sendSystemMessage(Component.literal("Cursed energy flows through you. Default keys: R Divergent Fist, " + keys + ". Type /jjk for stats.")
                    .withStyle(ChatFormatting.AQUA));
            if (d.restriction == Restriction.NONE && p.getRandom().nextFloat() < 0.05f) {
                Sorcery.awakenSixEyes(p, d); // born with it: 1 in 20
            }
        }
        Sorcery.applyAttributes(p, d);
        Sorcery.sync(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        SorcererData d = Sorcery.data(p);
        d.takeoverTicks = 0;
        Sorcery.applyAttributes(p, d);
        p.setHealth(p.getMaxHealth());
        Sorcery.sync(p);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            Sorcery.tickPlayer(p);
            if (p.tickCount % 20 == 0) {
                com.jacob.jjk.sorcery.JjkDamage.seen(p);
                for (ItemStack s : com.jacob.jjk.curse.Baubles.worn(p))   // trophies worn as baubles work as they do when carried
                    if (s.getItem() instanceof com.jacob.jjk.curse.BossRewards.Trophy) s.inventoryTick(p.level(), p, -1, false);
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        Sorcery.tickServer();
        com.jacob.jjk.sorcery.Stun.tick();
        com.jacob.jjk.curse.CurseTasks.tick();
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.getTickCount() % 20 == 0) com.jacob.jjk.world.Concealment.refresh(server);
        if (SelfTest.ENABLED) SelfTest.tick();
    }

    @SubscribeEvent
    public static void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        if (SelfTest.ENABLED) SelfTest.start(event.getServer().overworld());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        Sorcery.clearEffects();
        com.jacob.jjk.sorcery.Stun.clear();
        com.jacob.jjk.curse.CurseTasks.clear();
        com.jacob.jjk.world.Concealment.clear();
        com.jacob.jjk.sorcery.CeSense.clear();
        com.jacob.jjk.sorcery.JjkDamage.clear();
    }

    /** Divergent Fist: boosts the next melee hit while charged. (Runs early, so the PvE scaling below sees its result.) */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        SorcererData d = Sorcery.data(p);
        // A melee hit is jujutsu if it's a charged Divergent Fist, a cursed tool, or a Heavenly-Restricted body.
        if (event.getSource().getDirectEntity() == p && !com.jacob.jjk.sorcery.JjkDamage.isJjk(event.getSource())) {
            if (d.fistCharged) com.jacob.jjk.sorcery.JjkDamage.tagMelee(event.getSource());   // jujutsu, but the weapon part isn't grade-scaled (onFistHit scales the CE part)
            else if (d.restriction == Restriction.PHYSICAL
                    || "jjk".equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getNamespace()))
                com.jacob.jjk.sorcery.JjkDamage.tagMelee(event.getSource());
        }
        if (d.restriction == Restriction.PHYSICAL) {
            event.setAmount(com.jacob.jjk.sorcery.HeavenlyBody.onMeleeHit(p, d, event.getEntity(), event.getAmount()));
            return;
        }
        if (!d.fistCharged) return;
        event.setAmount(Sorcery.onFistHit(p, d, event.getEntity(), event.getAmount()));
    }

    /**
     * Techniques hit mobs harder as the sorcerer rises (Grades.PVE); players are left alone. This has to be the last
     * word on the damage: Lodestone recomputes every magic-type hit from its original amount in LivingDamageEvent.Pre,
     * which silently undid a multiplier applied any earlier (most techniques are magic damage).
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onPveScale(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player) {
            // between players, the server's PvP setting (techniques only; swords and fists are left alone)
            if (com.jacob.jjk.sorcery.JjkDamage.isTechnique(event.getSource())
                    && com.jacob.jjk.sorcery.JjkDamage.credit(event.getSource().getEntity()) != null && event.getSource().getEntity() != event.getEntity())
                event.setNewDamage(event.getNewDamage() * (float) com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.PVP_TECHNIQUE_DAMAGE, 1.0));
            return;
        }
        if (com.jacob.jjk.innate.EnergyDischarge.isBlast(event.getSource())) {   // JJK Additions: its own grade table, and a hard cap
            event.setNewDamage(Math.min(event.getNewDamage(), com.jacob.jjk.innate.EnergyDischarge.cap()));
            return;
        }
        if (!com.jacob.jjk.sorcery.JjkDamage.isTechnique(event.getSource())) return;
        ServerPlayer p = com.jacob.jjk.sorcery.JjkDamage.credit(event.getSource().getEntity());
        if (p != null) event.setNewDamage(event.getNewDamage() * com.jacob.jjk.sorcery.Grades.pve(Sorcery.data(p).grade()));
        // mobs from outside jujutsu take a third of a cursed technique (weapons and Heavenly Restriction in full)
        if (com.jacob.jjk.sorcery.TechniqueResistance.resists(event.getEntity(), event.getSource()))
            event.setNewDamage(event.getNewDamage() * com.jacob.jjk.sorcery.TechniqueResistance.SCALE);
        // last of all: the few who live through Hollow Purple
        event.setNewDamage(com.jacob.jjk.sorcery.JjkDamage.purpleCap(event.getEntity(), event.getSource(), event.getNewDamage()));
    }

    /** Keep count of how much of each player's damage was jujutsu. */
    @SubscribeEvent
    public static void onDamaged(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if (!event.getEntity().level().isClientSide) com.jacob.jjk.sorcery.JjkDamage.record(event.getEntity(), event.getSource(), event.getNewDamage());
    }

    /** Killing curses (hostile mobs) gives sorcerer XP and a chance at Sukuna's fingers. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !(victim instanceof Enemy)) return;
        Entity killer = event.getSource().getEntity();
        if (killer instanceof com.jacob.jjk.shadows.ShikigamiEntity s && !s.isWild() && s.owner() != null) killer = s.owner();   // a shikigami's kill is its summoner's
        if (killer instanceof CurseEntity c && c.isServant()) killer = c.master();   // and an absorbed curse's kill is its master's
        if (victim instanceof CurseEntity vc && vc.isServant()) return;   // someone's released curse: no XP, no drops
        if (victim instanceof com.jacob.jjk.curse.GorgerEntity g && !g.whole()) return;   // JJK Additions: a Gorger counts once, not once a piece
        // Middle Management marks a death on its goop blocks (same tick, at HIGHEST): all of it turns to goop, so no XP and no boss rewards.
        if (victim.getPersistentData().contains("middlemanagement_goop_death") && victim.getPersistentData().getLong("middlemanagement_goop_death") == victim.level().getGameTime()) return;
        boolean stored = com.jacob.jjk.curse.Kenjaku.stored(victim);   // JJK Additions: Kenjaku's stored copies drop nothing of their own
        boolean boss = !stored && victim instanceof CurseEntity bc && com.jacob.jjk.curse.BossRewards.isBoss(bc.curseType());
        if (boss)   // everyone who fought it gets their own reward, however it died
            com.jacob.jjk.curse.BossRewards.reward(((CurseEntity) victim).curseType(), victim, killer instanceof ServerPlayer kp ? kp : null);
        if (victim instanceof CurseEntity head && head.getPersistentData().getBoolean(com.jacob.jjk.curse.BossRewards.SITE_HEAD))   // JJK Additions
            com.jacob.jjk.curse.BossRewards.lower(head, killer instanceof ServerPlayer kp ? kp : null);
        if (victim instanceof CurseEntity sc) shareXp(sc, killer instanceof ServerPlayer kp ? kp : null);   // JJK Additions
        if (!(killer instanceof ServerPlayer p)) return;
        // XP only for a kill made mostly with jujutsu; drops and the exorcism tally happen either way.
        boolean earned = com.jacob.jjk.sorcery.JjkDamage.earned(victim, p);
        if (earned && victim instanceof CurseEntity) com.jacob.jjk.sorcery.JjkDamage.exorcisedBy(victim, p);
        if (!earned) p.displayClientMessage(Component.literal("No XP - finish it with your cursed energy, not mundane damage").withStyle(ChatFormatting.GRAY), true);

        SorcererData d = Sorcery.data(p);
        EntityType<?> type = victim.getType();
        float chance;
        if (victim instanceof CurseEntity curse) {
            // Exorcising curses is how sorcerers grow: fixed XP by curse grade, and a tally for later techniques.
            CurseType ct = curse.curseType();
            d.exorcised.merge(ct.id, 1, Integer::sum);
            if (earned) {
                int gained = com.jacob.jjk.sorcery.JjkDamage.scaled(curse, com.jacob.jjk.world.Respawns.xp(curse, com.jacob.jjk.sorcery.Grades.killXp(curse.killXp())));
                Sorcery.addXp(p, d, gained);
                p.displayClientMessage(Component.literal((ct == CurseType.RIVAL_SORCERER ? "Defeated " : "Exorcised ") + ct.displayName + " (" + CurseType.GRADE_NAMES[curse.grade()] + ")  +" + gained + " XP"
                        + (gained < com.jacob.jjk.world.Respawns.xp(curse, com.jacob.jjk.sorcery.Grades.killXp(curse.killXp())) ? " (less: most of the damage wasn't jujutsu)" : ""))
                        .withStyle(ChatFormatting.AQUA), true);
            }
            chance = ct == CurseType.FINGER_BEARER ? 1f : ct == CurseType.SUKUNA ? 0 : 0.01f + ct.grade * 0.02f;   // (Sukuna drops his own)
            if (stored || ct == CurseType.RIVAL_SORCERER) chance = 0;   // (a rival drops its own things, never a finger)
            else if (!boss) {   // (a boss's cores, relics and fingers came from BossRewards, per fighter)
                com.jacob.jjk.tool.ToolEvents.curseDrops(ct, victim);
                com.jacob.jjk.armor.CursedArmor.curseDrops(ct, victim);
            } else if (ct != CurseType.FINGER_BEARER) chance = 0;
            if (ct == CurseType.FINGER_BEARER) {
                if (com.jacob.jjk.world.Respawns.bearerFinger(victim, p.getRandom())) victim.level().addFreshEntity(new ItemEntity(victim.level(), victim.getX(), victim.getY() + 1, victim.getZ(),
                        new ItemStack(ModItems.SUKUNA_FINGER.get())));
                chance = 0; // that was its finger
            }
        } else {
            // Not curses, so not much: 1 XP for most mobs, up to 5 for tough ones; the great vanilla bosses are worth more.
            int xp = type == EntityType.WITHER || type == EntityType.ENDER_DRAGON ? 50 : type == EntityType.WARDEN ? 40 : type == EntityType.ELDER_GUARDIAN ? 20
                    : Math.max(1, Math.min(5, Math.round(victim.getMaxHealth() / 20f)));
            if (earned) Sorcery.addXp(p, d, com.jacob.jjk.sorcery.JjkDamage.scaled(victim, com.jacob.jjk.sorcery.Grades.killXp(xp)));
            chance = -1;
        }
        if (chance >= 0) {
            // curses: chance set above
        } else if (type == EntityType.WITHER || type == EntityType.ENDER_DRAGON) chance = 1f;
        else if (type == EntityType.WARDEN) chance = 0.75f;
        else if (type == EntityType.ELDER_GUARDIAN) chance = 0.5f;
        else chance = Math.min(0.05f, 0.005f + victim.getMaxHealth() * 0.0005f);

        if (p.getRandom().nextFloat() < chance * com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.FINGER_KILL_RATE, 0.1)) {   // JJK Additions
            // The dragon dies mid-air over the void, so drop its finger at the player instead.
            Entity at = type == EntityType.ENDER_DRAGON ? p : victim;
            victim.level().addFreshEntity(new ItemEntity(victim.level(), at.getX(), at.getY() + 0.5, at.getZ(),
                    new ItemStack(ModItems.SUKUNA_FINGER.get())));
            p.displayClientMessage(Component.literal("You sense a cursed object...").withStyle(ChatFormatting.DARK_RED), true);
        }
        Sorcery.sync(p);
    }

    /** JJK Additions: everyone else who really fought the curse (the boss-reward share of its health, mostly with jujutsu) gets its full XP too. */
    static void shareXp(CurseEntity victim, ServerPlayer killer) {
        if (!(victim.level() instanceof net.minecraft.server.level.ServerLevel sl)) return;
        int gained = com.jacob.jjk.sorcery.JjkDamage.scaled(victim, com.jacob.jjk.world.Respawns.xp(victim, com.jacob.jjk.sorcery.Grades.killXp(victim.killXp())));
        for (var e : com.jacob.jjk.sorcery.JjkDamage.dealt(victim).entrySet()) {
            if (e.getValue() < victim.getMaxHealth() * com.jacob.jjk.curse.BossRewards.SHARE) continue;
            ServerPlayer p = sl.getServer().getPlayerList().getPlayer(e.getKey());
            if (p == null) p = com.jacob.jjk.curse.BossRewards.testPlayers.apply(e.getKey());
            if (p == null || p == killer || !com.jacob.jjk.sorcery.JjkDamage.earned(victim, p)) continue;
            Sorcery.addXp(p, Sorcery.data(p), gained);
            p.displayClientMessage(Component.literal("Helped exorcise " + victim.curseType().displayName + "  +" + gained + " XP").withStyle(ChatFormatting.AQUA), true);
            Sorcery.sync(p);
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        JJKCommands.register(event.getDispatcher());
    }

    private ServerEvents() {}
}
