package com.jacob.jjk.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JJK Additions: every tunable number of the Phase 7 curses and the 0.61 expansion, in jjk-server.toml under [newCurses.<name>].
 * Damage is before curseDamageMultiplier. Health and melee are the curse's base attributes: override health with bossHealth.
 */
public final class CurseNumbers {
    private static final Map<String, Double> DEFAULTS = new LinkedHashMap<>();
    private static final Map<String, String> COMMENTS = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> VALUES = new HashMap<>();

    static {
        add("fairness.burstShare", 0.6, "The most of a player's maximum health that wild curses can take in any one second, all of them together. 1 or more turns it off.");
        add("fairness.visitorLeavesSeconds", 5, "A boss that came looking for someone goes away this long after killing them, if nobody else is fighting it.");
        add("wild.nightVisitChance", 0.01, "Chance each nightfall, rolled for every Grade 1+ player in the Overworld, that one of the roaming Special Grades comes for them.");
        add("wild.dimensionRollMinutes", 10, "Minutes between the rolls for Grade 1+ players in the Nether and the End.");
        add("wild.dimensionChance", 0.1, "Chance per roll, per player, that one of that dimension's own Special Grades appears nearby.");
        add("wild.minGrade", 3, "Lowest grade they come for: 3 = Grade 1, 4 = Special Grade.");
        add("wild.surpriseMinutes", 20, "Minutes a player is left alone after something came looking for them: roaming bosses, Kenjaku, Hasshaku-sama, the Salaryman, rivals, and the other SLAP mods' scouts and incidents. 0 = no limit.");
        add("wild.leaveMinutes", 5, "A night visitor leaves after sunrise once it has gone this many real minutes without a fight.");
        add("traps.beats", 3, "Quick-time beats to escape any hold (coffin, coils, jaws, claws...). Alone is always enough.");
        add("traps.beatTicks", 14, "Ticks between beats.");
        add("traps.missDamage", 1, "Damage for a missed beat. A new try starts a second later.");
        add("traps.teammateHits", 3, "Hits on a held player by someone else that also free them.");
        add("traps.breakShare", 0.04, "Losing this share of its health also makes a curse let go.");
        add("traps.graceSeconds", 8, "Nobody can be held again this soon after getting out.");

        // ---- 0.61: grades, shikigami, golems, loot
        add("gradeScale.grade4", 1, "How much stronger shikigami, beasts and the Granite Blast are for a Grade 4 sorcerer.");
        add("gradeScale.grade3", 1.5, "The same, Grade 3.");
        add("gradeScale.grade2", 2, "The same, Grade 2.");
        add("gradeScale.grade1", 3, "The same, Grade 1.");
        add("gradeScale.special", 4, "The same, Special Grade.");
        add("shikigami.health", 2, "Multiplies every tamed shikigami's health, on top of gradeScale at the moment it is summoned. Taming rituals are not changed.");
        add("shikigami.damage", 1.5, "Multiplies every tamed shikigami's damage. (Their damage already grows with grade against mobs.)");
        add("shikigami.mahoragaShare", 0.9, "Tamed Mahoraga's health for a Special Grade summoner, as a share of Sukuna's. Lower grades get gradeScale's fraction of it. Never reaches Sukuna's, whatever this says.");
        add("beasts.kaichiDamage", 7, "Kaichi: its horn, when it catches what you aimed at. Multiplied by shikigami.damage, like every beast.");
        add("beasts.kaichiSeconds", 4, "How long Kaichi chases.");
        add("beasts.reikiSeconds", 1.5, "How long Reiki's slide lasts.");
        add("beasts.reikiSpeed", 0.9, "Blocks a tick along the ground.");
        add("beasts.kirinSeconds", 10, "How long Kirin numbs you.");
        add("beasts.kirinResist", 0.5, "Share of each hit Kirin takes for you.");
        add("beasts.kirinHealth", 15, "Damage Kirin can take before it breaks. Multiplied by shikigami.health and gradeScale, like a shikigami's health.");
        add("beasts.kirinPayback", 0.35, "Share of what it took that you feel when it ends. It never kills you.");
        add("beasts.kirinCrashSeconds", 6, "Weakness and slowness after Kirin.");
        add("beasts.ryuDamage", 16, "Ryu: everything along its path. Multiplied by shikigami.damage.");
        add("beasts.ryuRange", 26, "Blocks.");
        add("discharge.base", 21, "Granite Blast: base x gradeScale x (1 + energy spent / energyDivisor) x charge multiplier.");
        add("discharge.energyDivisor", 100, "See base.");
        add("discharge.tapEnergy", 10, "Cursed energy a tap costs.");
        add("discharge.drainPerSecond", 10, "Cursed energy a second while the key is held.");
        add("discharge.fullSeconds", 12, "Seconds to full charge. Holding longer changes nothing.");
        add("discharge.fullMultiplier", 2.5, "Charge multiplier at full.");
        add("discharge.sukunaCap", 0.1, "The most one hit can do, as a share of Sukuna's maximum health.");
        add("discharge.playerCap", 0.5, "The most one blast can take from a player, as a share of their maximum health.");
        add("discharge.moveSpeed", 0.5, "Walking speed while charging (1 = normal).");
        add("discharge.breakDamage", 50, "One hit above this breaks the charge. The energy spent is lost.");
        add("discharge.range", 24, "How far a tapped blast flies, in blocks. Also the length of Quick Discharge and the reach of a tapped Split Blast.");
        add("discharge.rangeFull", 48, "The same at full charge.");
        add("discharge.shotSpeed", 3, "Granite Blast: blocks a tick. 3 is a fully drawn arrow. It never drops.");
        add("discharge.shotWidth", 0.25, "Granite Blast: how close to a target's body it must pass to hit, in blocks.");
        add("discharge.width", 0.5, "Radius of Quick Discharge, in blocks. Split Blast's beams are drawn half as thick.");
        add("discharge.widthFull", 0.9, "The same for a full Split Blast (looks only: it homes).");
        add("discharge.quickEnergy", 6, "Quick Discharge: cost. Damage is the same formula with no charge.");
        add("discharge.quickShare", 0.29, "Quick Discharge: share of a tap's damage.");
        add("discharge.splitBeams", 4, "Split Blast: homing beams.");
        add("discharge.splitTotal", 0.57, "Split Blast: all its beams together, as a share of the Granite Blast it was charged as.");
        add("charge.releaseAllSeconds", 10, "Cursed Spirit Manipulation: how long to hold V to release every curse.");
        add("charge.releaseAllLasts", 30, "Seconds they all stay out.");
        add("charge.uzumakiSeconds", 10, "Maximum: Uzumaki's charge.");
        add("charge.meteorSeconds", 10, "Maximum: Meteor, from the key to the impact (the last 2 seconds are the fall).");
        add("charge.mechCannonSeconds", 10, "The Cursed Mech's main cannon.");
        add("golems.truce", 1, "1 = iron golems and wild curses ignore each other completely. 0 = they fight as before.");
        add("bosses.sealShare", 0.5, "How long a technique seal (Black Rope, Inverted Spear, Executioner's Sword...) lasts on a Special Grade, as a share of its usual length.");
        add("bosses.sealGapSeconds", 10, "After a seal on a Special Grade ends, it can't be sealed again for this many seconds.");
        add("xp.fullShare", 0.5, "A kill pays full sorcerer XP once players' jujutsu has taken this share of its max health; below that the XP scales down. (Goop, falls and plain weapons don't count.)");
        add("xp.summonRange", 32, "A shikigami's or released curse's damage only counts for its master within this many blocks of the victim...");
        add("xp.summonIdleSeconds", 60, "...and only if the master has moved or looked around in the last this many seconds.");
        add("xp.clashGapSeconds", 600, "Two players clashing domains earn mastery for it at most once in this many seconds.");
        add("bossLoot.toolChance", 1, "Chance that each fighter gets a cursed tool from a Special Grade boss, every kill.");
        add("bossLoot.rareChance", 1, "Chance that each fighter gets one item from bossRare from a Special Grade boss, every kill.");
        add("bossLoot.rematchBothChance", 0.25, "A boss called back with a talisman, once you've beaten that boss before, always gives each fighter a cursed tool or an item from bossRare; this is the chance of both. (A called-back one never drops Calamity Cores.)");
        add("bossLoot.rematchXp", 0.75, "Share of the usual XP a called-back boss gives.");
        add("bossLoot.lowerToolChance", 0.25, "The strongest curse of a site without a Special Grade: each fighter's chance of a cursed tool.");
        add("bossLoot.lowerRareChance", 0.25, "And of an item from bossRare.");
        add("bossLoot.rebirthSealChance", 0.008, "A separate roll for the Unbound Rebirth Seal, per fighter per Special Grade boss. Never guaranteed. (A boss's finger is 0.01.)");
        add("bossRare.sealed_calamity_core", 22, "Weights: how often each rare item comes up against the others. 0 takes it out.");
        add("bossRare.inventory_curse", 15, "Weight.");
        add("bossRare.maki_glasses", 15, "Weight.");
        add("bossRare.concealment_barrier", 15, "Weight.");
        add("bossRare.momo_broom", 12, "Weight.");
        add("bossRare.gojo_blindfold", 8, "Weight.");

        // ---- 0.61: rival sorcerers
        add("rival.chancePerMinute", 0.005, "Rival sorcerers: the chance, each minute, that one finds a player who is outdoors in the Overworld. Pure luck, no timer. 0 turns them off.");
        add("rival.speed", 0.28, "How fast one runs. 0.28 is about a player's walking pace, so sprinting gets away.");
        add("rival.chaseRange", 32, "Get further away than this, in blocks, and it loses you.");
        add("rival.lowerGradeChance", 0.4, "Chance that a rival is one grade below the nearest player instead of the same grade. Never above Grade 1.");
        add("rival.leaveMinutes", 5, "A rival with nobody to fight leaves after this long.");
        add("rival.toolShare", 0.5, "Every rival fights with a cursed tool from rivalTool. This is the chance that it drops that tool; the others drop one item from rivalRare.");
        add("rival.health_grade4", 60, "Health, as the player sees it.");
        add("rival.health_grade3", 150, "Health.");
        add("rival.health_grade2", 300, "Health.");
        add("rival.health_grade1", 540, "Health.");
        add("rival.melee_grade4", 4, "Plain blows, before armour.");
        add("rival.melee_grade3", 8, "Plain blows.");
        add("rival.melee_grade2", 14, "Plain blows.");
        add("rival.melee_grade1", 20, "Plain blows.");
        add("rival.power_grade4", 0.15, "Techniques, as a share of Rika's own copies of them.");
        add("rival.power_grade3", 0.25, "Techniques.");
        add("rival.power_grade2", 0.35, "Techniques.");
        add("rival.power_grade1", 0.5, "Techniques.");
        add("rival.toolMove", 1, "A rival's move with its tool (a lunging cut, or a shot from a bow or gun), as a share of its plain blow.");
        add("rivalTool.nobara_hammer", 20, "Weights: which cursed tool a rival carries.");
        add("rivalTool.nanami_blunt_blade", 20, "Weight.");
        add("rivalTool.slaughter_demon", 20, "Weight.");
        add("rivalTool.miwa_katana", 15, "Weight.");
        add("rivalTool.meimei_axe", 10, "Weight.");
        add("rivalTool.kamo_bow", 10, "Weight.");
        add("rivalTool.mai_revolver", 5, "Weight.");
        add("rivalTool.kusakabe_katana", 5, "Weight.");
        add("rivalTool.kashimo_staff", 5, "Weight.");
        add("rivalTool.yuta_katana", 5, "Weight.");
        add("rivalRare.tempered_bone_frame", 25, "Weights: the rare item a rival drops when it keeps its tool.");
        add("rivalRare.maki_glasses", 20, "Weight.");
        add("rivalRare.momo_broom", 20, "Weight.");
        add("rivalRare.inventory_curse", 20, "Weight.");
        add("rivalRare.concealment_barrier", 15, "Weight.");

        // ---- 0.61: three Special Grades (listed damage is doubled by the difficulty multiplier, like every curse's)
        add("cannoneer.blastDamage", 13, "Granite Blast. Its line is fixed half a second before it fires.");
        add("cannoneer.blastRange", 40, "Blocks. Walls stop it, and it never breaks one.");
        add("cannoneer.breakDamage", 50, "One hit this big while he charges breaks the blast and staggers him.");
        add("cannoneer.quickDamage", 5, "Quick Discharge.");
        add("cannoneer.splitDamage", 7, "Each beam of the Split Blast, inside its ring.");
        add("cannoneer.splitBeams", 4, "How many come down.");
        add("framebound_heir.frameRadius", 18, "Blocks the frame reaches.");
        add("framebound_heir.frozenSeconds", 1, "How long whoever moved in the frame is stuck.");
        add("framebound_heir.frameDamage", 4, "And what it does to them.");
        add("framebound_heir.domainPace", 0.5, "Inside its domain every cooldown is multiplied by this.");
        add("framebound_heir.dashDamage", 9, "Its dash, along the line shown.");
        add("framebound_heir.flurryDamage", 3, "Each of three quick blows.");
        add("quicksilver_alchemist.bladeDamage", 8, "Each of three blades, along the lines shown.");
        add("quicksilver_alchemist.spikeDamage", 7, "Each spike, inside its ring.");
        add("quicksilver_alchemist.hornDamage", 10, "Her charge in insect armour.");
        add("quicksilver_alchemist.armourBelow", 0.6, "Share of her health where the insect armour goes on.");
        add("quicksilver_alchemist.armourCut", 0.35, "Share of every hit the armour takes.");
        add("quicksilver_alchemist.sphereBelow", 0.3, "Share of her health where the armour comes off and the Perfect Sphere begins.");
        add("quicksilver_alchemist.sphereSpeed", 0.17, "Blocks a tick. A walking player does 0.216, a sprinting one 0.28.");
        add("quicksilver_alchemist.sphereSeconds", 12, "How long it hunts. She stands still the whole time.");
        add("quicksilver_alchemist.sphereRadius", 0.9, "Blocks.");
        add("quicksilver_alchemist.sphereShare", 1, "What a touch takes, as a share of maximum health. 1 = it kills. This is the one hit fairness.burstShare does not cap.");
        add("trophies.huskBelow", 0.3, "Shed Cocoon Husk: closes round you when a hit would leave you under this share of your health.");
        add("trophies.huskCut", 0.8, "Share of damage it takes while closed (that hit included).");
        add("trophies.huskSeconds", 3, "How long it stays closed.");
        add("trophies.huskCooldown", 120, "Seconds before it can close again.");
        add("trophies.sphereSoak", 10, "Sphere of Living Metal: how much of one hit it swallows.");
        add("trophies.sphereCooldown", 20, "Seconds to harden again.");
        add("trophies.coreRange", 12, "Spent Cannon Core: techniques that land from further than this many blocks...");
        add("trophies.coreBoost", 0.15, "...hit this much harder.");

        // ---- 0.61: encounters in the Nether and the End
        add("encounters.netherSpacing", 43, "Roughly how many chunks lie between two Nether encounters (fortresses work out to about 43, since bastions take the other spots). About 31 is the closest they get. New chunks only.");
        add("encounters.endSpacing", 32, "The same in the outer End islands (End cities work out to about this). About 27 is the closest.");
        add("encounters.warehouseShare", 0.5, "How often a spot for a Cursed Warehouse is kept: it's the rare one.");
        add("encounters.pitToolChance", 0.5, "Chance of a cursed tool in each chest of the Disciplinary Pit. (cursedToolRate and the grade weights apply on top, as in every chest.)");
        add("encounters.detentionToolChance", 0.5, "Detention Center, each chest.");
        add("encounters.platformToolChance", 0.4, "Station Platform, each chest.");
        add("encounters.paradeToolChance", 0.45, "Night Parade Shrine, each chest.");
        add("encounters.colonyToolChance", 0.65, "Colony Barrier, each chest.");
        add("encounters.warehouseToolChance", 0.9, "Cursed Warehouse, each chest: the best odds outside a boss.");
        add("encounters.detentionFingerChance", 0.02, "One of Sukuna's fingers in the Detention Center's yard chest.");

        add("nine_tailed_courtesan.copies", 3, "False copies each time she splits (at 75, 50 and 25% health). A copy has six tails, she has nine.");
        add("nine_tailed_courtesan.copySeconds", 20, "How long the copies last. They never deal damage themselves.");
        add("nine_tailed_courtesan.copyBurnDamage", 3, "Hitting a copy burns you for this much, and it vanishes.");
        add("nine_tailed_courtesan.foxfireDamage", 6, "Each foxfire that lands (the ring on the ground shows where).");
        add("nine_tailed_courtesan.lashDamage", 9, "Her tails sweeping round her.");
        add("pox_mother.coffinSeconds", 9, "How long the coffin holds before the gravestone falls (long enough for two tries at the beats).");
        add("pox_mother.gravestoneDamage", 12, "The gravestone, if you never got out.");
        add("pox_mother.miasmaDamage", 2, "Her pox cloud, twice a second while you stand in it (it also poisons).");
        add("pox_mother.miasmaRadius", 5, "Blocks.");
        add("gashadokuro.risingDeaths", 500, "Mobs that must die in one chunk in one day for it to rise there that night. 0 turns that off.");
        add("gashadokuro.stompDamage", 14, "Its foot, inside the ring.");
        add("gashadokuro.stompRadius", 4.5, "Blocks.");
        add("gashadokuro.boneDamage", 8, "Each falling bone.");
        add("gashadokuro.gripDamage", 14, "The bite, if you don't break its grip.");
        add("gashadokuro.gripSeconds", 8, "How long it holds you before it bites.");
        add("quake_catfish.waveDamage", 8, "A ground wave that passes while your feet are on the ground. Jump it.");
        add("quake_catfish.waveReach", 16, "Blocks a wave travels.");
        add("quake_catfish.breachDamage", 13, "Bursting up under you, inside the ring.");
        add("falling_daruma.crushDamage", 13, "Landing on you.");
        add("falling_daruma.crushRadius", 3, "Blocks.");
        add("falling_daruma.warnTicks", 20, "How long its shadow shows before it drops.");
        add("hollow_worm.burstDamage", 9, "Coming up under you.");
        add("hollow_worm.swallowSeconds", 8, "How long it keeps you down.");
        add("hollow_worm.digestDamage", 1, "Each second inside it.");
        add("hollow_worm.cutOutShare", 0.04, "Share of its health you take with you when you cut your way out.");
        add("sky_ray.diveDamage", 7, "Its tail, on the way past.");
        add("roc_winged_curse.carryHeight", 12, "Blocks it lifts you before it lets go.");
        add("roc_winged_curse.carrySeconds", 6, "How long it carries you.");
        add("roc_winged_curse.gustDamage", 5, "Its wing beat.");
        add("rainbow_serpent.coilSeconds", 7, "How long it squeezes.");
        add("rainbow_serpent.coilDamage", 1, "Each second in its coils.");
        add("stormwake_leviathan.ramDamage", 11, "Its ram: straight through where you stood.");
        add("stormwake_leviathan.ramBlocks", 14, "How far it rams.");
        add("stormwake_leviathan.beamShare", 0.5, "Its beam's damage, as a share of a full Granite Blast fired by a Special Grade sorcerer.");
        add("stormwake_leviathan.beamPlayerCap", 0.35, "The most its beam can take from a player, as a share of their maximum health. Hard difficulty adds half again, like every curse. (A sorcerer's Granite Blast: discharge.playerCap.)");
        add("stormwake_leviathan.beamWarnSeconds", 3, "How long it charges, with its line of fire showing.");
        add("stormwake_leviathan.beamCooldownSeconds", 25, "Seconds between beams. (A sorcerer's Granite Blast: 12 to charge, 5 to rest.)");
        add("cloth_wraith.wrapSeconds", 8, "How long it stays round your face.");
        add("cloth_wraith.wrapDamage", 0.5, "Each second.");
        add("pack_ox.chargeDamage", 7, "Its charge.");
        add("hasshaku_sama.nights", 3, "Nights she keeps coming back for the player she marked.");
        add("hasshaku_sama.wardRadius", 6, "Soul fire, lanterns, torches or campfires this close to you keep her away.");
        add("hasshaku_sama.reachDamage", 8, "Her long arm.");
        add("tenome.hearing", 24, "Blocks it hears sprinting, jumping, fighting and casting from.");
        add("tenome.forgetSeconds", 3, "Seconds of quiet (sneak, or stand still) before it loses you.");
        add("tenome.palmDamage", 7, "Its slap.");
        add("kunekune.stareSeconds", 3, "Watching it this long from further than 6 blocks turns your controls around.");
        add("kunekune.stareRange", 48, "Blocks.");
        add("kunekune.reverseSeconds", 5, "How long they stay turned around.");
        add("kunekune.whipDamage", 8, "Its arms.");
        add("okiku.shriekDamage", 14, "What waits at nine.");
        add("okiku.shriekRadius", 10, "Blocks.");
        add("okiku.resetShare", 0.08, "A technique hit resets the count; so does any one hit worth this share of her health.");
        add("paper_lantern.spitDamage", 2, "Its fire. It never lights blocks.");
        add("gaki.healPerBite", 4, "Health it gets back when a hit eats a piece of food from your hotbar.");
        add("nure_onna.coilSeconds", 7, "How long she holds on.");
        add("nure_onna.coilDamage", 1, "Each second in her coils.");
        add("overtime_salaryman.towerChance", 0.06, "Chance each minute, at night, that he turns up near a player inside a company tower.");
        add("overtime_salaryman.memoDamage", 5, "His paperwork.");
        add("curseSpawning.rate", 0.98, "Share of natural curse spawns that go ahead, for every curse that spawns on its own. 1 = as before.");
        add("sensing.creatureBlocks", 32, "The furthest any creature shows through walls (outline, name and grade), whatever your grade. Cursed objects and Sukuna's Fingers keep their full range.");
        add("cursedMobs.swapChance", 0.05, "Chance that an ordinary mob spawning naturally turns up as its cursed version instead. 0 = never.");
        add("cursedMobs.gatePlayerGrade", 2, "Grade 2 and stronger ones only near a player of at least this grade (0 = Grade 4, 1 = Grade 3, 2 = Grade 2, 3 = Grade 1, 4 = Special Grade)...");
        add("cursedMobs.gateBlocks", 1500, "...or at least this far from world spawn.");
        add("cursedMobs.concealSeconds", 15, "Seconds without a target before it goes back into hiding.");
        add("cursedMobs.sixEyesSee", 1, "1 = the Six Eyes see through the hiding. 0 = nobody does.");
        add("wailer.fuseSeconds", 1.5, "How long it screams before it bursts.");
        add("wailer.blastDamage", 6, "The burst. It never breaks a block.");
        add("wailer.blastRadius", 4, "Blocks.");
        add("wailer.cloudSeconds", 6, "How long the cloud stays.");
        add("wailer.cloudRadius", 4, "Blocks.");
        add("cursedMobs.revealVolume", 0.35, "How loud the reveal is. 1 = full volume.");
        add("wailer.cloudDrain", 0.08, "Share of your maximum cursed energy the cloud takes each second you stand in it.");
        add("marrow_archer.arrowDamage", 5, "An arrow.");
        add("marrow_archer.markSeconds", 10, "How long an arrow marks you.");
        add("marrow_archer.markBonus", 0.25, "How much more every curse does to someone marked.");
        add("rot_hound.spawnChance", 1, "Share of the packs' natural spawns (forests, at night) that go ahead.");
        add("rot_hound.packMin", 3, "Hounds in a pack, at least.");
        add("rot_hound.packMax", 5, "Hounds in a pack, at most.");
        add("rot_hound.howlSeconds", 10, "Speed and Strength for the rest of the pack after the leader howls.");
        add("rot_hound.howlCooldown", 20, "Seconds between howls.");
        add("hollow_villager.chance", 0.05, "Chance for each villager placed with a village, or already living in one, that a Hollow Villager is among them (never more than one a village).");
        add("hollow_villager.backBlocks", 5, "Turn your back on it this close and it stops pretending.");
        add("watcher.blinkSeconds", 6, "Seconds between its jumps to right behind you.");
        add("watcher.strikeDelay", 0.75, "Seconds after a jump before it can hit.");
        add("undertow.grabSeconds", 5, "How long it can hold on.");
        add("undertow.breakDamage", 6, "Damage to it that makes it let go.");
        add("undertow.grabCooldown", 10, "Seconds between grabs.");
        add("undertow.dragSpeed", 0.15, "Blocks a tick it drags you down.");
        add("black_sheep.reactBlocks", 8, "Hit or shear any sheep this close to one and it comes for you.");
        add("gorger.eatBlocks", 4, "Dropped items this close get eaten. They all drop again when its last piece dies.");
        add("gorger.stomach", 54, "Stacks it can hold; full, it leaves the rest alone.");
        add("brood_mother.ceilingBlocks", 16, "How high a cave ceiling it will wait on.");
        add("brood_mother.dropBlocks", 3, "Walk this close to right below it and it drops.");
        add("brood_mother.landDamage", 9, "Landing on or right next to you.");
        add("brood_mother.webDamage", 2, "A web that hits.");
        add("brood_mother.webSeconds", 3, "No techniques for this long after a web hits.");
        add("brood_mother.webCooldown", 9, "Seconds between webs.");
        add("sleepless.liftBlocks", 15, "How high it carries you.");
        add("sleepless.carrySeconds", 5, "Seconds until it drops you. Break its grip first and you float down.");
        add("sleepless.grabCooldown", 12, "Seconds between grabs.");
        add("fallen_idol.chance", 1, "Chance that an abandoned village is generated with one (never more than one).");
        add("fallen_idol.slamBlocks", 5, "How far its ground slam reaches.");
        add("fallen_idol.slamDamage", 12, "The slam.");
        add("fallen_idol.slamCooldown", 8, "Seconds between slams.");
        add("mourner.cryBlocks", 16, "Its cry heals the curses this close. Never itself, never a boss.");
        add("mourner.cryHeal", 0.15, "Share of their full health they get back.");
        add("mourner.cryCooldown", 15, "Seconds between cries.");
        add("mourner.wispCount", 3, "Wisps it lets go at once.");
        add("mourner.wispDamage", 4, "Each wisp.");
        add("mourner.wispSpeed", 0.25, "Blocks a tick. A sprinting player does 0.28.");
        add("mourner.wispSeconds", 8, "How long a wisp follows you.");
        add("mourner.wispCooldown", 6, "Seconds between volleys.");
        add("calamity_beast.nightChance", 0.03, "Chance each night that one gets loose.");
        add("calamity_beast.spawnBlocks", 1500, "At least this far from world spawn, on plains.");
        add("calamity_beast.chargeBlocks", 20, "How far it charges.");
        add("calamity_beast.chargeSpeed", 0.8, "Blocks a tick.");
        add("calamity_beast.chargeDamage", 14, "Getting run over.");
        add("calamity_beast.chargeCooldown", 7, "Seconds between charges.");
        add("calamity_beast.roarBlocks", 7, "How far its roar throws people.");
        add("calamity_beast.roarPush", 1.6, "How hard.");
        add("calamity_beast.roarDamage", 4, "The roar.");
        add("calamity_beast.roarCooldown", 12, "Seconds between roars.");
        add("calamity_beast.tramples", 1, "1 = it breaks leaves and crops in its way (never with mobGriefing off). 0 = it breaks nothing.");
    }

    private static void add(String key, double def, String comment) {
        DEFAULTS.put(key, def);
        COMMENTS.put(key, comment);
    }

    static void define(ModConfigSpec.Builder b) {
        b.comment("JJK Additions: the Phase 7 curses.").push("newCurses");
        for (var e : DEFAULTS.entrySet()) VALUES.put(e.getKey(), b.comment(COMMENTS.get(e.getKey())).defineInRange(e.getKey(), e.getValue(), 0.0, 100000.0));
        b.pop();
    }

    public static double get(String key) {
        var v = VALUES.get(key);
        if (v == null) throw new IllegalArgumentException("no such curse number: " + key);
        return ServerConfig.get(v, DEFAULTS.get(key));
    }

    /** A config time in seconds, as ticks. */
    public static int ticks(String key) {
        return Math.max(1, (int) Math.round(get(key) * 20));
    }

    private static final String[] GRADES = {"gradeScale.grade4", "gradeScale.grade3", "gradeScale.grade2", "gradeScale.grade1", "gradeScale.special"};

    /** The one grade table everything new scales by. */
    public static double gradeScale(int grade) {
        return get(GRADES[Math.max(0, Math.min(4, grade))]);
    }

    /** One key of a weighted table ("bossRare" and so on) without its prefix, or null if every weight is 0. */
    public static String pick(String table, net.minecraft.util.RandomSource r) {
        double total = 0;
        for (String k : DEFAULTS.keySet()) if (k.startsWith(table + ".")) total += get(k);
        double x = r.nextDouble() * total;
        for (String k : DEFAULTS.keySet()) if (k.startsWith(table + ".") && (x -= get(k)) < 0) return k.substring(table.length() + 1);
        return null;
    }

    private CurseNumbers() {}
}
