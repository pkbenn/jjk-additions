"""Ability icons (32x32, original) for the 0.61 techniques. python3 tools/technique_icons.py"""
from PIL import Image, ImageDraw
OUT = 'src/main/resources/assets/jjk/textures/gui/icons/'
O = (18, 16, 26, 255)

def icon(name, draw):
    im = Image.new('RGBA', (32, 32)); draw(ImageDraw.Draw(im))
    src = im.copy(); px = src.load(); out = im.load()   # one-pixel dark outline, so it reads on any background
    for y in range(32):
        for x in range(32):
            if px[x, y][3] == 0 and any(0 <= x+a < 32 and 0 <= y+b < 32 and px[x+a, y+b][3] for a, b in ((1,0),(-1,0),(0,1),(0,-1))): out[x, y] = O
    im.save(OUT + name + '.png')

def kaichi(d):   # a horned head, side on, with a motion streak
    d.polygon([(12,10),(24,13),(27,18),(22,23),(12,22)], fill=(232,212,138)); d.polygon([(18,11),(23,2),(22,13)], fill=(255,250,225))
    d.polygon([(12,10),(24,13),(20,15),(12,14)], fill=(250,236,180)); d.rectangle((20,16,21,17), fill=(60,40,20))
    for y in (13,17,21): d.line((3,y,9,y), fill=(190,160,90), width=1)
def reiki(d):   # a tortoise shell riding a wave
    d.pieslice((7,6,25,24), 180, 360, fill=(70,140,130)); d.arc((7,6,25,24), 180, 360, fill=(130,210,190), width=2)
    for x in (12,16,20): d.line((x,9,x,14), fill=(40,95,92))
    d.rectangle((25,12,28,15), fill=(150,220,180)); d.line((3,19,28,19), fill=(200,240,255), width=2); d.line((6,23,26,23), fill=(110,180,230), width=2); d.line((10,26,22,26), fill=(80,140,210))
def kirin(d):   # a maned guardian mask
    d.ellipse((6,5,26,27), fill=(210,120,50)); d.ellipse((9,8,23,25), fill=(250,226,170)); d.polygon([(14,8),(16,1),(18,8)], fill=(255,250,225))
    d.rectangle((11,14,13,15), fill=(70,30,20)); d.rectangle((19,14,21,15), fill=(70,30,20)); d.line((13,21,19,21), fill=(150,60,40)); d.point((16,18), fill=(150,60,40))
def ryu(d):   # a long body coiled into an S, jaws open
    d.line([(4,27),(12,27),(16,22),(12,17),(16,11),(22,10)], fill=(70,150,120), width=5); d.line([(4,26),(12,26),(15,22),(11,17),(15,10),(22,9)], fill=(150,225,185), width=1)
    d.polygon([(20,5),(29,6),(24,9),(29,14),(20,14)], fill=(100,190,150)); d.line((21,5,18,1), fill=(240,230,190)); d.point((23,7), fill=(255,230,90))
def granite(d):   # a thick beam out of a rough muzzle of stone
    d.polygon([(2,22),(9,30),(29,8),(23,2)], fill=(90,150,230)); d.polygon([(5,24),(8,27),(28,6),(25,4)], fill=(240,248,255))
    d.polygon([(1,20),(6,18),(13,25),(11,31),(3,30)], fill=(130,138,150)); d.line((4,22,9,27), fill=(180,188,200))
def quick(d):   # an open palm's burst
    d.ellipse((10,10,22,22), fill=(90,150,230)); d.ellipse((13,13,19,19), fill=(240,248,255))
    for a, b in (((16,2),(16,7)),((16,25),(16,30)),((2,16),(7,16)),((25,16),(30,16)),((6,6),(9,9)),((23,23),(26,26)),((26,6),(23,9)),((9,23),(6,26))): d.line((*a, *b), fill=(150,200,250), width=2)
def split(d):   # one beam becoming four
    d.rectangle((2,14,10,18), fill=(240,248,255))
    for y in (4,12,20,28): d.line((10,16,17,y,29,y), fill=(90,150,230), width=3); d.line((10,16,17,y,29,y), fill=(220,238,255), width=1)
for n, f in dict(kaichi=kaichi, reiki=reiki, kirin=kirin, ryu=ryu, granite_blast=granite, quick_discharge=quick, split_blast=split).items(): icon(n, f)
