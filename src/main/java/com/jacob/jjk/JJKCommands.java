package com.jacob.jjk;

import com.jacob.jjk.item.SukunaFingerItem;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.world.phys.Vec3;
import java.util.Arrays;
import java.util.Locale;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /jjk shows your stats. The rest are cheat/testing commands (need cheats or op). */
public final class JJKCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (SelfTest.ENABLED) {
            dispatcher.register(Commands.literal("jjk").then(Commands.literal("selftest").requires(s -> s.hasPermission(4))
                    .executes(ctx -> { SelfTest.start(ctx.getSource().getLevel()); return 1; })));
        }
        dispatcher.register(Commands.literal("jjk")
                .executes(JJKCommands::stats)
                .then(Commands.literal("stats").executes(JJKCommands::stats))
                .then(Commands.literal("respawnboss").requires(s -> s.hasPermission(2)).executes(ctx -> {   // JJK Additions: admin call-back, no cost or checks
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    var t = com.jacob.jjk.world.Respawns.target(p.serverLevel(), p.blockPosition());
                    String why = com.jacob.jjk.world.Respawns.respawn(p.serverLevel(), p, net.minecraft.world.item.ItemStack.EMPTY, t, true);
                    if (why != null) ctx.getSource().sendFailure(net.minecraft.network.chat.Component.literal(why));
                    return why == null ? 1 : 0;
                }))
                .then(Commands.literal("refill").requires(s -> s.hasPermission(2)).executes(ctx -> {   // full CE, every cooldown reset
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    SorcererData d = Sorcery.data(p);
                    d.energy = d.maxEnergy();
                    java.util.Arrays.fill(d.cooldowns, 0);
                    java.util.Arrays.fill(d.innateCd, 0);
                    Sorcery.sync(p);
                    return 1;
                }))
                .then(Commands.literal("addxp").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            Sorcery.addXp(p, Sorcery.data(p), IntegerArgumentType.getInteger(ctx, "amount"));
                            Sorcery.sync(p);
                            return 1;
                        })))
                .then(Commands.literal("mastery").requires(s -> s.hasPermission(2))   // domain mastery points (0-400)
                        .then(Commands.argument("points", IntegerArgumentType.integer(0, com.jacob.jjk.domain.DomainMastery.THRESHOLDS[com.jacob.jjk.domain.DomainMastery.PERFECTED])).executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            Sorcery.data(p).domainMastery = IntegerArgumentType.getInteger(ctx, "points");
                            Sorcery.sync(p);
                            int lvl = com.jacob.jjk.domain.DomainMastery.level(Sorcery.data(p));
                            ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("Domain mastery: " + com.jacob.jjk.domain.DomainMastery.NAMES[lvl]), false);
                            return 1;
                        })))
                .then(Commands.literal("fingers").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("count", IntegerArgumentType.integer(0, SukunaFingerItem.MAX_FINGERS)).executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            SorcererData d = Sorcery.data(p);
                            d.fingers = IntegerArgumentType.getInteger(ctx, "count");
                            Sorcery.applyAttributes(p, d);
                            Sorcery.sync(p);
                            return 1;
                        })))
                .then(Commands.literal("sixeyes").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    SorcererData d = Sorcery.data(p);
                    if (d.sixEyes) {
                        d.sixEyes = false;
                        p.sendSystemMessage(Component.literal("Six Eyes removed."));
                    } else {
                        Sorcery.awakenSixEyes(p, d);
                    }
                    Sorcery.sync(p);
                    return 1;
                }))
                .then(Commands.literal("fx").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("effect", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(FxType.values()).map(t -> t.name().toLowerCase(Locale.ROOT)), b))
                                .executes(ctx -> {
                                    // Preview any effect 5 blocks in front of you (no damage).
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    FxType type = FxType.valueOf(StringArgumentType.getString(ctx, "effect").toUpperCase(Locale.ROOT));
                                    Vec3 look = Vec3.directionFromRotation(ctx.getSource().getRotation());
                                    Vec3 at = p.getEyePosition().add(look.scale(5));
                                    switch (type) {
                                        case BLUE -> Fx.at(p.serverLevel(), type, at, look, 60);
                                        case RED -> Fx.at(p.serverLevel(), type, p.getEyePosition().add(0, -0.15, 0), look, 14);
                                        case PURPLE_FIRE -> Fx.at(p.serverLevel(), type, p.getEyePosition().add(look.scale(3.5)), look, 0);
                                        case DISMANTLE -> Fx.at(p.serverLevel(), type, at, look, 1.8f);
                                        case RATIO_HIT, NULLIFY -> Fx.at(p.serverLevel(), type, at, look, 2);
                                        case TOOL_SLASH -> Fx.at(p.serverLevel(), type, at, look, 1);
                                        case FIST_AURA, PURPLE_WINDUP, TAKEOVER_START, TAKEOVER_AURA, FINGER_EAT, GRADE_UP, SIX_EYES ->
                                                Fx.on(p, type, type == FxType.PURPLE_WINDUP ? 20 : 0);
                                        case IMPACT_FRAME -> com.jacob.jjk.cine.Cinematics.impact(p.serverLevel(), at, 1f);
                                        default -> Fx.at(p.serverLevel(), type, at, look, 0);
                                    }
                                    return 1;
                                })))
                .then(Commands.literal("restriction").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("kind", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[]{"none", "physical", "cursed"}, b))
                                .executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    SorcererData d = Sorcery.data(p);
                                    var r = switch (StringArgumentType.getString(ctx, "kind").toLowerCase(Locale.ROOT)) {
                                        case "physical" -> com.jacob.jjk.sorcery.Restriction.PHYSICAL;
                                        case "cursed" -> com.jacob.jjk.sorcery.Restriction.CURSED;
                                        default -> com.jacob.jjk.sorcery.Restriction.NONE;
                                    };
                                    com.jacob.jjk.sorcery.HeavenlyBody.grant(p, d, r);
                                    if (r == com.jacob.jjk.sorcery.Restriction.NONE) p.sendSystemMessage(Component.literal("Heavenly Restriction removed."));
                                    Sorcery.sync(p);
                                    return 1;
                                })))
                .then(Commands.literal("prison").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("list").executes(ctx -> {
                            var data = com.jacob.jjk.prison.PrisonData.get(ctx.getSource().getServer());
                            if (data.prisoners.isEmpty()) ctx.getSource().sendSuccess(() -> Component.literal("Nobody is in the Prison Realm."), false);
                            for (var pr : data.prisoners.values())
                                ctx.getSource().sendSuccess(() -> Component.literal(pr.name + (pr.special ? " (Special Grade)" : "") + " - cell " + pr.cell
                                        + " - cracked " + pr.progress + "/3" + (pr.pending ? " - released, waiting to log in" : "")), false);
                            return 1;
                        }))
                        .then(Commands.literal("free").then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player()).executes(ctx -> {
                            ServerPlayer t = net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "player");
                            boolean ok = com.jacob.jjk.prison.PrisonRealm.free(ctx.getSource().getServer(), t.getUUID());
                            ctx.getSource().sendSuccess(() -> Component.literal(ok ? "Released " + t.getGameProfile().getName() : "They aren't sealed."), true);
                            return ok ? 1 : 0;
                        }))))
                .then(Commands.literal("stun").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("targets", net.minecraft.commands.arguments.EntityArgument.entities())
                                .then(Commands.argument("ticks", IntegerArgumentType.integer(1, 600)).executes(ctx -> {
                                    int n = 0;
                                    for (var e : net.minecraft.commands.arguments.EntityArgument.getEntities(ctx, "targets"))
                                        if (e instanceof net.minecraft.world.entity.LivingEntity l && com.jacob.jjk.sorcery.Stun.apply(l, IntegerArgumentType.getInteger(ctx, "ticks"), ctx.getSource().getEntity()) > 0) n++;
                                    int fn = n;
                                    ctx.getSource().sendSuccess(() -> Component.literal("Stunned " + fn), false);
                                    return n;
                                }))))
                .then(Commands.literal("technique").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("limitless").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.LIMITLESS)))
                        .then(Commands.literal("ten_shadows").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.TEN_SHADOWS)))
                        .then(Commands.literal("cursed_speech").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.CURSED_SPEECH)))
                        .then(Commands.literal("boogie_woogie").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.BOOGIE_WOOGIE)))
                        .then(Commands.literal("blood_manipulation").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.BLOOD_MANIPULATION)))
                        .then(Commands.literal("cursed_spirit_manipulation").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.CURSED_SPIRIT_MANIPULATION)))
                        .then(Commands.literal("idle_transfiguration").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.IDLE_TRANSFIGURATION)))
                        .then(Commands.literal("projection_sorcery").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.PROJECTION_SORCERY)))
                        .then(Commands.literal("disaster_flames").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.DISASTER_FLAMES)))
                        .then(Commands.literal("idle_death_gamble").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.IDLE_DEATH_GAMBLE)))
                        .then(Commands.literal("ice_formation").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.ICE_FORMATION)))
                        .then(Commands.literal("auspicious_beasts").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.AUSPICIOUS_BEASTS)))
                        .then(Commands.literal("energy_discharge").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.ENERGY_DISCHARGE)))
                        .then(Commands.literal("puppet_manipulation").executes(ctx -> setInnate(ctx.getSource().getPlayerOrException(), com.jacob.jjk.sorcery.Innate.PUPPET_MANIPULATION))))
                .then(Commands.literal("site").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("kind", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(java.util.Arrays.stream(com.jacob.jjk.world.SiteKind.values()).map(k -> k.id), b))
                                .executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    var kind = com.jacob.jjk.world.SiteKind.byId(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "kind"));
                                    var o = p.blockPosition().below();
                                    var piece = new com.jacob.jjk.world.CursedSitePiece(kind, o, p.getRandom().nextLong(), 0, p.getRandom().nextInt(4));
                                    var sl = p.serverLevel();
                                    piece.postProcess(sl, sl.structureManager(), sl.getChunkSource().getGenerator(), sl.random, piece.getBoundingBox(), new net.minecraft.world.level.ChunkPos(o), o);
                                    ctx.getSource().sendSuccess(() -> Component.literal("Built a cursed " + kind.id + " here"), false);
                                    return 1;
                                })))
                .then(Commands.literal("rct").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("awaken").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            com.jacob.jjk.sorcery.Rct.awaken(p, Sorcery.data(p));
                            return 1;
                        }))
                        .then(Commands.literal("forget").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            Sorcery.data(p).rctAwakened = false;
                            com.jacob.jjk.domain.DomainSync.send(p);
                            ctx.getSource().sendSuccess(() -> Component.literal("Reverse Cursed Technique forgotten"), false);
                            return 1;
                        })))
                .then(Commands.literal("purple").requires(s -> s.hasPermission(2))   // testing: fire Hollow Purple at a charge (ticks), skipping the QTE
                        .then(Commands.argument("charge", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, com.jacob.jjk.sorcery.PurpleScale.MAX_CHARGE))
                                .executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    Sorcery.castPurple(p, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "charge"));
                                    return 1;
                                })))
                .then(Commands.literal("domain").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("reset").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var d = Sorcery.data(p);
                            d.domainReadyAt = 0;
                            d.burnoutUntil = 0;
                            d.simpleReadyAt = 0;
                            d.energy = d.maxEnergy();
                            Sorcery.sync(p);
                            com.jacob.jjk.domain.DomainSync.send(p);
                            ctx.getSource().sendSuccess(() -> Component.literal("Domain cooldown, burnout and energy reset"), false);
                            return 1;
                        })))
                .then(Commands.literal("terrain").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("status").executes(ctx -> {
                            int n = com.jacob.jjk.world.Terrain.data(ctx.getSource().getLevel()).pending();
                            ctx.getSource().sendSuccess(() -> Component.literal(n + " broken blocks waiting to heal in this dimension"), false);
                            return n;
                        }))
                        .then(Commands.literal("heal").executes(ctx -> {
                            int n = com.jacob.jjk.world.Terrain.healAll(ctx.getSource().getLevel());
                            ctx.getSource().sendSuccess(() -> Component.literal("Healed " + n + " blocks"), true);
                            return n;
                        })))
                .then(Commands.literal("spirits").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("fill").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var d = Sorcery.data(p);
                            for (var t : com.jacob.jjk.curse.CurseType.values())
                                if (t.absorbable && d.spirits.size() < com.jacob.jjk.innate.SpiritManipulation.capacity(d)) d.spirits.add(t.id);
                            Sorcery.sync(p);
                            ctx.getSource().sendSuccess(() -> Component.literal("Stored curses: " + d.spirits.size()), false);
                            return 1;
                        }))
                        .then(Commands.literal("clear").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            com.jacob.jjk.innate.SpiritManipulation.recallAll(p, false);
                            Sorcery.data(p).spirits.clear();
                            Sorcery.sync(p);
                            ctx.getSource().sendSuccess(() -> Component.literal("Stored curses cleared"), false);
                            return 1;
                        })))
                .then(Commands.literal("shikigami").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("tame_all").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var d = Sorcery.data(p);
                            for (var k : com.jacob.jjk.shadows.Shiki.values()) if (k != com.jacob.jjk.shadows.Shiki.TOTALITY) d.shikiTamed |= k.bit();
                            Sorcery.sync(p);
                            ctx.getSource().sendSuccess(() -> Component.literal("Every shikigami tamed"), false);
                            return 1;
                        }))
                        .then(Commands.literal("reset").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            com.jacob.jjk.shadows.TenShadows.clear(p, null);
                            var d = Sorcery.data(p);
                            d.shikiTamed = 0;
                            d.shikiLost = 0;
                            d.setInnate(d.innate);
                            Sorcery.sync(p);
                            ctx.getSource().sendSuccess(() -> Component.literal("Shikigami reset: only the Divine Dogs are tamed"), false);
                            return 1;
                        })))
                .then(Commands.literal("cursedomain").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("curse", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
                            // Summons a late-game curse 7 blocks ahead, weakened and angry, ready to open its domain.
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            String name = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "curse").toUpperCase();
                            com.jacob.jjk.curse.CurseType t;
                            try { t = com.jacob.jjk.curse.CurseType.valueOf(name); } catch (IllegalArgumentException ex) { t = null; }
                            if (t == null || com.jacob.jjk.domain.CurseDomains.of(t) == null) {
                                ctx.getSource().sendFailure(Component.literal("cinder_disaster, flesh_disaster, tide_disaster, grove_disaster, finger_bearer or rika"));
                                return 0;
                            }
                            var c = (com.jacob.jjk.curse.CurseEntity) com.jacob.jjk.registry.ModEntities.type(t).create(p.serverLevel());
                            var at = p.position().add(net.minecraft.world.phys.Vec3.directionFromRotation(0, p.getYRot()).scale(7));
                            c.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
                            p.serverLevel().addFreshEntity(c);
                            c.setHealth(c.getMaxHealth() * 0.3f);
                            c.setTarget(p);
                            com.jacob.jjk.domain.CurseDomains.ready(c);
                            return 1;
                        })))
                .then(Commands.literal("takeover").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    Sorcery.startTakeover(p, Sorcery.data(p));
                    return 1;
                }))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    SorcererData d = Sorcery.data(p);
                    d.xp = 0;
                    d.fingers = 0;
                    d.sixEyes = false;
                    d.takeoverTicks = 0;
                    com.jacob.jjk.sukuna.Takeover.clean(p);
                    Sorcery.applyAttributes(p, d);
                    Sorcery.sync(p);
                    p.sendSystemMessage(Component.literal("Sorcerer progress reset."));
                    return 1;
                })));
    }

    private static int stats(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        SorcererData d = Sorcery.data(p);
        int grade = d.grade();
        int next = Grades.nextXp(grade);
        p.sendSystemMessage(Component.literal("— " + Grades.NAMES[grade] + " Sorcerer —").withStyle(ChatFormatting.GOLD));
        p.sendSystemMessage(Component.literal("XP: " + d.xp + (next > 0 ? " / " + next : " (max)")));
        p.sendSystemMessage(Component.literal(String.format("Cursed energy: %.0f / %.0f", d.energy, d.maxEnergy())).withStyle(ChatFormatting.BLUE));
        p.sendSystemMessage(Component.literal("Sukuna's Fingers: " + d.fingers + "/" + SukunaFingerItem.MAX_FINGERS).withStyle(ChatFormatting.DARK_RED));
        p.sendSystemMessage(Component.literal("Six Eyes: " + (d.sixEyes ? "Awakened" : "Dormant")).withStyle(ChatFormatting.AQUA));
        if (d.restriction != com.jacob.jjk.sorcery.Restriction.NONE) {
            p.sendSystemMessage(Component.literal(d.restriction.displayName + ": " + d.restriction.blurb).withStyle(ChatFormatting.GOLD));
        }
        return 1;
    }

    private JJKCommands() {}

    private static int setInnate(ServerPlayer p, com.jacob.jjk.sorcery.Innate i) {
        com.jacob.jjk.shadows.TenShadows.setInnate(p, i);
        com.jacob.jjk.innate.PuppetManipulation.clear(p);
        com.jacob.jjk.sorcery.HeavenlyBody.bindToInnate(p, Sorcery.data(p));
        Sorcery.sync(p);
        p.sendSystemMessage(Component.literal("Innate technique: " + i.displayName));
        return 1;
    }
}
