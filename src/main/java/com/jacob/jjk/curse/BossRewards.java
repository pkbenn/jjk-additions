package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.armor.CursedArmor;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the late-game bosses are worth: the four Disasters, the Finger Bearer, Rika and Ryomen Sukuna.
 *
 * Every player who really fought it (dealt at least 3% of its health, or landed the killing blow) is rewarded, each into
 * their own inventory:
 * - every kill: 2-3 calamity cores, a chance at a Special Grade relic, a chance at a Sukuna finger;
 * - the first time each player beats each boss, on top: that boss's trophy (an item with a power of its own, which
 *   works from anywhere in your inventory) and a permanent boon to max health and cursed energy, plus a guaranteed relic.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class BossRewards {
    /** Boss -> {trophy, max health, max cursed energy, domain mastery} boon on the first kill. */
    record Boon(DeferredItem<Item> trophy, int health, int energy, int mastery) {}

    public static final DeferredItem<Item> CINDER_HEART = trophy("cinder_heart",
            "Carried: the fire can't touch you (permanent Fire Resistance).");
    public static final DeferredItem<Item> GROVE_SEED = trophy("grove_seed",
            "Carried: your wounds slowly close (1 health every 4 seconds).");
    public static final DeferredItem<Item> TIDE_PEARL = trophy("tide_pearl",
            "Carried: in water you breathe, see and swim like the sea's own.");
    public static final DeferredItem<Item> FLESH_EFFIGY = trophy("flesh_effigy",
            "Carried: cursed techniques do 15% less to you.");
    public static final DeferredItem<Item> BEARERS_SHACKLE = trophy("bearers_shackle",
            "Carried: Sukuna is a quarter easier to force back down.");
    public static final DeferredItem<Item> PROMISE_RIBBON = trophy("promise_ribbon",
            "Carried: once every 10 minutes, a blow that would kill you leaves you standing.");
    public static final DeferredItem<Item> SHRINE_FANG = trophy("shrine_fang",
            "Carried: your cursed techniques hit 15% harder.");

    // JJK Additions: Phase 7
    public static final DeferredItem<Item> NINTH_TAIL = trophy("ninth_tail",
            "Carried: one hit in ten strikes an illusion of you instead.");
    public static final DeferredItem<Item> GRAVE_NAIL = trophy("grave_nail",
            "Carried: poison and wither can't take hold of you.");
    public static final DeferredItem<Item> GIANTS_VERTEBRA = trophy("giants_vertebra",
            "Carried: nothing knocks you back.");
    public static final DeferredItem<Item> QUAKE_BARBEL = trophy("quake_barbel",
            "Carried: the ground catches you (no fall damage).");
    // JJK Additions 0.61
    public static final DeferredItem<Item> COCOON_HUSK = trophy("shed_cocoon_husk",
            "Carried: when a hit would leave you nearly dead it closes round you and takes 80% of everything for 3 seconds. Once every 2 minutes.");
    public static final DeferredItem<Item> LIVING_METAL = trophy("sphere_of_living_metal",
            "Carried: every 20 seconds it hardens over you and swallows up to 10 damage of the next hit.");
    public static final DeferredItem<Item> CANNON_CORE = trophy("spent_cannon_core",
            "Carried: your techniques hit 15% harder from more than 12 blocks away.");
    public static final float TAIL_CHANCE = 0.1f;

    static final Map<CurseType, Boon> BOSSES = new EnumMap<>(CurseType.class);

    static {
        BOSSES.put(CurseType.CINDER_DISASTER, new Boon(CINDER_HEART, 2, 10, 0));
        BOSSES.put(CurseType.GROVE_DISASTER, new Boon(GROVE_SEED, 2, 10, 0));
        BOSSES.put(CurseType.TIDE_DISASTER, new Boon(TIDE_PEARL, 2, 10, 0));
        BOSSES.put(CurseType.FLESH_DISASTER, new Boon(FLESH_EFFIGY, 2, 10, 0));
        BOSSES.put(CurseType.FINGER_BEARER, new Boon(BEARERS_SHACKLE, 2, 20, 0));
        BOSSES.put(CurseType.RIKA, new Boon(PROMISE_RIBBON, 2, 20, 20));
        BOSSES.put(CurseType.SUKUNA, new Boon(SHRINE_FANG, 4, 50, 40));
        BOSSES.put(CurseType.NINE_TAILED_COURTESAN, new Boon(NINTH_TAIL, 2, 10, 0));
        BOSSES.put(CurseType.POX_MOTHER, new Boon(GRAVE_NAIL, 2, 10, 0));
        BOSSES.put(CurseType.GASHADOKURO, new Boon(GIANTS_VERTEBRA, 2, 10, 0));
        BOSSES.put(CurseType.QUAKE_CATFISH, new Boon(QUAKE_BARBEL, 2, 10, 0));
        BOSSES.put(CurseType.FRAMEBOUND_HEIR, new Boon(COCOON_HUSK, 2, 10, 10));
        BOSSES.put(CurseType.QUICKSILVER_ALCHEMIST, new Boon(LIVING_METAL, 2, 10, 0));
        BOSSES.put(CurseType.CANNONEER, new Boon(CANNON_CORE, 2, 20, 0));
        BOSSES.put(CurseType.KENJAKU, new Boon(KenjakusChoice.ITEM, 3, 40, 30));   // JJK Additions: second only to Sukuna; his Choice comes with every kill
    }

    /** A fighter has to have dealt this share of the boss's max health (or killed it) to count. */
    public static final float SHARE = 0.03f;
    /** Finger chance (relics: config bossLoot.toolChance; a first kill always gives one). */
    public static final float FINGER_CHANCE = 0.10f;
    public static final int RIBBON_COOLDOWN = 12000;
    public static final float FLESH_CUT = 0.15f, FANG_BOOST = 0.15f;

    static DeferredItem<Item> trophy(String id, String power) {
        return ModItems.ITEMS.register(id, () -> new Trophy(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant(), power));
    }

    /** Touch the class so the trophies are added to the item register before it's sealed. */
    public static void init() {}

    public static boolean isBoss(CurseType t) {
        return BOSSES.containsKey(t);
    }

    public static List<Item> trophies() {
        List<Item> out = new ArrayList<>();
        for (Boon b : BOSSES.values()) out.add(b.trophy().get());
        return out;
    }

    // ---------------------------------------------------------------- boons, read by Sorcery's stats

    public static int bonusHealth(SorcererData d) {
        int n = 0;
        for (var e : BOSSES.entrySet()) if (d.bossesBeaten.contains(e.getKey().id)) n += e.getValue().health();
        return n;
    }

    public static int bonusEnergy(SorcererData d) {
        int n = 0;
        for (var e : BOSSES.entrySet()) if (d.bossesBeaten.contains(e.getKey().id)) n += e.getValue().energy();
        return n;
    }

    // ---------------------------------------------------------------- the reward

    /** Who fought it: everyone who dealt at least SHARE of its health, and the killer. */
    public static List<ServerPlayer> fighters(LivingEntity boss, ServerPlayer killer) {
        List<ServerPlayer> out = new ArrayList<>();
        if (killer != null) out.add(killer);
        if (!(boss.level() instanceof ServerLevel sl)) return out;
        for (Map.Entry<UUID, Float> e : JjkDamage.dealt(boss).entrySet()) {
            if (e.getValue() < boss.getMaxHealth() * SHARE) continue;
            ServerPlayer p = sl.getServer().getPlayerList().getPlayer(e.getKey());
            if (p == null) p = testPlayers.apply(e.getKey());
            if (p != null && !out.contains(p)) out.add(p);
        }
        return out;
    }

    /** Called when a boss dies. killer may be null (it died to something else, or to a fighter's shikigami...). */
    /** The self-test kills bosses in many of its checks; it only wants rewards (items, boons) where it tests them. */
    public static boolean testRewards;
    /** Test hook: the self-test's fake players aren't in the player list. */
    public static java.util.function.Function<UUID, ServerPlayer> testPlayers = id -> null;

    public static void reward(CurseType type, LivingEntity boss, ServerPlayer killer) {
        Boon boon = BOSSES.get(type);
        if (boon == null) return;
        if (boss.level() instanceof ServerLevel bl) com.jacob.jjk.cine.Cinematics.impact(bl, boss.position().add(0, boss.getBbHeight() / 2, 0), 1f);   // the killing blow
        if (com.jacob.jjk.SelfTest.ENABLED && !testRewards) return;
        for (ServerPlayer p : fighters(boss, killer)) give(p, type, boon, com.jacob.jjk.world.Respawns.calledBack(boss));
    }

    /** A rematch never pays back the Calamity Core it cost, and past the first kill it pays less than one found in the world. */
    static void give(ServerPlayer p, CurseType type, Boon boon, boolean rematch) {
        SorcererData d = Sorcery.data(p);
        RandomSource r = p.getRandom();
        boolean first = d.bossesBeaten.add(type.id);
        List<ItemStack> loot = new ArrayList<>();
        if (!rematch) loot.add(new ItemStack(CursedArmor.CORE.get(), 2 + r.nextInt(2)));
        // A rematch you've won before never sends you home empty-handed: a tool or a rare, and now and then both.
        boolean again = rematch && !first, both = again && r.nextFloat() < com.jacob.jjk.config.CurseNumbers.get("bossLoot.rematchBothChance"), toolSide = r.nextBoolean();
        if (again ? both || toolSide : r.nextFloat() < com.jacob.jjk.config.CurseNumbers.get("bossLoot.toolChance")) loot.add(gradedRelic(r));
        if (type != CurseType.SUKUNA && type != CurseType.FINGER_BEARER && r.nextFloat() < FINGER_CHANCE * com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.FINGER_KILL_RATE, 0.1))   // (those two drop fingers of their own)
            loot.add(new ItemStack(ModItems.SUKUNA_FINGER.get()));
        if (again ? both || !toolSide : r.nextFloat() < com.jacob.jjk.config.CurseNumbers.get("bossLoot.rareChance")) loot.add(rare("bossRare", r));
        if (r.nextDouble() < com.jacob.jjk.config.CurseNumbers.get("bossLoot.rebirthSealChance")) loot.add(new ItemStack(ModItems.REBIRTH_SEAL.get()));
        if (type == CurseType.KENJAKU) loot.add(KenjakusChoice.forPlayer(p));   // JJK Additions: a new three every kill
        if (first) {
            if (type != CurseType.KENJAKU) loot.add(new ItemStack(boon.trophy().get()));
            if (boon.mastery() > 0) com.jacob.jjk.domain.DomainMastery.gain(p, boon.mastery());
            Sorcery.applyAttributes(p, d);
            Sorcery.title(p, Component.literal(type.displayName + " exorcised").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal(String.format("+%d max health, +%d max cursed energy%s", boon.health(), boon.energy(),
                            boon.mastery() > 0 ? ", +" + boon.mastery() + " domain mastery" : "")).withStyle(ChatFormatting.WHITE));
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        }
        hand(p, loot, (first ? "First exorcism of " : "Exorcised ") + type.displayName, first ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA);
        Sorcery.sync(p);
    }

    /** Puts the loot in their inventory (or at their feet) and says what it was. */
    static void hand(ServerPlayer p, List<ItemStack> loot, String why, ChatFormatting color) {
        loot.removeIf(ItemStack::isEmpty);
        if (loot.isEmpty()) return;
        String got = String.join(", ", loot.stream().map(s -> s.getCount() + "x " + s.getHoverName().getString()).toList());   // (before the inventory takes the stacks)
        for (ItemStack s : loot) if (!p.getInventory().add(s)) p.drop(s, false);
        p.sendSystemMessage(Component.literal(why + ": " + got).withStyle(color));
    }

    static ItemStack gradedRelic(RandomSource r) {
        ItemStack relic = new ItemStack(relic(r));
        com.jacob.jjk.tool.Quality.grade(relic, com.jacob.jjk.config.ServerConfig.grades(com.jacob.jjk.config.ServerConfig.Q_BOSS),
                com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.BOSS_MIN_GRADE, 2), r);
        return relic;
    }

    /** One item from a weighted rare table in the config (its keys are this mod's item ids). */
    public static ItemStack rare(String table, RandomSource r) {
        String id = com.jacob.jjk.config.CurseNumbers.pick(table, r);
        return id == null ? ItemStack.EMPTY : new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(JJKMod.id(id)));
    }

    /** JJK Additions: marks the strongest curse of a site that has no Special Grade. */
    public static final String SITE_HEAD = "jjk_site_head";

    /** What such a curse gives each fighter: a chance of a cursed tool, and of something rare. */
    public static void lower(CurseEntity head, ServerPlayer killer) {
        for (ServerPlayer p : fighters(head, killer)) {
            RandomSource r = p.getRandom();
            List<ItemStack> loot = new ArrayList<>();
            if (r.nextFloat() < com.jacob.jjk.config.CurseNumbers.get("bossLoot.lowerToolChance")) loot.add(gradedRelic(r));
            if (r.nextFloat() < com.jacob.jjk.config.CurseNumbers.get("bossLoot.lowerRareChance")) loot.add(rare("bossRare", r));
            hand(p, loot, "The " + head.curseType().displayName + " was guarding something", ChatFormatting.AQUA);
        }
    }

    /** A Special Grade relic: the curse-carried tools nobody can make. */
    static Item relic(RandomSource r) {
        Item[] relics = {ModItems.PLAYFUL_CLOUD.get(), ModItems.INVERTED_SPEAR.get(), ModItems.KAMUTOKE.get(), ModItems.SPLIT_SOUL_KATANA.get(),
                ModItems.CHAIN.get(), ModItems.EXECUTIONER_SWORD.get(), ModItems.KUSAKABE_KATANA.get(), ModItems.DEATH_PAINTING_WOMB.get()};
        return relics[r.nextInt(relics.length)];
    }

    // ---------------------------------------------------------------- trophy powers

    public static boolean carrying(Player p, DeferredItem<Item> trophy) {
        if (p.getInventory().contains(new ItemStack(trophy.get()))) return true;
        for (ItemStack s : Baubles.worn(p)) if (s.is(trophy.get())) return true;   // or worn in a bauble slot
        return false;
    }

    /** Flesh Effigy (less from techniques) and Shrine Fang (more from yours). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (!JjkDamage.isJjk(event.getSource())) return;
        float amount = event.getAmount();
        if (event.getEntity() instanceof Player v && carrying(v, FLESH_EFFIGY)) amount *= 1 - FLESH_CUT;
        Entity by = event.getSource().getEntity();
        if (JjkDamage.credit(by) instanceof ServerPlayer a && a != event.getEntity() && carrying(a, SHRINE_FANG)) amount *= 1 + FANG_BOOST;
        double far = num("coreRange");   // JJK Additions: Spent Cannon Core
        if (JjkDamage.credit(by) instanceof ServerPlayer a && a != event.getEntity() && a.distanceToSqr(event.getEntity()) > far * far && carrying(a, CANNON_CORE)) amount *= 1 + (float) num("coreBoost");
        if (amount != event.getAmount()) event.setAmount(amount);
    }

    static double num(String key) {
        return com.jacob.jjk.config.CurseNumbers.get("trophies." + key);
    }

    /** JJK Additions: Shed Cocoon Husk and Sphere of Living Metal. Not against the void or /kill. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onShielded(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || event.getNewDamage() <= 0) return;
        event.setNewDamage(shielded(p, event.getNewDamage(), p.server.overworld().getGameTime()));
    }

    /** What is left of a hit after the two of them. */
    public static float shielded(ServerPlayer p, float damage, long now) {
        var d = p.getPersistentData();
        if (carrying(p, LIVING_METAL) && now >= d.getLong("jjk_metal_ready")) {
            d.putLong("jjk_metal_ready", now + Math.round(num("sphereCooldown") * 20));
            damage = Math.max(0, damage - (float) num("sphereSoak"));
            p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.7, 0.4, 0.1);
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.5f, 1.8f);
        }
        if (now >= d.getLong("jjk_husk_until") && now >= d.getLong("jjk_husk_ready") && p.getHealth() - damage < p.getMaxHealth() * num("huskBelow") && carrying(p, COCOON_HUSK)) {
            d.putLong("jjk_husk_until", now + Math.round(num("huskSeconds") * 20));
            d.putLong("jjk_husk_ready", now + Math.round(num("huskCooldown") * 20));
            p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 1, p.getZ(), 80, 0.5, 0.8, 0.5, 0.05);
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TURTLE_EGG_CRACK, SoundSource.PLAYERS, 1.2f, 0.5f);
        }
        return now < d.getLong("jjk_husk_until") ? damage * (1 - (float) num("huskCut")) : damage;
    }

    /** JJK Additions: Ninth Tail. Only hits from something: starving and the void aren't fooled. */
    @SubscribeEvent
    public static void onIllusion(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getSource().getEntity() == null || event.getSource().getEntity() == p || !carrying(p, NINTH_TAIL)
                || p.getRandom().nextFloat() >= TAIL_CHANCE) return;
        event.setCanceled(true);
        p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.CHERRY_LEAVES, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
    }

    /** JJK Additions: Giant's Vertebra. */
    @SubscribeEvent
    public static void onKnockback(net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent event) {
        if (event.getEntity() instanceof Player p && carrying(p, GIANTS_VERTEBRA)) event.setCanceled(true);
    }

    /** JJK Additions: Quake Barbel. */
    @SubscribeEvent
    public static void onFall(net.neoforged.neoforge.event.entity.living.LivingFallEvent event) {
        if (event.getEntity() instanceof Player p && carrying(p, QUAKE_BARBEL)) event.setCanceled(true);
    }

    /** Promise Ribbon: she won't let you die (once every ten minutes). First, so nothing else acts on a death that doesn't happen. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || !carrying(p, PROMISE_RIBBON)) return;
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;   // (the void, /kill)
        long now = p.server.overworld().getGameTime();
        long ready = p.getPersistentData().getLong("jjk_ribbon_ready");
        if (now < ready) return;
        event.setCanceled(true);
        p.getPersistentData().putLong("jjk_ribbon_ready", now + RIBBON_COOLDOWN);
        p.setHealth(p.getMaxHealth() * 0.3f);
        p.removeAllEffects();
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 3));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1f, 1.3f);
        Sorcery.title(p, Component.literal("\"Don't leave me!\"").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC),
                Component.literal("The ribbon holds you here").withStyle(ChatFormatting.GRAY));
    }

    /** The trophies: their carried powers that run every second are here; the rest are in the event handlers above. */
    public static final class Trophy extends Item {
        final String power;

        Trophy(Properties p, String power) {
            super(p);
            this.power = power;
        }

        @Override
        public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level, Entity e, int slot, boolean selected) {
            if (level.isClientSide || !(e instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
            if (stack.is(CINDER_HEART.get())) {
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
            } else if (stack.is(GROVE_SEED.get())) {
                if (p.tickCount % 80 == 0 && p.getHealth() < p.getMaxHealth()) p.heal(1);
            } else if (stack.is(GRAVE_NAIL.get())) {   // JJK Additions
                p.removeEffect(MobEffects.POISON);
                p.removeEffect(MobEffects.WITHER);
            } else if (stack.is(TIDE_PEARL.get())) {
                if (p.isInWater()) {
                    p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
                    p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, true));
                    p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, true));
                }
            }
        }

        @Override
        public boolean isFoil(ItemStack stack) {
            return true;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Boss trophy").withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal(power).withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Works from your inventory or a bauble slot.").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private BossRewards() {}
}
