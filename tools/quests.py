#!/usr/bin/env python3
"""Generates the Jujutsu Sorcery quest book for FTB Quests, and the hidden milestone advancements it checks.

Writes:
  src/main/resources/jjk_quests/chapters/jjk_*.snbt   (installed into config/ftbquests/quests by FtbQuestsCompat)
  src/main/resources/jjk_quests/index.txt
  src/main/resources/data/jjk/advancement/quest/*.json

Titles and descriptions are written inline (FTB Quests moves them into its lang file on first load).
IDs are hashes of fixed names, so they stay the same between versions and progress carries over.
Bump FtbQuestsCompat.BOOK_VERSION after changing anything here.
"""
import hashlib, json, os, glob

ROOT = os.path.join(os.path.dirname(__file__), '..')
RES = os.path.join(ROOT, 'src/main/resources')
GROUP = '4A4A4B0000000001'

MILESTONES = ["awakened", "grade_3", "grade_2", "grade_1", "special_grade",
              "exorcise_1", "exorcise_10", "exorcise_50", "exorcise_150",
              "finger_1", "finger_5", "finger_10", "finger_15", "finger_20", "rct",
              "perfect_dodge", "black_flash", "site_cleared", "simple_domain", "domain_expansion", "domain_clash",
              "curse_sign_broken", "survived_curse_domain", "takeover_resisted", "altar_ritual", "sukuna_defeated",
              "domain_refined", "domain_perfected", "open_domain", "infinity", "infusion", "reborn"]


def qid(name):
    h = hashlib.md5(('jjk-quest:' + name).encode()).hexdigest().upper()
    return '5' + h[:15]   # leading 5: positive as a signed long, and easy to spot as ours


# ---------------------------------------------------------------- SNBT writer (FTB style)
def snbt(v, ind=0):
    t = '\t'
    if isinstance(v, dict):
        if not v:
            return '{ }'
        lines = ['{']
        for k in sorted(v):
            lines.append(t * (ind + 1) + k + ': ' + snbt(v[k], ind + 1))
        lines.append(t * ind + '}')
        return '\n'.join(lines)
    if isinstance(v, list):
        if not v:
            return '[ ]'
        if all(isinstance(x, str) for x in v):
            return '[\n' + '\n'.join(t * (ind + 1) + snbt(x) for x in v) + '\n' + t * ind + ']'
        return '[\n' + '\n'.join(t * (ind + 1) + snbt(x, ind + 1) for x in v) + '\n' + t * ind + ']'
    if isinstance(v, bool):
        return 'true' if v else 'false'
    if isinstance(v, Long):
        return '%dL' % v
    if isinstance(v, int):
        return str(v)
    if isinstance(v, float):
        return repr(v) + 'd'
    if isinstance(v, str):
        return '"' + v.replace('\\', '\\\\').replace('"', '\\"') + '"'
    raise TypeError(v)


class Long(int):
    pass


# ---------------------------------------------------------------- task and reward helpers
class Q:
    """One quest. Tasks and rewards are added with the helpers below."""
    def __init__(self, key, title, x, y, icon=None, subtitle=None, desc=(), deps=(), optional=False, shape=None, size=None):
        self.key, self.title, self.x, self.y = key, title, x, y
        self.icon, self.subtitle, self.desc, self.deps = icon, subtitle, list(desc), list(deps)
        self.optional, self.shape, self.size = optional, shape, size
        self.tasks, self.rewards = [], []

    def _id(self, kind):
        n = len(self.tasks) if kind == 't' else len(self.rewards)
        return qid('%s/%s%d' % (self.key, kind, n))

    def milestone(self, key, title=None, icon=None):
        t = {'id': self._id('t'), 'type': 'advancement', 'advancement': 'jjk:quest/' + key, 'criterion': ''}
        if title: t['title'] = title
        if icon or self.icon: t['icon'] = {'id': icon or self.icon}
        self.tasks.append(t); return self

    def kill(self, entity, n=1, title=None):
        t = {'id': self._id('t'), 'type': 'kill', 'entity': entity, 'value': Long(n)}
        if title: t['title'] = title
        self.tasks.append(t); return self

    def item(self, item, n=1, title=None):
        t = {'id': self._id('t'), 'type': 'item', 'item': {'id': item, 'count': 1}, 'count': Long(n), 'consume_items': False}
        if title: t['title'] = title
        self.tasks.append(t); return self

    def check(self, title=None):
        t = {'id': self._id('t'), 'type': 'checkmark'}
        if title: t['title'] = title
        self.tasks.append(t); return self

    def xp(self, n):
        self.rewards.append({'id': self._id('r'), 'type': 'jjk:sorcerer_xp', 'xp': n}); return self

    def give(self, item, n=1):
        self.rewards.append({'id': self._id('r'), 'type': 'item', 'item': {'id': item, 'count': n}}); return self

    def nbt(self, chapter):
        d = {'id': qid(chapter + '/' + self.key), 'title': self.title, 'x': float(self.x), 'y': float(self.y),
             'tasks': self.tasks, 'rewards': self.rewards}
        if self.subtitle: d['subtitle'] = self.subtitle
        if self.desc: d['description'] = self.desc
        if self.deps: d['dependencies'] = [qid(dep if '/' in dep else chapter + '/' + dep) for dep in self.deps]
        if self.icon: d['icon'] = {'id': self.icon}
        if self.optional: d['optional'] = True
        if self.shape: d['shape'] = self.shape
        if self.size: d['size'] = float(self.size)
        return d


CHAPTERS = []


def chapter(key, title, icon, subtitle, quests):
    CHAPTERS.append((key, title, icon, subtitle, quests))


# ================================================================ Grade 4
chapter('grade_4', 'Grade 4: First Steps', 'jjk:curse_chitin', ['Learn your technique and exorcise your first curses.'], [
    Q('welcome', 'Welcome, Sorcerer', 0, 0, icon='minecraft:writable_book', shape='gear', size=1.5,
      subtitle='How this book works',
      desc=['Jujutsu sorcerers fight curses with cursed energy. You rise through the grades by exorcising them: &eGrade 4&r up to &dSpecial Grade&r.',
            '',
            'Each chapter of this book covers one grade. Quests finish on their own when you do the thing they ask; claim the rewards here.',
            '',
            '&7Sorcerer XP&r rewards count toward your next grade, the same as XP from exorcisms.']
      ).check('Got it').give('minecraft:torch', 16),
    Q('awakened', 'Your Technique', 2.5, 0, icon='jjk:cursed_spirit_orb', deps=['welcome'],
      subtitle='Every sorcerer is born with one',
      desc=['You were given an innate technique (or a Heavenly Restriction) when you first joined. Your HUD shows which.',
            '',
            '&eR, G, V, B&r use your technique\'s moves, &eX&r opens your domain later on, &eH&r is Reverse Cursed Technique and &eLeft Alt&r dodges. All of them can be rebound in Controls.']
      ).milestone('awakened', 'Have an innate technique or restriction').give('jjk:curse_chitin', 2),
    Q('first_exorcism', 'First Exorcism', 5, 0, icon='minecraft:iron_sword', deps=['awakened'],
      subtitle='Exorcise your first curse',
      desc=['Curses spawn in the dark and around cursed sites.',
            '',
            'You only earn XP for a kill made mostly with jujutsu: your technique or a cursed tool. Finish a curse with a plain sword and it still counts as exorcised, but pays nothing.']
      ).milestone('exorcise_1', 'Exorcise a curse').xp(5).give('minecraft:bread', 8),
    Q('small_fry', 'Small Fry', 7.5, -1.5, icon='jjk:curse_chitin', deps=['first_exorcism'],
      subtitle='The weakest curses',
      desc=['Fly Heads and Gnawing Grubs are Grade 4 curses. They drop &eCurse Chitin&r, the first crafting material.']
      ).kill('jjk:fly_head', 3).kill('jjk:gnawing_grub', 3).give('jjk:curse_chitin', 4),
    Q('dodge', 'Hit and Gone', 7.5, 1.5, icon='minecraft:feather', deps=['first_exorcism'],
      subtitle='Dodge at the last moment',
      desc=['Press &eLeft Alt&r to dodge. Dodge just as an attack lands and it\'s a &dperfect dodge&r: your dodge comes back almost at once.',
            '',
            'Sure-hit attacks inside a domain can\'t be dodged.']
      ).milestone('perfect_dodge', 'Land a perfect dodge').xp(5),
    Q('workbench', 'The Cursed Workbench', 10, -1.5, icon='jjk:cursed_workbench', deps=['small_fry'],
      subtitle='Where cursed tools are made',
      desc=['Cursed tools, armor and talismans are crafted at the &eCursed Workbench&r, not a crafting table. With JEI installed you can look up every recipe.']
      ).item('jjk:cursed_workbench').give('jjk:curse_chitin', 6),
    Q('chitin_armor', 'Chitin Armor', 12.5, -1.5, icon='jjk:chitin_chestplate', deps=['workbench'], optional=True,
      subtitle='The first cursed armor set',
      desc=['Armor made from curses. Every cursed set has a drawback alongside its strength, so read the tooltip before you commit.']
      ).item('jjk:chitin_helmet').item('jjk:chitin_chestplate').item('jjk:chitin_leggings').item('jjk:chitin_boots').give('jjk:cursed_sinew', 2),
    Q('ten_down', 'Ten Down', 10, 1.5, icon='minecraft:skeleton_skull', deps=['dodge'],
      desc=['Keep exorcising. Stronger curses give more XP.']
      ).milestone('exorcise_10', 'Exorcise 10 curses').xp(10),
    Q('grade_3', 'Grade 3 Sorcerer', 12.5, 1.5, icon='jjk:cursed_sinew', deps=['ten_down', 'workbench'], shape='hexagon', size=1.5,
      subtitle='Your cursed energy grows',
      desc=['Each grade adds health, cursed energy and power, and unlocks more of your technique.']
      ).milestone('grade_3', 'Reach Grade 3').give('jjk:cursed_spirit_orb', 2).give('minecraft:golden_apple', 2),
])

# ================================================================ Grade 3
chapter('grade_3', 'Grade 3: Proving Ground', 'jjk:cursed_sinew', ['Tougher curses, cursed sites and your first cursed tool.'], [
    Q('g3_curses', 'Grade 3 Curses', 0, 0, icon='jjk:cursed_sinew', deps=['grade_4/grade_3'],
      subtitle='Lurkers, Weeping Dolls and the Hundred-Eye',
      desc=['These curses hit harder and drop &eCursed Sinew&r.']
      ).kill('jjk:lurker').kill('jjk:weeping_doll').kill('jjk:hundred_eye').give('jjk:cursed_sinew', 4),
    Q('cursed_site', 'Cursed Site', 2.5, -1.5, icon='jjk:veil_talisman', deps=['g3_curses'],
      subtitle='Exorcise a whole site',
      desc=['Cursed sites (ruined shrines, schools, chapels...) are sealed nests of curses. Clear every curse held there and the seal breaks, revealing the site\'s offering.',
            '',
            'Everyone who fought there shares the XP.']
      ).milestone('site_cleared', 'Clear a cursed site').xp(15),
    Q('first_tool', 'Your First Cursed Tool', 2.5, 1.5, icon='jjk:slaughter_demon', deps=['g3_curses'],
      subtitle='A blade that carries cursed energy',
      desc=['Cursed tools hit curses for real and have abilities of their own. The Slaughter Demon is the easiest: two cursed steel ingots and a bound grip. Cursed steel is finished in a &dCursed Crucible&r.',
            '',
            'See the &eCursed Tools&r chapter for the rest.']
      ).item('jjk:slaughter_demon').xp(5),
    Q('black_flash', 'Black Flash', 5, 1.5, icon='minecraft:black_dye', deps=['first_tool'], optional=True,
      subtitle='A distortion in space',
      desc=['Charge &eDivergent Fist&r and land the punch. About one hit in ten becomes a &0&lBlack Flash&r: far more damage, and the strike every sorcerer chases.',
            '',
            '&7Not available to a Heavenly Restriction (Body).']
      ).milestone('black_flash', 'Land a Black Flash').xp(15),
    Q('sinew_armor', 'Sinew Armor', 5, -1.5, icon='jjk:sinew_chestplate', deps=['cursed_site'], optional=True
      ).item('jjk:sinew_helmet').item('jjk:sinew_chestplate').item('jjk:sinew_leggings').item('jjk:sinew_boots').give('jjk:curse_bone', 2),
    Q('fifty', 'Fifty Exorcised', 7.5, 0, icon='minecraft:skeleton_skull', deps=['cursed_site', 'first_tool']
      ).milestone('exorcise_50', 'Exorcise 50 curses').xp(10),
    Q('grade_2', 'Grade 2 Sorcerer', 10, 0, icon='jjk:curse_bone', deps=['fifty'], shape='hexagon', size=1.5,
      desc=['Grade 2 unlocks &eSimple Domain&r for sorcerers whose technique has no domain of its own.']
      ).milestone('grade_2', 'Reach Grade 2').give('jjk:curse_bone', 2).give('minecraft:golden_apple', 3),
])

# ================================================================ Grade 2
chapter('grade_2', 'Grade 2: Sharpening', 'jjk:curse_bone', ['Simple Domain, curses that fight back, and the first finger.'], [
    Q('g2_curses', 'Grade 2 Curses', 0, 0, icon='jjk:curse_bone', deps=['grade_3/grade_2'],
      subtitle='The Glutton, Teke Teke and Rokurokubi',
      desc=['Grade 2 and Grade 1 curses drop &eCurse Bone&r.']
      ).kill('jjk:glutton').kill('jjk:teke_teke').kill('jjk:rokurokubi').give('jjk:curse_bone', 3),
    Q('simple_domain', 'Simple Domain', 2.5, -1.5, icon='minecraft:white_carpet', deps=['g2_curses'], optional=True,
      subtitle='A small circle no sure-hit can cross',
      desc=['If your technique has no domain of its own, &eX&r raises a Simple Domain instead. It blunts sure-hit attacks while you stand in it.']
      ).milestone('simple_domain', 'Raise a Simple Domain').xp(15),
    Q('ossuary_armor', 'Ossuary Armor', 2.5, 1.5, icon='jjk:ossuary_chestplate', deps=['g2_curses'], optional=True
      ).item('jjk:ossuary_helmet').item('jjk:ossuary_chestplate').item('jjk:ossuary_leggings').item('jjk:ossuary_boots').give('jjk:curse_bone', 4),
    Q('first_finger', 'A Rotten Finger', 5, -1.5, icon='jjk:sukuna_finger', deps=['g2_curses'],
      subtitle='Something sealed inside',
      desc=['Strong curses sometimes carry one of &cRyomen Sukuna\'s&r fingers. Eating one makes you stronger... and gives him a chance to take your body.',
            '',
            'See the &cSukuna&r chapter before you eat too many.']
      ).item('jjk:sukuna_finger', title='Find a Sukuna finger').give('jjk:curse_bone', 2),
    Q('grade_1', 'Grade 1 Sorcerer', 7.5, 0, icon='minecraft:nether_star', deps=['g2_curses'], shape='hexagon', size=1.5,
      desc=['Grade 1 unlocks &eDomain Expansion&r, and Reverse Cursed Technique can awaken.']
      ).milestone('grade_1', 'Reach Grade 1').give('jjk:curse_bone', 4).give('minecraft:enchanted_golden_apple', 1),
])

# ================================================================ Grade 1
chapter('grade_1', 'Grade 1: Domains', 'minecraft:nether_star', ['Domain Expansion, Reverse Cursed Technique, and the road to Special Grade.'], [
    Q('g1_curses', 'Grade 1 Curses', 0, 0, icon='jjk:curse_bone', deps=['grade_2/grade_1'],
      subtitle='Kuchisake-onna and Tsuchigumo'
      ).kill('jjk:kuchisake_onna').kill('jjk:tsuchigumo').give('jjk:curse_bone', 4),
    Q('domain', 'Domain Expansion', 2.5, -1.5, icon='minecraft:ender_eye', deps=['g1_curses'], optional=True,
      subtitle='Your innate domain, made real',
      desc=['Press &eX&r and hold the hand sign. If nobody breaks it with a solid hit, your domain closes around everyone nearby and its sure-hit can\'t miss.',
            '',
            '&7Techniques without a domain use Simple Domain instead.']
      ).milestone('domain_expansion', 'Open your Domain Expansion').xp(30),
    Q('clash', 'Domain Clash', 5, -1.5, icon='minecraft:end_crystal', deps=['domain'], optional=True,
      subtitle='Two domains, one space',
      desc=['Open your domain inside someone else\'s. The more refined domain wins: grade, the cursed energy you bring, how desperate you are, your domain\'s mastery and a little luck all count.']
      ).milestone('domain_clash', 'Win a domain clash').xp(30),
    Q('refined', 'A Refined Domain', 5, -3.5, icon='minecraft:amethyst_shard', deps=['domain'], optional=True,
      subtitle='Domains grow by being used',
      desc=['Every domain you open, every second an enemy spends under its sure-hit and every clash you fight perfects it. Each level makes it more refined in a clash, tougher, cheaper, quicker to recover and longer-lasting.',
            '',
            'The HUD shows its level next to your domain.']
      ).milestone('domain_refined', 'Reach Refined domain mastery').xp(20),
    Q('perfected', 'Perfected Domain', 7.5, -3.5, icon='minecraft:amethyst_cluster', deps=['refined'], optional=True, shape='hexagon',
      subtitle='Unrefined, Steady, Refined, Honed, Masterful... Perfected'
      ).milestone('domain_perfected', 'Perfect your domain').xp(30).give('jjk:calamity_core', 1),
    Q('open_domain', 'No Barrier Needed', 10, -3.5, icon='minecraft:echo_shard', deps=['perfected'], optional=True, shape='gear',
      subtitle='A domain without walls',
      desc=['With a Perfected domain, &esneak while you press X&r. It opens without a barrier: no walls to break or to escape through, and its sure-hit reaches twice as far, but it costs half again as much and lasts half as long.',
            '',
            '&7Idle Death Gamble can\'t be opened this way.']
      ).milestone('open_domain', 'Open your domain without a barrier').give('minecraft:nether_star', 1),
    Q('rct', 'Reverse Cursed Technique', 2.5, 1.5, icon='minecraft:glistering_melon_slice', deps=['g1_curses'], optional=True,
      subtitle='Turn cursed energy into healing',
      desc=['It can\'t be taught. At Grade 1 or above, drop below a fifth of your health in a real fight while you still have a third of your cursed energy, and it clicks.',
            '',
            'After that, hold &eH&r to heal.',
            '',
            '&7Not available to a Heavenly Restriction (Body).']
      ).milestone('rct', 'Awaken Reverse Cursed Technique').xp(25),
    Q('hundred_fifty', '150 Exorcised', 5, 1.5, icon='minecraft:wither_skeleton_skull', deps=['g1_curses']
      ).milestone('exorcise_150', 'Exorcise 150 curses').xp(30),
    Q('special_grade', 'Special Grade', 7.5, 0, icon='jjk:calamity_core', deps=['hundred_fifty'], shape='hexagon', size=2,
      subtitle='The strongest there are',
      desc=['Special Grade brings your strongest moves. A sorcerer with the right blood may even awaken the &bSix Eyes&r.']
      ).milestone('special_grade', 'Reach Special Grade').give('jjk:calamity_core', 1).give('minecraft:enchanted_golden_apple', 2),
])

# ================================================================ Special Grade
# The first name only makes the quest id: it stays the pre-0.61 one so that finished quests stay finished.
RENAMED = {'cinder_disaster': 'jogo', 'grove_disaster': 'hanami', 'tide_disaster': 'dagon', 'flesh_disaster': 'mahito'}
DISASTERS = [('cinder_disaster', 'Jogo', 'minecraft:blaze_powder'), ('grove_disaster', 'Hanami', 'minecraft:oak_sapling'),
             ('tide_disaster', 'Dagon', 'minecraft:heart_of_the_sea'), ('flesh_disaster', 'Mahito', 'minecraft:rotten_flesh'),
             ('finger_bearer', 'Finger Bearer', 'jjk:sukuna_finger'), ('rika', 'Rika', 'jjk:rika_ring')]
sg = [Q('sign', 'Break the Sign', 0, -2, icon='minecraft:shield', deps=['grade_1/special_grade'],
        subtitle='Don\'t let it close',
        desc=['Disaster curses open their own domains once they\'re hurt badly. Hit one hard while it\'s making the hand sign and the domain never forms.']
        ).milestone('curse_sign_broken', 'Break a curse\'s hand sign').xp(25),
      Q('survive', 'Inside Their World', 0, 2, icon='minecraft:totem_of_undying', deps=['grade_1/special_grade'],
        subtitle='Live through a curse\'s domain',
        desc=['If a curse\'s domain does close on you: break its barrier from inside, or hold out until it ends. Simple Domain and a domain of your own both help.']
        ).milestone('survived_curse_domain', 'Survive a curse\'s domain').xp(25)]
for i, (eid, name, icon) in enumerate(DISASTERS):
    sg.append(Q(eid, name, 3 + (i % 3) * 2.5, -1.5 if i < 3 else 1.5, icon=icon, deps=['grade_1/special_grade'])
              .kill('jjk:' + RENAMED.get(eid, eid)).give('jjk:calamity_core', 1))
sg.append(Q('infinity', 'Infinity', 11.5, -3, icon='minecraft:heart_of_the_sea', deps=['grade_1/special_grade'], optional=True, shape='circle',
            subtitle='The space that never closes',
            desc=['&bLimitless only.&r Press &eZ&r to raise Infinity: attacks stop just short of you and projectiles hang in the air. It drains cursed energy every second, and every blow it stops costs energy too.',
                  '',
                  'With the &bSix Eyes&r that cost is small. Without them it can be raised from Grade 2, but it burns about five times as fast: a few seconds of shelter, not a way to fight.',
                  '',
                  'What gets through: a domain\'s sure-hit, the Inverted Spear of Heaven, Mahoraga once it adapts, a Black Flash, or simply too much damage too fast, which shatters it.']
            ).milestone('infinity', 'Raise Infinity').xp(10))
sg.append(Q('trophies', 'Trophy Hunter', 11.5, 3, icon='jjk:shrine_fang', deps=[d[0] for d in DISASTERS], optional=True, shape='octagon',
            subtitle='One from each of them',
            desc=['The first time you help exorcise each late-game boss, it leaves you its &6trophy&r, a power that works from anywhere in your inventory, and a permanent boost to your max health and cursed energy.',
                  '',
                  'Everyone who fought it gets their own. Later kills still give calamity cores and a chance at a relic.']
            ).item('jjk:cinder_heart').item('jjk:grove_seed').item('jjk:tide_pearl').item('jjk:flesh_effigy')
            .item('jjk:bearers_shackle').item('jjk:promise_ribbon').item('jjk:shrine_fang').give('jjk:sealed_calamity_core', 1))
sg.append(Q('rebirth', 'Rebirth Seal', 14, 0, icon='jjk:rebirth_seal', deps=['grade_1/special_grade'], optional=True, shape='diamond',
            subtitle='Rewrite your innate technique',
            desc=['Not happy with the technique you were born with? Craft an &dUnbound Rebirth Seal&r at the Cursed Workbench (two sealed calamity cores, two tempered bone frames, ward paper and one of &cSukuna\'s fingers&r), then bind it in a Cursed Crucible: 1500 energy, Grade 1.',
                  '',
                  'Use it to see &ethree techniques&r, drawn with the same odds as when you were born, and take one. The three stay the same until you do, so there\'s no rerolling the offer.',
                  '',
                  '&cThe price:&r you drop a grade, and lose your domain mastery and anything tied to the old technique (tamed shikigami, absorbed curses). Six Eyes, fingers, boss boons and Reverse Cursed Technique stay.']
            ).milestone('reborn', 'Rewrite your technique'))
sg.append(Q('calamity_armor', 'Calamity Armor', 11.5, 0, icon='jjk:calamity_chestplate', deps=[d[0] for d in DISASTERS[:3]], optional=True)
          .item('jjk:calamity_helmet').item('jjk:calamity_chestplate').item('jjk:calamity_leggings').item('jjk:calamity_boots').give('jjk:calamity_core', 2))
chapter('special_grade', 'Special Grade: Disasters', 'jjk:calamity_core', ['Six curses on par with you, each with a domain of its own.'], sg)

# ================================================================ Cursed Tools (side chapter, from the recipes)
# A tool's tier is the strongest part it's made from.
TIERS = [('jjk:chitin_plate', 'Chitin'), ('jjk:cursed_steel_ingot', 'Sinew'), ('jjk:ossified_plate', 'Bone'), ('jjk:sealed_calamity_core', 'Calamity')]
TIER_HINTS = [('jjk:cursed_sinew', 1), ('jjk:sinew_cord', 1), ('jjk:bone_frame', 2), ('jjk:tempered_bone_frame', 3)]
PARTS = {'chitin_plate', 'cursed_twine', 'ward_paper', 'sinew_cord', 'bound_grip', 'raw_cursed_steel', 'cursed_steel_ingot', 'ossified_plate',
         'bone_frame', 'tempered_bone_frame', 'unsealed_core', 'sealed_calamity_core'}
SKIP = {'cursed_workbench', 'cursed_crucible', 'finger_altar', 'unbound_rebirth_seal', 'cursed_spirit_orb', 'veil_talisman'} | PARTS
tools = []
for f in sorted(glob.glob(os.path.join(RES, 'data/jjk/recipe/*.json'))):
    name = os.path.basename(f)[:-5]
    if name in SKIP or any(name.startswith(a) for a in ('chitin_', 'sinew_', 'ossuary_', 'calamity_')):
        continue
    r = json.load(open(f))
    if r['type'] == 'jjk:infusion':
        continue
    used = json.dumps(r.get('key', r.get('ingredients', {})))
    tier = max([i for i, (it, _) in enumerate(TIERS) if it in used] + [t for it, t in TIER_HINTS if it in used] + [0])
    tools.append((tier, name, r['result']['id']))
lang = json.load(open(os.path.join(RES, 'assets/jjk/lang/en_us.json')))
tq = [
    Q('crucible', 'The Cursed Crucible', 0, -3, icon='jjk:cursed_crucible', deps=['grade_4/workbench'], shape='square',
      subtitle='Parts are finished with cursed energy',
      desc=['The stronger parts are finished in a &dCursed Crucible&r. Right-click it with the part, then &ehold right-click&r on it with an empty hand: your cursed energy pours in. Big infusions take more than one bar of energy, so the crucible keeps its progress.',
            '',
            'Each infusion needs a minimum grade. A body with no cursed energy can feed it curse remains instead (right-click with chitin, sinew, bone or a calamity core). Sneak and right-click to take an item back out.']
      ).item('jjk:cursed_crucible').xp(5),
    Q('steel', 'Cursed Steel', 2, -3, icon='jjk:cursed_steel_ingot', deps=['crucible'],
      subtitle='Raw cursed steel, 150 energy, Grade 3',
      desc=['Most Grade 3 and stronger tools are forged from cursed steel: chitin, sinew, iron and gold, finished in the crucible.']
      ).item('jjk:cursed_steel_ingot').xp(5),
    Q('frame', 'Tempered Bone Frame', 4, -3, icon='jjk:tempered_bone_frame', deps=['steel', 'grade_3/grade_2'],
      subtitle='A bone frame, 450 energy, Grade 2',
      desc=['The spine of a Grade 1 tool: curse bone, diamonds and cursed steel.']
      ).item('jjk:tempered_bone_frame').xp(10),
    Q('sealed_core', 'Sealed Calamity Core', 6, -3, icon='jjk:sealed_calamity_core', deps=['frame', 'grade_1/special_grade'], shape='hexagon',
      subtitle='An unsealed core, 1200 energy, Special Grade',
      desc=['A calamity core caged in echo shards and netherite scrap, then sealed with more cursed energy than even a Special Grade holds at once. Grade 1 tools, Calamity armour and the Finger Altar all need one.']
      ).item('jjk:sealed_calamity_core').xp(15),
]
TIER_DEPS = [['grade_4/workbench'], ['steel'], ['steel', 'grade_3/grade_2'], ['frame', 'sealed_core']]
counts = {}
for tier, name, item in sorted(tools):
    col = counts.get(tier, 0); counts[tier] = col + 1
    title = lang.get('item.jjk.' + name, name.replace('_', ' ').title())
    tq.append(Q('tool_' + name, title, col * 1.5, tier * 2.0, icon=item, deps=TIER_DEPS[tier])
              .item(item).xp([3, 5, 8, 10][tier]))
RELICS = ['inverted_spear_of_heaven', 'playful_cloud', 'split_soul_katana', 'chain_of_a_thousand_miles', 'executioner_sword',
          'kamutoke', 'kusakabe_katana', 'death_painting_womb', 'inventory_curse', 'rika_ring']
for i, name in enumerate(RELICS):
    title = lang.get('item.jjk.' + name, name.replace('_', ' ').title())
    tq.append(Q('relic_' + name, title, i * 1.5, 9.0, icon='jjk:' + name, optional=True,
                desc=['Can\'t be crafted. Look for it in the offerings of cursed sites.'] if i == 0 else [])
              .item('jjk:' + name).xp(10))
chapter('cursed_tools', 'Cursed Tools', 'jjk:slaughter_demon',
        ['The top row are the parts the stronger tools are made from. Then rows by tier: Chitin, Sinew, Bone, Calamity. The bottom row are relics found at cursed sites.'], tq)

# ================================================================ Sukuna (side chapter)
chapter('sukuna', 'Ryomen Sukuna', 'jjk:sukuna_finger', ['The King of Curses, in twenty fingers.'], [
    Q('finger_1', 'One Finger', 0, 0, icon='jjk:sukuna_finger', deps=['grade_2/first_finger'],
      subtitle='Power, at a price',
      desc=['Each finger you eat adds cursed energy, health and damage for good. Each one also gives Sukuna a chance to take over your body for a while.']
      ).milestone('finger_1', 'Eat a Sukuna finger').xp(10),
    Q('takeover', 'Fight for Control', 2.5, -1.5, icon='minecraft:iron_bars', deps=['finger_1'],
      subtitle='Take your body back',
      desc=['When Sukuna takes over, he hunts the nearest living thing, friends and pets included. &eMash Jump&r to fill the meter and force him back down.',
            '',
            'The more fingers you\'ve eaten, the longer the meter.']
      ).milestone('takeover_resisted', 'Throw Sukuna off').xp(20),
    Q('finger_5', 'Five Fingers', 2.5, 1.5, icon='jjk:sukuna_finger', deps=['finger_1']
      ).milestone('finger_5', 'Eat 5 fingers').xp(15),
    Q('finger_10', 'Ten Fingers', 5, 1.5, icon='jjk:sukuna_finger', deps=['finger_5']
      ).milestone('finger_10', 'Eat 10 fingers').xp(20),
    Q('finger_15', 'Fifteen Fingers', 7.5, 1.5, icon='jjk:sukuna_finger', deps=['finger_10'], optional=True
      ).milestone('finger_15', 'Eat 15 fingers').xp(25),
    Q('vessel', 'The Vessel', 10, 1.5, icon='minecraft:wither_rose', deps=['finger_15'], optional=True, shape='octagon',
      subtitle='&cHe comes out',
      desc=['Eat the twentieth finger and Sukuna tears his way out of you, at full strength. If he kills you, he takes five fingers back.']
      ).milestone('finger_20', 'Eat all 20 fingers'),
    Q('altar', 'Finger Altar', 5, -1.5, icon='jjk:finger_altar', deps=['takeover', 'special_grade/sign'],
      subtitle='Summon him on purpose',
      desc=['Crafted at the Cursed Workbench. Right-click it with fingers to offer them; at five the ritual begins. Sneak-right-click with an empty hand to take the fingers back first.']
      ).item('jjk:finger_altar'),
    Q('ritual', 'The Ritual', 7.5, -1.5, icon='minecraft:red_candle', deps=['altar']
      ).milestone('altar_ritual', 'Offer five fingers at the altar'),
    Q('king', 'King of Curses', 10, -1.5, icon='minecraft:dragon_head', deps=['ritual'], shape='gear', size=2,
      subtitle='Defeat Ryomen Sukuna',
      desc=['1800 health and three phases: Dismantle and Cleave, then Fuga below 60%, then &4Malevolent Shrine&r below 35%. Break his hand sign or get far away when he casts it.',
            '',
            'Everyone near him when he falls completes this quest.']
      ).milestone('sukuna_defeated', 'Defeat Sukuna').give('jjk:calamity_core', 3).give('minecraft:nether_star', 1),
])


# ---------------------------------------------------------------- write
def main():
    out = os.path.join(RES, 'jjk_quests/chapters')
    os.makedirs(out, exist_ok=True)
    for f in glob.glob(os.path.join(out, '*.snbt')):
        os.remove(f)
    index = []
    total_xp = 0
    known_keys = set()
    for order, (key, title, icon, sub, quests) in enumerate(CHAPTERS):
        for q in quests:
            for t in q.tasks:
                if t['type'] == 'advancement':
                    known_keys.add(t['advancement'].split('/')[-1])
            total_xp += sum(r.get('xp', 0) for r in q.rewards)
        fname = 'jjk_' + key
        ch = {'id': qid('chapter/' + key), 'group': GROUP, 'filename': fname, 'order_index': order, 'title': title,
              'subtitle': sub, 'icon': {'id': icon}, 'default_hide_dependency_lines': False, 'default_quest_shape': '',
              'quest_links': [], 'quests': [q.nbt(key) for q in quests]}
        with open(os.path.join(out, fname + '.snbt'), 'w') as fh:
            fh.write(snbt(ch) + '\n')
        index.append('chapters/' + fname + '.snbt')
    with open(os.path.join(RES, 'jjk_quests/index.txt'), 'w') as fh:
        fh.write('\n'.join(index) + '\n')

    adv = os.path.join(RES, 'data/jjk/advancement/quest')
    os.makedirs(adv, exist_ok=True)
    for f in glob.glob(os.path.join(adv, '*.json')):
        os.remove(f)
    for k in MILESTONES:
        with open(os.path.join(adv, k + '.json'), 'w') as fh:
            json.dump({'criteria': {'done': {'trigger': 'minecraft:impossible'}}}, fh, indent=2)
    missing = known_keys - set(MILESTONES)
    assert not missing, missing
    # every dependency must point at a quest that exists
    ids = {q.nbt(k)['id'] for k, _, _, _, qs in CHAPTERS for q in qs}
    for k, _, _, _, qs in CHAPTERS:
        for q in qs:
            for dep in q.nbt(k).get('dependencies', []):
                assert dep in ids, (k, q.key, dep)
    nq = sum(len(c[4]) for c in CHAPTERS)
    print('%d chapters, %d quests, %d Sorcerer XP in rewards, %d milestones' % (len(CHAPTERS), nq, total_xp, len(MILESTONES)))


if __name__ == '__main__':
    main()
