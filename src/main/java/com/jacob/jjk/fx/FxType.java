package com.jacob.jjk.fx;

/** Every visual effect the server can ask clients to play. */
public enum FxType {
    FIST_AURA,       // entity: cursed energy flames on the charged fist
    FIST_HIT,        // pos/dir: first impact of Divergent Fist
    DELAYED_HIT,     // pos: the delayed second impact
    BLACK_FLASH,     // pos/dir: black lightning distortion
    BLUE,            // pos, param = duration ticks
    RED,             // pos = start, dir, param = beam length
    PURPLE_WINDUP,   // entity, param = windup ticks: red + blue merging in front of the caster
    PURPLE_FIRE,     // pos/dir: the Hollow Purple sphere travelling
    PURPLE_BLAST,    // pos, param = blast radius: Hollow Purple bursting
    RIKA_COPY,       // on Rika, param = the copied technique (Innate ordinal): she takes it in
    RIKA_SCREAM,     // pos = her mouth, param = radius: the scream's shockwave
    RIKA_MANIFEST,   // on Rika: full manifestation
    TAKEOVER_START,  // entity
    TAKEOVER_AURA,   // entity
    DISMANTLE,       // pos, param = target height
    FINGER_EAT,      // entity
    GRADE_UP,        // entity
    SIX_EYES,        // entity
    CAST_ANIM,       // entity, param = which body animation (1 = Red, 2 = Blue)
    PURPLE_STAGE,    // entity, param = 1 Blue in hand, 2 Red in hand, 3 merged and charging
    PURPLE_END,      // entity, param = 0 fizzled, 1 released, 2 collapsed
    FIZZLE,          // entity: a failed quick-time event
    CURSE_BEAM,      // pos = start, dir, param = length: a curse's cursed energy beam
    CURSE_DEATH,     // pos = centre, param = size: an exorcised curse dissolving
    ERUPTION,        // pos = ground point, param = radius: a fire column bursting out of the ground
    GAZE_BEAM,       // pos = start, dir, param = length: Hundred-Eye's stare
    WEB_SHOT,        // pos = start, dir, param = length: Tsuchigumo's web
    BLADE_SLASH,     // pos = centre, dir = facing, param = radius: Flesh Disaster's blade arc
    ROOT_SPIKE,      // pos = ground point: one spike of a Grove Disaster root line
    FLASH_STEP,      // on player, pos = start, dir = dash direction, param = distance
    CRUSH_CHARGE,    // on player: power drawn into the fist
    CRUSH_HIT,       // pos = impact point, dir = punch direction
    LEAP_LAUNCH,     // on player: take-off
    LEAP_SLAM,       // on player, param = radius: landing shockwave
    UNSHACKLED_START,// on player: the burst when Unshackled begins
    UNSHACKLED_AURA, // on player, sent every few ticks while Unshackled lasts
    TOOL_SLASH,      // pos = hit point, dir = swing direction, param 0 = Slaughter Demon, 1 = Playful Cloud
    BLEED,           // pos = centre of a bleeding target, param = its height
    NULLIFY,         // pos = hit point, dir, param 1 = a technique was actually cut
    SEALED,          // on a curse whose abilities are sealed
    CLOUD_SPIN,      // on player, param = radius: one revolution of Playful Cloud's whirlwind
    RATIO_HIT,       // pos = the 7:3 point, dir, param = quality (0 miss, 1 good, 2 perfect)
    SOUL_CUT,        // pos = centre of a target, dir = cut direction, param = its height
    QUICKDRAW,       // on player, pos = start, dir, param = distance + 100 * quality
    CHAIN,           // on player, pos = hand, dir = vector to the end point, param 0 block / 1 mob / 2 mob with spear
    DRAGON_BLOCK,    // on player, param = stored charge
    DRAGON_CHARGED,  // on player holding a charged Dragon-Bone, param = charge
    DRAGON_RELEASE,  // pos = target centre, dir, param = released charge
    CE_CRESCENT,     // pos = start, dir, param = length (+100 when fully charged)
    NAIL_THROW,      // pos = start, dir, param = length
    NAIL_MARK,       // on a target carrying nails, param = how many
    RESONANCE,       // pos = target centre, param = quality * 100 + nails (quality 3 = flawless finisher)
    PARRY_PROMPT,    // sent only to the blocker; param = attacker id
    PARRY,           // on the parrying player, param = quality (0 mistimed, 1 good, 2 perfect)
    RESONANCE_QTE,   // sent only to the doll's user; param = number of beats
    STAGGER,         // on a staggered mob, param = ticks (dazed stars circle its head)
    STATIC_CHARGE,   // on the player, param = static stacks (0 clears)
    STATIC_HIT,      // pos = target centre, dir, param = stacks
    BOLT,            // pos = start, dir = vector to the end, param = kind (0 Kashimo cyan, 1 Kamutoke, 2 small arc)
    DISCHARGE,       // on the player, param = targets in the chain
    AXE_CLEAVE,      // on the player, param = radius (+100 when fully wound up)
    CROW,            // pos = launch point, dir = (arrival tick, crow index, target id), param = target id, entity = caster
    CROW_BURST,      // pos = target centre
    ROPE_LASH,       // pos = hand, dir = vector to the end, param = 1 if it caught something
    UNRAVEL_PROMPT,  // sent only to the rope holder; pos = curse centre, param = wind-up ticks, entity = the curse
    UNRAVEL,         // pos = target centre, dir, param = 0 disrupt, 1 good, 2 perfect
    KAMUTOKE_STRIKE, // pos = ground point, param = quality (+10 on the crater strike)
    KAMUTOKE_FIZZLE, // on the player
    RATIO_AIM,       // on the target; dir.x = the caster's id; param 1 start, 0 stop (others see the 7:3 lines)
    QTE_FOCUS,       // on a sorcerer working a technique QTE; param = technique id, -1 ends it
    STANCE_SYNC,     // on a player holding a stance; param = CAST_ANIM index (re-sent so late arrivals see it)
    STUN,            // on the stunned entity, param = ticks (dazed stars, slumped pose)
    STUN_RESIST,     // on an entity that shrugged a stun off (still recovering from the last one)
    GATE_OPEN,       // on the target; param = holder entity id (the eye ring opens around the target)
    GATE_PROGRESS,   // on the target; param = seal meter 0..100, +1000 while the target is distracted
    GATE_CLOSE,      // on the target; param 0 = the gate gave up, 1 = sealed
    SEAL,            // pos = the target's centre, param = its height (the cube folds shut around it)
    PRISON_RELEASE,  // pos = where it comes out, param 0 = opened, 1 = broke out
    CUBE_SHAKE,      // on the cube's holder, param = escape progress 1..3
    CELL_QUAKE,      // on a prisoner, param = escape progress (the cell flinches)
    REINFORCE,       // on the holder, param = quality
    SEAL_PROMPT,     // only to a prisoner: Break the Seal begins; dir = (beats, interval ticks, seed), param = phase
    REINFORCE_PROMPT,// only to a cube holder: tighten the seal; param = ticks until the ring closes
    PRISON_STATUS,
    WORM,            // on the player: the Inventory Curse opens (param 1) or swallows (0)
    VEIL_DROP,       // pos = centre, param = radius: the curtain starts to fall
    BROOM_MOUNT,     // on the rider
    MEDICINE,        // on the drinker
    SHADOW_SUMMON,   // pos = where it rises, param = its width (an ink pool opens and it climbs out)
    SHADOW_DISMISS,  // pos = where it sinks, param = its width
    TONGUE,          // pos = the Toad's mouth, dir = to the tongue's tip; param 1 lashing out, 0 reeling in
    RITUAL,          // on the summoner; param 1 begins, 0 ends (failed / void), 2 tamed
    TOTALITY,        // pos: a Divine Dog becomes Totality
    SHIKI_LOST,
    ADAPT,           // pos = Mahoraga's chest; param = seals now lit (0 = shrugged off a hit it is immune to)
    SLAM,            // pos = impact point, param = radius
    SPEECH,          // pos = the speaker's mouth, dir = look, param = command
    COUGH,           // on the speaker
    TWIST,           // pos = target centre, param = its height (Get twisted / Die)
    CLAP,            // on the clapper
    SWAP,            // pos = one end, dir = to the other end
    BOOGIE_MARK,     // only to the marker; pos = the marked thing, param = its entity id
    BLOOD_CHARGE,    // on the user, param = wind-up ticks (blood gathers between the palms)
    BLOOD_BEAM,      // pos = start, dir = the whole beam
    SUPERNOVA_ORBS,  // on the user, param = ticks until they burst
    SUPERNOVA_BURST, // pos = centre, param = radius
    RED_SCALE,       // on the user, param 1 = it begins (0 = the ongoing pulse)
    SNAP,            // on an entity that was just swapped: everyone else snaps it there instead of sliding it across
    DEFORM,
    SPIRIT_ABSORB,   // on a curse being taken in; dir = to the absorber's eyes, param = ticks (it shrinks into an orb that flies to them)
    SPIRIT_SWALLOW,  // on the absorber: the orb is swallowed
    SPIRIT_RELEASE,  // pos = where a released curse appears, dir = the master's look, param = its height (a spiral rift opens)
    SPIRIT_EMERGE,   // on the released curse, param = ticks (it grows out of the rift)
    UZUMAKI_CHARGE,  // on the user, param = ticks
    UZUMAKI_FIRE,    // pos = start, dir = the whole beam, param = power
    SOUL_TOUCH,      // on the touched; dir = away from the toucher, param = warp ticks
    SOUL_HEAL,       // on the user
    BODY_REPEL,      // on the user: spikes burst out of the body
    RESHAPE,         // pos = feet of something reshaped to death, param = its height
    PROJ_DASH,       // on the dasher; dir = the whole dash, param = ticks
    PROJ_TRAIL,      // on someone mid-rampage (afterimage)
    PROJ_MARK,       // on the user: the frame-touch is primed
    FRAME,           // on something frozen in a frame, param = ticks
    EMBER_INSECT,    // pos = start; dir = (target id or -1, travel ticks, index)
    EMBER_POP,       // pos = where an insect burst
    ERUPTION_WARN,   // pos = ground, param = ticks until it erupts
    MAGMA_ERUPTION,  // pos = ground, param = radius (Disaster Flames)
    FLAME_WAVE,      // pos = mouth, dir = look, param = range
    METEOR,          // pos = ground target, param = ticks until impact
    METEOR_IMPACT,   // pos = ground, param = radius
    FROST_WAVE,      // pos = mouth, dir = look, param = range
    ICE_SPIKE,       // pos = ground, param = height
    ENCASE,
    DOMAIN_CAST,     // on the caster: the hand sign gathering power; dir.x = domain type, param = ticks (-1 = broken)
    DOMAIN_CLOSE,    // pos = centre; dir.x = domain type, param = barrier radius (the dome rises and seals)
    DOMAIN_SHATTER,  // pos = centre; dir.x = domain type, param = radius (the barrier breaks apart)
    DOMAIN_ENTER,    // only to a player pulled in: fade from black; dir.x = domain type
    DOMAIN_CLASH,    // pos = where two domains met
    BARRIER_HIT,     // pos = point on the barrier; dir = outward normal, param = barrier left (0..1)
    VOID_OVERLOAD,   // on a victim of the Infinite Void
    SHADOW_GRAB,     // on a victim seized by the shadows, param = ticks
    SIMPLE_DOMAIN,   // on the user: param 1 = raised, 0 = dropped
    SIMPLE_CUT,
    DOMAIN_TREMOR,   // only to the people inside a domain whose barrier was struck; param = barrier left (0..1)
    RCT,             // on someone channelling Reverse Cursed Technique; param 1 = healing, 2 = burning a curse, 0 = stopped; dir.x = target id (-1 = themselves)
    RCT_AWAKEN,      // on someone who has just awakened Reverse Cursed Technique
    DOMAIN_STANDING, // only to someone arriving near a domain already standing: pos = centre; dir = (type, age), param = radius
    ROUGH_HIT,       // pos = struck body's centre, dir = push direction
    SHUTTER,         // pos = target's feet, dir = the side axis the shutters close along, param = half the gap
    BALL_RUSH,       // pos = hand, dir = look, param = range
    JACKPOT_BURST,   // on the winner, the moment they're back
    JACKPOT_AURA,    // on the winner, every half second; param = ticks left
    GAMBLE_REELS,    // only to those inside: a spin starts; dir = (reel 1, reel 2, reach colour or -1), param = spin
    GAMBLE_QTE,      // only to the caster: drop the ball in the slot; param = reach colour
    GAMBLE_RESULT,   // only to those inside: dir = (reel 3, jackpot 1/0, spin), param = reach colour
    PUPPET_DEPLOY,   // pos = feet; param 1 = it unfolds, -1 = it folds away
    PUPPET_SHOT,     // pos = barrel, dir = to the target, param = length
    PUPPET_BREAK,    // pos = centre: splinters and a dying core
    CANNON_CHARGE,   // on the caster (or a puppet, or a mech with +100), param = charge ticks
    CANNON_BEAM,     // pos = muzzle, dir, param = length (+1000 = the mech's big beam)
    MECH_ASSEMBLE,   // on the mech, param = ticks (or at its feet, param -1 = it comes apart)
    MECH_PUNCH,      // pos = impact, dir = punch direction
    MECH_STOMP,      // pos = feet, param = radius
    MECH_STEP,       // pos = feet
    MECH_WRECK,      // pos = centre
    CRATER,          // pos = centre, dir.x = depth, dir.y = hardest block that breaks, param = radius: blocks thrown out of a crater
    HIT_REACT,       // on the player who was hit, param 0 = light flinch, 1 = heavy
    WORM_WEAR,       // on a player: the Inventory Curse is coiled around them (param 1) or not (0)
    CONFISCATE,      // on the sentenced: param = ticks
    RIKA_ARM,        // on the target: dir = from target to the rift, param = wind-up ticks
    BLOOD_ARROW,     // pos = from, dir = (target id or -1, ticks, index)
    REVOLVER_SHOT,   // on the shooter: dir = eye to where the round stopped, param 1 = Construction
    STANCE_CIRCLE,   // on the holder: param = max ticks + 1000 * kind (0 Miwa, 1 Kusakabe), -1 = drop it
    VIBRASLAP,       // on the striker
    ROT_AURA,        // on the user: param = ticks
    ROT,             // on the rotting: param = stacks
    DODGE,           // on the dodger: dir = movement, param = cooldown ticks
    DODGE_PERFECT,   // on the dodger: an attack slipped (param unused)
    DOMAIN_SWARM,    // on the victim: a school of fish tears through
    DOMAIN_ROOTS,    // on the victim: roots burst up and bind (param = ticks)
    DOMAIN_MAW,      // on the victim: a mouth opens underfoot
    DOMAIN_EMBRACE,  // on the victim: pale hands close round them
    SHRINE_SLASH,    // pos = from, dir = to - from: Dismantle's cut flying out and landing
    SHRINE_CLEAVE,   // on the victim: Cleave's cross of cuts
    FUGA_CHARGE,     // on the caster: the flame bow drawn (param = ticks)
    FUGA_ARROW,      // pos = from, dir = to - from: the arrow in flight (param = flight ticks)
    FUGA_BURST,      // pos: where it lands (param = radius)
    INFINITY_TOGGLE, // on the player: param 1 = raised, 0 = lowered, -1 = shattered, 2 = the faint shimmer while it's up
    INFINITY_BLOCK,  // pos = where it stopped, dir = towards the attacker, param = how hard (0-1)
    CUTSCENE_DOMAIN, // only to a viewer: dir.x = caster entity id, dir.y = DomainType ordinal, dir.z = 1 if barrier-less; param = 1 if the viewer cast it
    IMPACT_FRAME,    // pos: where it happened, param = strength 0-1: a manga-panel flash for a signature hit
    DOMAIN_FIELD,    // pos = centre, dir.x = radius, dir.y = DomainType ordinal, param = ticks left (< 0: it collapses): a Perfected domain with no barrier
    MALEVOLENT_SHRINE, // pos = centre, dir.x = radius, param = ticks: the shrine stands and the cuts rain
    SUKUNA_EMERGE,   // pos: where he tears into the world (param = ticks of build-up)
    ALTAR_RITUAL,    // pos: the altar burning through its offering (param = ticks)
    TAKEOVER_LOOK,   // only to the possessed: dir.x = the entity Sukuna is looking at
    GRANITE_BEAM,    // JJK Additions: pos = start, dir = the whole beam, param = radius
    TAKEOVER_RESIST; // only to the possessed: param = how far they've fought him back (0..1)

    public static FxType byId(int id) {
        FxType[] all = values();
        return id >= 0 && id < all.length ? all[id] : null;
    }
}
