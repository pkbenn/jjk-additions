package com.jacob.jjk.tool;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseTasks;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.innate.Aim;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Restriction;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The fourth batch, all from the series: Higuruma's Executioner's Sword, Yuta's ring, Kamo's bow, Mai's revolver,
 * Miwa's and Kusakabe's katanas, Todo's vibraslap, a Death Painting womb, one of Yaga's cursed corpses and one of
 * Geto's cursed spirit orbs. Items and their server logic live together here.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class BatchFour {

    // ================================================================ shared helpers

    static void sound(Entity at, SoundEvent s, float vol, float pitch) {
        at.level().playSound(null, at.getX(), at.getY() + at.getBbHeight() * 0.6, at.getZ(), s, SoundSource.PLAYERS, vol, pitch);
    }

    /** Ability damage: counts as cursed energy, and grows with the wielder's grade like a technique. */
    static boolean hurt(ServerPlayer p, LivingEntity e, float dmg) {
        ToolEvents.abilityHit = true;
        e.invulnerableTime = 0;
        boolean ok = e.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), dmg * Grades.power(Sorcery.data(p).grade()));
        ToolEvents.abilityHit = false;
        return ok;
    }

    static boolean foe(Player p, Entity e) {
        if (!(e instanceof LivingEntity le) || e == p || !le.isAlive() || e.isSpectator()) return false;
        if (e instanceof CurseEntity c && c.isServant()) return false;
        if (e instanceof com.jacob.jjk.puppet.PuppetEntity pu && pu.owner() == p) return false;
        return !(e instanceof net.minecraft.world.entity.TamableAnimal t && t.isOwnedBy(p));
    }

    /** Spends cursed energy for an item; false (with a message) if there isn't enough, or none at all. */
    static boolean spend(ServerPlayer p, float cost, String what) {
        SorcererData d = Sorcery.data(p);
        if (d.restriction == Restriction.PHYSICAL) {
            Sorcery.bar(p, what + " needs cursed energy. Your body has none.", ChatFormatting.GRAY);
            return false;
        }
        float c = cost * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
        if (d.energy < c) {
            Sorcery.bar(p, "Not enough cursed energy (" + Math.round(c) + ")", ChatFormatting.BLUE);
            return false;
        }
        d.energy -= c;
        Sorcery.sync(p);
        return true;
    }

    static CompoundTag tag(ItemStack s) {
        CustomData c = s.get(DataComponents.CUSTOM_DATA);
        return c == null ? new CompoundTag() : c.copyTag();
    }

    static void setTag(ItemStack s, CompoundTag t) {
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    /** A plain (non-weapon) cursed item: unstackable unless told otherwise, with the usual grade line in its tooltip. */
    public static class CursedItem extends Item {
        final String grade;
        final List<String> lines;

        public CursedItem(Properties p, String grade, String... lines) {
            super(p);
            this.grade = grade;
            this.lines = List.of(lines);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.literal(grade + " Cursed Object").withStyle(ChatFormatting.DARK_PURPLE));
            for (String l : lines) tooltip.add(Component.literal(l).withStyle(ChatFormatting.GRAY));
        }
    }

    // ================================================================ Executioner's Sword (Higuruma)

    public static final int CONFISCATE_TICKS = 200, CONFISCATE_CD = 600;
    public static final double CONFISCATE_RANGE = 14;
    /** Who is confiscated, and until when (game time). */
    static final Map<UUID, Long> CONFISCATED = new HashMap<>();

    public static boolean confiscated(Entity e) {
        Long until = CONFISCATED.get(e.getUUID());
        return until != null && until > e.level().getGameTime();
    }

    public static int confiscatedFor(Entity e) {
        Long until = CONFISCATED.get(e.getUUID());
        return until == null ? 0 : (int) Math.max(0, until - e.level().getGameTime());
    }

    public static class ExecutionerSword extends CursedToolItem {
        public ExecutionerSword(Properties p) {
            super(p, 15, 0.8, "Special Grade", "Right-click: Confiscation. The target's cursed", "technique is taken for 10 seconds.",
                    "Against the confiscated, every cut is", "a death sentence: double damage.");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
            if (player instanceof ServerPlayer sp) {
                LivingEntity t = Aim.entity(sp, CONFISCATE_RANGE, 1.0, LivingEntity.class, e -> foe(sp, e));
                if (t == null) {
                    Sorcery.bar(sp, "No one to sentence.", ChatFormatting.GRAY);
                    return InteractionResultHolder.fail(stack);
                }
                confiscate(sp, t);
                sp.getCooldowns().addCooldown(this, CONFISCATE_CD);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    public static void confiscate(ServerPlayer p, LivingEntity t) {
        ServerLevel sl = p.serverLevel();
        CONFISCATED.put(t.getUUID(), sl.getGameTime() + CONFISCATE_TICKS);
        if (t instanceof CurseEntity c) c.seal(CONFISCATE_TICKS);
        if (t instanceof ServerPlayer tp) {
            SorcererData d = Sorcery.data(tp);
            if (d.qteTechnique >= 0) {
                var tech = com.jacob.jjk.sorcery.Technique.byId(d.qteTechnique);
                if (tech != null) com.jacob.jjk.sorcery.Qte.fizzle(tp, d, tech);
            }
            if (com.jacob.jjk.sorcery.Rct.active(tp)) com.jacob.jjk.sorcery.Rct.stop(tp, null);
            Sorcery.bar(tp, "GUILTY. Your cursed technique has been confiscated.", ChatFormatting.DARK_RED);
        }
        Fx.on(p, FxType.CAST_ANIM, AnimIds.JUDGEMENT);
        Fx.on(t, FxType.CONFISCATE, CONFISCATE_TICKS);
        sound(t, ModSounds.CONFISCATE.get(), 1.6f, 1f);
    }

    // ================================================================ Rika's Ring (Yuta)

    public static final int RIKA_COST = 50, RIKA_CD = 500, RIKA_WINDUP = 10;
    public static final double RIKA_RANGE = 22;

    public static class RikaRing extends CursedItem {
        public RikaRing(Properties p) {
            super(p.stacksTo(1), "Special Grade", "Right-click: Rika answers. Her arm tears out", "of the air and crushes your target.",
                    "Costs 50 cursed energy.");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                LivingEntity t = Aim.entity(sp, RIKA_RANGE, 1.5, LivingEntity.class, e -> foe(sp, e));
                if (t == null) {
                    Sorcery.bar(sp, "Rika finds nothing to hold.", ChatFormatting.GRAY);
                    return InteractionResultHolder.fail(stack);
                }
                if (!spend(sp, RIKA_COST, "Rika")) return InteractionResultHolder.fail(stack);
                rikaArm(sp, t);
                sp.getCooldowns().addCooldown(this, RIKA_CD);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public boolean isFoil(ItemStack stack) {
            return true;
        }
    }

    public static void rikaArm(ServerPlayer p, LivingEntity t) {
        ServerLevel sl = p.serverLevel();
        Fx.on(p, FxType.CAST_ANIM, AnimIds.RING_RAISE);
        // the rift opens high in the air between the wielder and the target, off to one side, and the arm comes down out of it
        Vec3 flat = t.position().subtract(p.position()).multiply(1, 0, 1);
        Vec3 side = flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-flat.z, 0, flat.x).normalize();
        Vec3 rift = p.position().add(flat.scale(0.6)).add(side.scale(2.2)).add(0, 4.5 + t.getBbHeight() * 0.5, 0);
        Fx.onDir(t, FxType.RIKA_ARM, rift.subtract(t.position()), RIKA_WINDUP);
        sound(p, ModSounds.RIKA_ARM.get(), 1.8f, 1f);
        CurseTasks.later(sl, RIKA_WINDUP, () -> {
            if (!t.isAlive() || !p.isAlive() || t.level() != sl) return;
            if (hurt(p, t, 18)) {
                Vec3 push = t.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                t.push(push.x * 1.4, 0.5, push.z * 1.4);
                t.hurtMarked = true;
            }
            com.jacob.jjk.world.Terrain.crater(sl, t.position(), 1.6, 0.8, p, com.jacob.jjk.world.Terrain.SOFT);
            sl.playSound(null, t.getX(), t.getY(), t.getZ(), ModSounds.IMPACT_HEAVY.get(), SoundSource.PLAYERS, 1.6f, 0.9f);
        });
    }

    // ================================================================ Kamo's Bow (Noritoshi Kamo)

    public static final int ARROW_DAMAGE = 6;
    public static final double ARROW_RANGE = 40;

    public static class KamoBow extends ChargedToolItem {
        public KamoBow(Properties p) {
            super(p, 4, 1.6, "Grade 1", "Hold to draw, release to loose arrows of blood", "that bend toward your target (1-3 by draw).",
                    "Each arrow costs a little blood. Blood", "Manipulation users bleed nothing, and loose one more.");
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.BOW;
        }

        @Override
        protected void onRelease(Player p, int held) {
            if (p instanceof ServerPlayer sp && held >= 4) {
                int n = held >= 20 ? 3 : held >= 10 ? 2 : 1;
                if (bloodArrows(sp, n) > 0) sp.getCooldowns().addCooldown(this, 12);
            }
        }
    }

    /** Returns how many arrows were loosed. */
    public static int bloodArrows(ServerPlayer p, int n) {
        ServerLevel sl = p.serverLevel();
        SorcererData d = Sorcery.data(p);
        boolean blood = d.innate == com.jacob.jjk.sorcery.Innate.BLOOD_MANIPULATION && d.restriction != Restriction.PHYSICAL;
        if (blood) n++;
        else {
            float hp = p.getHealth();
            int afford = (int) Math.max(0, Math.min(n, (hp - 2) / 1.5f));
            if (afford <= 0) {
                Sorcery.bar(p, "You have no blood to spare.", ChatFormatting.DARK_RED);
                return 0;
            }
            n = afford;
            p.setHealth(hp - 1.5f * n);
        }
        LivingEntity t = Aim.entity(p, ARROW_RANGE, 2.0, LivingEntity.class, e -> foe(p, e));
        Vec3 from = p.getEyePosition().add(p.getLookAngle().scale(0.6)).add(0, -0.15, 0);
        Vec3 aimAt;
        if (t != null) aimAt = t.getBoundingBox().getCenter();
        else {
            var bh = sl.clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(ARROW_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            aimAt = bh.getType() == HitResult.Type.MISS ? p.getEyePosition().add(p.getLookAngle().scale(ARROW_RANGE)) : bh.getLocation();
        }
        int travel = (int) Math.max(4, from.distanceTo(aimAt) / 2.2);
        for (int i = 0; i < n; i++) {
            int due = travel + i * 2;
            Fx.at(sl, FxType.BLOOD_ARROW, from, new Vec3(t == null ? -1 : t.getId(), due, i), (float) i);
            Vec3 fixed = aimAt;
            CurseTasks.later(sl, due, () -> {
                Vec3 c = t != null && t.isAlive() ? t.getBoundingBox().getCenter() : fixed;
                if (t != null && t.isAlive() && t.level() == sl) {
                    hurt(p, t, ARROW_DAMAGE);
                } else {
                    for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(1.2), e -> foe(p, e))) hurt(p, e, ARROW_DAMAGE);
                }
                sl.playSound(null, c.x, c.y, c.z, ModSounds.BLOOD_ARROW_HIT.get(), SoundSource.PLAYERS, 1f, 0.9f + sl.random.nextFloat() * 0.2f);
            });
        }
        sound(p, ModSounds.BLOOD_ARROW.get(), 1.2f, 1f);
        return n;
    }

    // ================================================================ Mai's Revolver (Mai Zenin)

    public static final int CHAMBERS = 6, CONSTRUCT_COST = 30, SHOT_DAMAGE = 5, CONSTRUCT_DAMAGE = 22, RELOAD_TICKS = 24;
    public static final double SHOT_RANGE = 48;

    public static class MaiRevolver extends CursedItem {
        public MaiRevolver(Properties p) {
            super(p.stacksTo(1), "Grade 2", "Right-click: fire. Six chambers; the sixth round", "is Construction: a bullet made of cursed energy",
                    "that punches through everything in line (30 CE).", "Sneak + right-click: reload.");
        }

        public static int loaded(ItemStack s) {
            CompoundTag t = tag(s);
            return t.contains("rounds") ? t.getInt("rounds") : CHAMBERS;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                int rounds = loaded(stack);
                if (sp.isShiftKeyDown() || rounds <= 0) {
                    if (rounds >= CHAMBERS) return InteractionResultHolder.pass(stack);
                    reload(sp, stack, this);
                    return InteractionResultHolder.consume(stack);
                }
                fire(sp, stack, rounds);
                sp.getCooldowns().addCooldown(this, rounds - 1 == 0 ? 10 : 6);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, ctx, tooltip, flag);
            tooltip.add(Component.literal("Loaded: " + loaded(stack) + "/" + CHAMBERS).withStyle(ChatFormatting.GOLD));
        }
    }

    static void reload(ServerPlayer p, ItemStack stack, Item item) {
        p.getCooldowns().addCooldown(item, RELOAD_TICKS);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.REVOLVER_RELOAD);
        sound(p, ModSounds.REVOLVER_RELOAD.get(), 1f, 1f);
        CompoundTag t = tag(stack);
        t.putInt("rounds", CHAMBERS);
        setTag(stack, t);
    }

    /** Fires the next round. The sixth (last) round is Construction if there's the energy for it. */
    public static void fire(ServerPlayer p, ItemStack stack, int rounds) {
        ServerLevel sl = p.serverLevel();
        boolean construct = rounds == 1 && Sorcery.data(p).restriction != Restriction.PHYSICAL && Sorcery.data(p).energy >= CONSTRUCT_COST
                && spend(p, CONSTRUCT_COST, "Construction");
        CompoundTag t = tag(stack);
        t.putInt("rounds", rounds - 1);
        setTag(stack, t);
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        var bh = sl.clip(new ClipContext(eye, eye.add(look.scale(SHOT_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double len = bh.getType() == HitResult.Type.MISS ? SHOT_RANGE : bh.getLocation().distanceTo(eye);
        Vec3 end = eye.add(look.scale(len));
        List<LivingEntity> hits = new ArrayList<>();
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.0), e -> foe(p, e))) {
            var h = e.getBoundingBox().inflate(construct ? 0.35 : 0.15).clip(eye, end);
            if (h.isPresent()) hits.add(e);
        }
        hits.sort((a, b) -> Double.compare(a.distanceToSqr(p), b.distanceToSqr(p)));
        if (!construct && !hits.isEmpty()) {   // a plain round stops in the first body
            LivingEntity first = hits.get(0);
            end = eye.add(look.scale(Math.min(len, first.distanceTo(p) + 0.3)));
            hits = List.of(first);
        }
        for (LivingEntity e : hits) {
            if (construct) hurt(p, e, CONSTRUCT_DAMAGE);
            else {   // an ordinary bullet: the gun's damage, not grown by grade (but the tool still carries cursed energy)
                ToolEvents.abilityHit = true;
                e.invulnerableTime = 0;
                e.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), SHOT_DAMAGE);
                ToolEvents.abilityHit = false;
            }
        }
        Fx.on(p, FxType.CAST_ANIM, AnimIds.REVOLVER_FIRE);
        Fx.onDir(p, FxType.REVOLVER_SHOT, end.subtract(eye), construct ? 1 : 0);
        sound(p, construct ? ModSounds.REVOLVER_CONSTRUCT.get() : ModSounds.REVOLVER_SHOT.get(), construct ? 2.2f : 1.8f, 0.95f + p.getRandom().nextFloat() * 0.1f);
        if (construct) Sorcery.bar(p, "Construction.", ChatFormatting.GOLD);
        else if (rounds - 1 == 1) Sorcery.bar(p, "One round left: the next is Construction.", ChatFormatting.YELLOW);
    }

    // ================================================================ Miwa's Katana: Simple Domain

    public static final double MIWA_RADIUS = 2.8;
    public static final int MIWA_PARRIES = 3, MIWA_MAX_HOLD = 120, MIWA_CD = 120;

    /** Who is holding a stance, which, how many parries are left, and when it began. */
    record Stance(int kind, int left, long since, Player holder) {}

    static final Map<UUID, Stance> STANCES = new HashMap<>();
    static final int MIWA = 0, KUSAKABE = 1;

    public static boolean inStance(Player p, int kind) {
        Stance s = STANCES.get(p.getUUID());
        return s != null && s.kind == kind && p.isUsingItem();
    }

    public static class MiwaKatana extends ChargedToolItem {
        public MiwaKatana(Properties p) {
            super(p, 8, 1.8, "Grade 3", "Hold right-click: Simple Domain. Anything that", "strikes at you from inside the circle is parried",
                    "and cut (3 parries). Arrows and other", "projectiles that enter it are cut down.");
        }

        @Override
        protected void onStart(Player p) {
            STANCES.put(p.getUUID(), new Stance(MIWA, MIWA_PARRIES, p.level().getGameTime(), p));
            Fx.on(p, FxType.CAST_ANIM, AnimIds.SIMPLE_DOMAIN);
            Fx.on(p, FxType.STANCE_CIRCLE, MIWA_MAX_HOLD + MIWA * 1000);
            sound(p, ModSounds.QUICKDRAW_READY.get(), 1f, 1.15f);
        }

        @Override
        protected void onRelease(Player p, int held) {
            endStance(p);
            p.getCooldowns().addCooldown(this, held < 10 ? 20 : MIWA_CD);
        }

        @Override
        public void onUseTick(Level level, LivingEntity e, ItemStack stack, int left) {
            if (!level.isClientSide && e instanceof Player p && getUseDuration(stack, e) - left >= MIWA_MAX_HOLD) p.releaseUsingItem();
        }
    }

    static void endStance(Player p) {
        if (STANCES.remove(p.getUUID()) != null) {
            Fx.on(p, FxType.CAST_ANIM, -1);
            Fx.on(p, FxType.STANCE_CIRCLE, -1);
        }
    }

    // ================================================================ Kusakabe's Katana: Batto

    public static final double BATTO_RADIUS = 4.5;
    public static final int BATTO_DAMAGE = 24, BATTO_MAX_HOLD = 200, BATTO_CD = 160;

    public static class KusakabeKatana extends ChargedToolItem {
        public KusakabeKatana(Properties p) {
            super(p, 11, 1.6, "Grade 1", "Hold right-click: New Shadow Style, Batto.", "The first enemy to step inside the circle",
                    "is cut down with a quick-draw before it can", "strike. The stance ends with the cut.");
        }

        @Override
        protected void onStart(Player p) {
            STANCES.put(p.getUUID(), new Stance(KUSAKABE, 1, p.level().getGameTime(), p));
            Fx.on(p, FxType.CAST_ANIM, AnimIds.QUICKDRAW_STANCE);
            Fx.on(p, FxType.STANCE_CIRCLE, BATTO_MAX_HOLD + KUSAKABE * 1000);
            sound(p, ModSounds.QUICKDRAW_READY.get(), 1f, 0.85f);
        }

        @Override
        protected void onRelease(Player p, int held) {
            endStance(p);
            p.getCooldowns().addCooldown(this, 30);
        }

        @Override
        public void onUseTick(Level level, LivingEntity e, ItemStack stack, int left) {
            if (!level.isClientSide && e instanceof Player p && getUseDuration(stack, e) - left >= BATTO_MAX_HOLD) p.releaseUsingItem();
        }
    }

    /** Kusakabe's stance: anything hostile that steps into the circle is cut at once. */
    static void battoTick(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        AABB box = p.getBoundingBox().inflate(BATTO_RADIUS, 1.5, BATTO_RADIUS);
        LivingEntity best = null;
        double bd = BATTO_RADIUS * BATTO_RADIUS;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box, e -> foe(p, e) && !com.jacob.jjk.curse.CursedMob.hidden(e, Sorcery.data(p).sixEyes) && (e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof Player || e instanceof CurseEntity))) {
            double dd = e.distanceToSqr(p);
            if (dd < bd) {
                bd = dd;
                best = e;
            }
        }
        if (best == null) return;
        batto(p, best);
    }

    public static void batto(ServerPlayer p, LivingEntity t) {
        Vec3 start = p.position();
        Vec3 dir = t.position().subtract(start).multiply(1, 0, 1);
        dir = dir.lengthSqr() < 1e-4 ? p.getLookAngle() : dir.normalize();
        hurt(p, t, BATTO_DAMAGE);
        com.jacob.jjk.sorcery.Stun.apply(t, 10, p);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.QUICKDRAW_CUT);
        Fx.onDir(p, FxType.QUICKDRAW, dir, (float) (Math.sqrt(t.distanceToSqr(p)) + 100));
        Fx.at(p.serverLevel(), FxType.TOOL_SLASH, ToolEvents.center(t), dir, 0);
        sound(t, ModSounds.QUICKDRAW_CUT.get(), 1.6f, 0.9f);
        STANCES.remove(p.getUUID());
        Fx.on(p, FxType.STANCE_CIRCLE, -1);
        p.stopUsingItem();
        p.getCooldowns().addCooldown(ModItems.KUSAKABE_KATANA.get(), BATTO_CD);
    }

    // ================================================================ Todo's Vibraslap

    public static class Vibraslap extends CursedItem {
        public Vibraslap(Properties p) {
            super(p.stacksTo(1), "Grade 2", "Right-click: strike it. Boogie Woogie: trade places", "with whatever you're looking at.",
                    "Sneak + right-click: a feint. The rattle and", "no swap; enemies near you hesitate.");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                SorcererData d = Sorcery.data(sp);
                if (sp.isShiftKeyDown()) {
                    feint(sp);
                    sp.getCooldowns().addCooldown(this, 10);
                } else {
                    Entity t = Aim.entity(sp, com.jacob.jjk.innate.BoogieWoogie.RANGE, 1.0, Entity.class, com.jacob.jjk.innate.BoogieWoogie::swappable);
                    if (t == null) {
                        feint(sp);
                        sp.getCooldowns().addCooldown(this, 10);
                    } else if (d.restriction == Restriction.PHYSICAL) {
                        Sorcery.bar(sp, "The rattle sounds, but nothing answers: Boogie Woogie needs cursed energy.", ChatFormatting.GRAY);
                        feint(sp);
                    } else if (com.jacob.jjk.innate.BoogieWoogie.swap(sp, d, sp, t, -1)) {
                        rattle(sp);
                        sp.getCooldowns().addCooldown(this, 30);
                        Sorcery.sync(sp);
                    }
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    static void rattle(ServerPlayer p) {
        Fx.on(p, FxType.VIBRASLAP);
        sound(p, ModSounds.VIBRASLAP.get(), 1.6f, 0.95f + p.getRandom().nextFloat() * 0.1f);
    }

    /** The sound of a swap, and no swap: everything hostile nearby flinches, expecting to be moved. */
    public static int feint(ServerPlayer p) {
        Fx.on(p, FxType.CAST_ANIM, AnimIds.CLAP);
        rattle(p);
        int n = 0;
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(8), m -> foe(p, m))) {
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 3, false, false));
            m.getNavigation().stop();
            n++;
        }
        return n;
    }

    // ================================================================ Death Painting Womb

    public static final int ROT_TICKS = 1200, ROT_DOT_TICKS = 120;
    public static final float WOMB_PRICE = 4;
    static final Map<UUID, Long> ROT_USERS = new HashMap<>();
    /** Rotting targets: id -> {until, stacks, owner}. */
    static final Map<LivingEntity, long[]> ROTTING = new HashMap<>();
    static final Map<LivingEntity, ServerPlayer> ROT_SOURCE = new HashMap<>();

    public static boolean rotActive(Player p) {
        Long until = ROT_USERS.get(p.getUUID());
        return until != null && until > p.level().getGameTime();
    }

    public static class DeathPaintingWomb extends CursedItem {
        public DeathPaintingWomb(Properties p) {
            super(p.stacksTo(4), "Special Grade", "One of the nine Death Painting Wombs.", "Consume it: for a minute your blows carry Rot,",
                    "decay that eats at whatever you strike.", "It costs you 2 hearts, and your stomach.");
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity entity) {
            return 32;
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.NONE;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            if (player instanceof ServerPlayer sp) {
                Fx.on(sp, FxType.CAST_ANIM, AnimIds.FINGER_EAT);
                sound(sp, ModSounds.FINGER_EAT.get(), 0.9f, 1.25f);
            }
            return InteractionResultHolder.consume(player.getItemInHand(hand));
        }

        @Override
        public void releaseUsing(ItemStack stack, Level level, LivingEntity e, int left) {
            if (!level.isClientSide && e instanceof Player p) Fx.on(p, FxType.CAST_ANIM, -1);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
            if (!level.isClientSide && e instanceof ServerPlayer p) {
                consumeWomb(p);
                if (!p.getAbilities().instabuild) stack.shrink(1);
            }
            return stack;
        }
    }

    public static void consumeWomb(ServerPlayer p) {
        p.setHealth(Math.max(1, p.getHealth() - WOMB_PRICE));
        p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0, false, true));
        ROT_USERS.put(p.getUUID(), p.level().getGameTime() + ROT_TICKS);
        Fx.on(p, FxType.ROT_AURA, ROT_TICKS);
        sound(p, ModSounds.ROT.get(), 1.4f, 0.8f);
        Sorcery.bar(p, "Rot Technique. Your blows decay what they touch.", ChatFormatting.DARK_GREEN);
    }

    static void rot(ServerPlayer p, LivingEntity t) {
        long[] r = ROTTING.get(t);
        long now = t.level().getGameTime();
        int stacks = r == null || r[0] < now ? 1 : (int) Math.min(3, r[1] + 1);
        ROTTING.put(t, new long[]{now + ROT_DOT_TICKS, stacks});
        ROT_SOURCE.put(t, p);
        Fx.on(t, FxType.ROT, stacks);
    }

    // ================================================================ Yaga's Cursed Corpse

    public static final int CORPSE_TICKS = 800, CORPSE_CD = 1200;

    public static class CursedCorpse extends CursedItem {
        public CursedCorpse(Properties p) {
            super(p.stacksTo(1), "Grade 2", "One of Yaga's cursed corpses, stitched and stuffed.", "Right-click: wake it. It fights beside you",
                    "for 40 seconds, then falls still.");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                if (wakeCorpse(sp) == null) return InteractionResultHolder.fail(stack);
                sp.getCooldowns().addCooldown(this, CORPSE_CD);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    public static com.jacob.jjk.puppet.PuppetEntity wakeCorpse(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        var e = (com.jacob.jjk.puppet.PuppetEntity) com.jacob.jjk.registry.ModEntities.PUPPET.get().create(sl);
        if (e == null) return null;
        Vec3 at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.8));
        e.moveTo(at.x, p.getY(), at.z, p.getYRot(), 0);
        if (!sl.noCollision(e)) e.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        e.finalizeSpawn(sl, sl.getCurrentDifficultyAt(e.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        e.bind(p, Sorcery.data(p).grade());
        e.makeCorpse();
        com.jacob.jjk.innate.PuppetManipulation.out(p).add(e);
        sl.addFreshEntity(e);
        Fx.at(sl, FxType.PUPPET_DEPLOY, e.position(), Vec3.ZERO, 1);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.SPIRIT_RELEASE);
        sound(e, ModSounds.PUPPET_DEPLOY.get(), 1.2f, 0.9f);
        CurseTasks.later(sl, CORPSE_TICKS, () -> {
            if (e.isAlive()) e.recall();
        });
        return e;
    }

    // ================================================================ Cursed Spirit Orb (Geto)

    public static final double ORB_RANGE = 5;
    public static final float ORB_AT = 0.3f;
    public static final int ORB_ALLY_TICKS = 1200;

    public static class SpiritOrb extends CursedItem {
        public SpiritOrb(Properties p) {
            super(p.stacksTo(16), "Grade 2", "Right-click a beaten curse (under 30% health,", "no stronger than you) to roll it into the orb.",
                    "Right-click a full orb: release it to fight", "for you for a minute.");
        }

        public static String held(ItemStack s) {
            CompoundTag t = tag(s);
            return t.contains("curse") ? t.getString("curse") : null;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                boolean ok = held(stack) != null ? releaseOrb(sp, stack) : captureOrb(sp, stack, hand);
                if (!ok) return InteractionResultHolder.fail(stack);
                sp.getCooldowns().addCooldown(this, 20);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public boolean isFoil(ItemStack stack) {
            return held(stack) != null;
        }

        @Override
        public Component getName(ItemStack stack) {
            String c = held(stack);
            CurseType t = c == null ? null : typeOf(c);
            return t == null ? super.getName(stack) : Component.literal("Cursed Spirit Orb (" + t.displayName + ")");
        }
    }

    static CurseType typeOf(String id) {
        return CurseType.byId(id);
    }

    public static String orbProblem(ServerPlayer p, CurseEntity c) {
        CurseType t = c.curseType();
        if (c.isServant()) return "That curse already serves someone";
        if (!t.absorbable) return t.displayName + " won't fit in an orb";
        if (t.grade > Math.max(1, Sorcery.data(p).grade())) return t.displayName + " is too strong to roll up";
        if (c.getHealth() > c.getMaxHealth() * ORB_AT) return "Beat it down first";
        return null;
    }

    public static boolean captureOrb(ServerPlayer p, ItemStack stack, InteractionHand hand) {
        CurseEntity c = Aim.entity(p, ORB_RANGE, 1.0, CurseEntity.class, x -> !x.isServant());
        if (c == null) {
            Sorcery.bar(p, "Hold the orb to a beaten curse.", ChatFormatting.GRAY);
            return false;
        }
        String why = orbProblem(p, c);
        if (why != null) {
            Sorcery.bar(p, why, ChatFormatting.GRAY);
            return false;
        }
        CurseType t = c.curseType();
        Fx.on(p, FxType.CAST_ANIM, AnimIds.SPIRIT_ABSORB);
        Fx.onDir(c, FxType.SPIRIT_ABSORB, p.getEyePosition().subtract(c.position()), 14);
        sound(c, ModSounds.SPIRIT_ABSORB.get(), 1.2f, 1.2f);
        int gained = com.jacob.jjk.sorcery.JjkDamage.scaled(c, com.jacob.jjk.world.Respawns.xp(c, com.jacob.jjk.sorcery.Grades.killXp(t.xp)));   // the same rules as a kill
        c.discard();
        Sorcery.addXp(p, Sorcery.data(p), gained);
        ItemStack full = new ItemStack(stack.getItem());
        CompoundTag tag = new CompoundTag();
        tag.putString("curse", t.id);
        setTag(full, tag);
        if (stack.getCount() == 1) p.setItemInHand(hand, full);
        else {
            stack.shrink(1);
            if (!p.getInventory().add(full)) p.drop(full, false);
        }
        Sorcery.bar(p, "Rolled " + t.displayName + " into the orb.", ChatFormatting.DARK_PURPLE);
        return true;
    }

    public static boolean releaseOrb(ServerPlayer p, ItemStack stack) {
        CurseType t = typeOf(SpiritOrb.held(stack));
        if (t == null || !(p.level() instanceof ServerLevel sl)) return false;
        CurseEntity c = com.jacob.jjk.registry.ModEntities.<CurseEntity>type(t).create(sl);
        if (c == null) return false;
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 at = p.position().add(look.scale(2.0 + t.width * 0.5));
        c.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
        if (!sl.noCollision(c)) c.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        c.yHeadRot = c.yBodyRot = c.getYRot();
        c.finalizeSpawn(sl, sl.getCurrentDifficultyAt(c.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        c.serve(p);
        sl.addFreshEntity(c);
        if (!p.getAbilities().instabuild) stack.shrink(1);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.SPIRIT_RELEASE);
        Fx.at(sl, FxType.SPIRIT_RELEASE, c.position(), look, c.getBbHeight());
        Fx.on(c, FxType.SPIRIT_EMERGE, 14);
        sound(c, ModSounds.SPIRIT_RELEASE.get(), 1.4f, 1.1f);
        CurseTasks.later(sl, ORB_ALLY_TICKS, () -> {
            if (c.isAlive()) {
                Fx.at(sl, FxType.SPIRIT_RELEASE, c.position(), Vec3.ZERO, c.getBbHeight());
                c.discard();
            }
        });
        return true;
    }

    // ================================================================ events

    /** Hits: the death sentence, Rot, and Miwa's parries. */
    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        // Miwa's Simple Domain: anything striking from inside the circle is parried and cut
        if (victim instanceof ServerPlayer holder && inStance(holder, MIWA)) {
            Entity src = event.getSource().getEntity(), direct = event.getSource().getDirectEntity();
            Entity in = direct != null ? direct : src;
            if (in != null && in != holder && in.distanceToSqr(holder) <= (MIWA_RADIUS + 0.8) * (MIWA_RADIUS + 0.8)) {
                event.setCanceled(true);
                parry(holder, in, src instanceof LivingEntity le ? le : null);
                return;
            }
        }
        if (ToolEvents.abilityHit || !(event.getSource().getEntity() instanceof ServerPlayer p) || event.getSource().getDirectEntity() != p) return;
        ItemStack held = p.getMainHandItem();
        if (held.is(ModItems.EXECUTIONER_SWORD.get()) && confiscated(victim)) {
            event.setAmount(event.getAmount() * 2);
            Fx.at(p.serverLevel(), FxType.TOOL_SLASH, ToolEvents.center(victim), victim.position().subtract(p.position()).normalize(), 3);
            sound(victim, ModSounds.CONFISCATE.get(), 0.8f, 1.6f);
        }
        if (rotActive(p)) rot(p, victim);
    }

    static void parry(ServerPlayer holder, Entity in, LivingEntity attacker) {
        Stance s = STANCES.get(holder.getUUID());
        if (s == null) return;
        ServerLevel sl = holder.serverLevel();
        Vec3 c = in.getBoundingBox().getCenter();
        Fx.on(holder, FxType.PARRY, 1);
        Fx.at(sl, FxType.TOOL_SLASH, c, c.subtract(holder.getEyePosition()).normalize(), 0);
        sound(holder, ModSounds.PARRY_GOOD.get(), 1.4f, 1.1f + holder.getRandom().nextFloat() * 0.2f);
        Fx.on(holder, FxType.CAST_ANIM, AnimIds.BLADE + (MIWA_PARRIES - s.left) % 3);
        if (in instanceof Projectile) in.discard();
        if (attacker != null && attacker != holder && attacker.distanceToSqr(holder) <= (MIWA_RADIUS + 1) * (MIWA_RADIUS + 1)) {
            hurt(holder, attacker, 6);
            Vec3 push = attacker.position().subtract(holder.position()).multiply(1, 0, 1).normalize();
            attacker.push(push.x * 0.9, 0.25, push.z * 0.9);
            attacker.hurtMarked = true;
        }
        int left = s.left - 1;
        if (left <= 0) {
            endStance(holder);
            holder.stopUsingItem();
            holder.getCooldowns().addCooldown(ModItems.MIWA_KATANA.get(), MIWA_CD);
        } else STANCES.put(holder.getUUID(), new Stance(MIWA, left, s.since, holder));
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        // stances: drop the ones whose holder let go; Kusakabe's watches its circle
        for (Iterator<Map.Entry<UUID, Stance>> it = STANCES.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            ServerPlayer p = en.getValue().holder() instanceof ServerPlayer sp ? sp : null;
            if (p == null || p.isRemoved() || !p.isAlive() || !p.isUsingItem()) {
                it.remove();
                if (p != null) {
                    Fx.on(p, FxType.CAST_ANIM, -1);
                    Fx.on(p, FxType.STANCE_CIRCLE, -1);
                }
                continue;
            }
            if (en.getValue().kind == MIWA) {   // arrows and the like are cut down as they cross the circle
                for (Projectile pr : p.serverLevel().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(MIWA_RADIUS),
                        pr -> pr.getOwner() != p && pr.distanceToSqr(p) <= MIWA_RADIUS * MIWA_RADIUS)) {
                    parry(p, pr, null);
                    if (!STANCES.containsKey(p.getUUID())) break;
                }
            }
        }
        for (Map.Entry<UUID, Stance> en : new ArrayList<>(STANCES.entrySet())) {
            if (en.getValue().kind != KUSAKABE) continue;
            if (en.getValue().holder() instanceof ServerPlayer p && server.getTickCount() % 2 == 0) battoTick(p);
        }
        // Rot eats at whatever it was put on
        for (Iterator<Map.Entry<LivingEntity, long[]>> it = ROTTING.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            LivingEntity t = en.getKey();
            long now = t.level().getGameTime();
            if (!t.isAlive() || en.getValue()[0] < now) {
                it.remove();
                ROT_SOURCE.remove(t);
                continue;
            }
            if (now % 20 == 0) {
                ServerPlayer src = ROT_SOURCE.get(t);
                float dmg = en.getValue()[1];
                ToolEvents.abilityHit = true;
                t.invulnerableTime = 0;
                t.hurt(src != null ? com.jacob.jjk.sorcery.JjkDamage.tagWeapon(com.jacob.jjk.sorcery.JjkDamage.technique(src, src)) : t.damageSources().wither(), dmg);
                ToolEvents.abilityHit = false;
            }
        }
        long t0 = server.overworld().getGameTime();
        if (t0 % 200 == 0) {
            CONFISCATED.values().removeIf(u -> u < t0 - 20);
            ROT_USERS.values().removeIf(u -> u < t0);
        }
    }

    public static void clear() {
        CONFISCATED.clear();
        STANCES.clear();
        ROT_USERS.clear();
        ROTTING.clear();
        ROT_SOURCE.clear();
    }

    private BatchFour() {}
}
