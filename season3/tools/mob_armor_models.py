"""Makes the item models for the mob items that go on armor (item/MobArmor).

Each one is defined once, out of boxes cut from vanilla textures, in the space of the player model like
client/MobPartShapes: the head runs from (-4, -8, -4) to (4, 0, 4) about the neck with the face at -z, and the body
from (-4, 0, -2) to (4, 12, 2). It's written twice from that: fitted to an item slot (models/item/<name>.json), and as
it's worn, one model for each limb it hangs on (models/worn/<name>_<limb>.json, drawn by client/MobArmorLayer).
Also writes the item definitions and assets/minecraft/atlases/blocks.json, which puts the mobs' textures where item
models can use them. Nothing here copies a vanilla texture: the models point at the game's own.

Usage: mob_armor_models.py <mod source root>"""
import json
import math
import pathlib
import sys

import numpy as np

ROOT = pathlib.Path(sys.argv[1]) / 'src/main/resources/assets'
MOD = ROOT / 'mobcraft'
WORN_SCALE = 0.5        # models can only reach 1 block out of their own, so worn ones are made at half size
GLOW = {'block/magma': 12, 'block/copper_bulb_lit': 15, 'block/copper_bulb_lit_powered': 15, 'block/sea_lantern': 15,
        'block/creaking_heart_awake': 10, 'block/torchflower': 5}
HIPS = {'left_leg': 1.9, 'right_leg': -1.9}
FLIP = np.diag([-1., -1., 1.])      # the player model is upside down, item models aren't


def turn(x, y, z):
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return (np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
            @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]))


def angles(m):
    """Back from a turned matrix to the x, y and z angles, in the order the game applies them."""
    y = math.asin(max(-1, min(1, -m[2, 0])))
    if abs(m[2, 0]) < .99999:
        return math.atan2(m[2, 1], m[2, 2]), y, math.atan2(m[1, 0], m[0, 0])
    return math.atan2(-m[1, 2], m[1, 1]), y, 0.


class Joint:
    """A spot boxes hang on. Turning or resizing it takes everything after it along."""

    limb = 'body'

    def __init__(self, out, texture, width, height, at, turned, size):
        self.out, self.texture, self.width, self.height = out, texture, width, height
        self.t, self.m, self.k = np.array(at, float), turned, size

    def size(self, k):
        self.k *= k
        return self

    def rot(self, x, y, z):
        self.m = self.m @ turn(x, y, z)
        return self

    def at(self, x, y, z):
        return Joint(self.out, self.texture, self.width, self.height, self.t + self.m @ (np.array([x, y, z], float) * self.k), self.m.copy(), self.k)

    def box(self, u, v, x, y, z, w, h, d, grow=0, mirror=False, cut=None):
        """A box textured the way entity models are, from its corner (u, v). cut: how many pixels to use, if not its size."""
        return self._add(dict(u=u, v=v, mirror=mirror, cut=cut), (x, y, z, w, h, d), grow)

    def face(self, patch, x, y, z, w, h, d):
        """A box with the same patch of texture (u, v, width, height) on every side."""
        return self._add(dict(patch=patch), (x, y, z, w, h, d), 0)

    def _add(self, how, box, grow):
        self.out.append(dict(how, texture=self.texture, width=self.width, height=self.height, box=box, grow=grow, t=self.t, m=self.m, k=self.k, limb=Joint.limb))
        return self


def part(out, texture, width, height, x, y, z):
    return Joint(out, texture, width, height, (x, y, z), np.eye(3), 1.)


def limb(name):
    Joint.limb = name


def elements(parts, scale, shift, pivot=(0, 0, 0)):
    made, textures = [], {}
    for p in parts:
        key = p['texture'].replace('/', '_')
        textures[key] = 'minecraft:' + p['texture']
        x, y, z, w, h, d = p['box']
        middle = FLIP @ (p['t'] + p['m'] @ (np.array([x + w / 2, y + h / 2, z + d / 2]) * p['k']) - np.array(pivot, float)) * scale + shift
        half = (np.array([w, h, d]) / 2 + p['grow']) * p['k'] * scale
        turned = [math.degrees(a) for a in angles(FLIP @ p['m'] @ FLIP)]

        def cut(a, b, across, down):
            return [a * 16 / p['width'], b * 16 / p['height'], (a + across) * 16 / p['width'], (b + down) * 16 / p['height']]
        if 'patch' in p:
            faces = {side: cut(*p['patch']) for side in ('up', 'down', 'east', 'west', 'north', 'south')}
        else:
            u, v = p['u'], p['v']
            w, h, d = p['cut'] or (w, h, d)
            faces = dict(up=cut(u + d, v, w, d), down=cut(u + d + w, v, w, d), east=cut(u, v + d, d, h), north=cut(u + d, v + d, w, h),
                         west=cut(u + d + w, v + d, d, h), south=cut(u + 2 * d + w, v + d, w, h))
            if p['mirror']:
                faces = {side: [f[2], f[1], f[0], f[3]] for side, f in faces.items()}
                faces['east'], faces['west'] = faces['west'], faces['east']
        element = {'from': [round(float(q), 3) for q in middle - half], 'to': [round(float(q), 3) for q in middle + half],
                   'faces': {side: {'texture': '#' + key, 'uv': [round(q, 4) for q in f]} for side, f in faces.items()
                             if abs(f[0] - f[2]) > 1e-6 and abs(f[1] - f[3]) > 1e-6}}
        if any(abs(a) > .01 for a in turned):
            element['rotation'] = {'origin': [round(float(q), 3) for q in middle], **{axis: round(a, 3) for axis, a in zip('xyz', turned)}}
        if p['texture'] in GLOW:
            element['light_emission'] = GLOW[p['texture']]
        made.append(element)
    return {'textures': {**textures, 'particle': next(iter(textures.values()))}, 'elements': made}


def bounds(parts, view=np.eye(3)):
    corners = []
    for p in parts:
        x, y, z, w, h, d = p['box']
        corners += [view @ (FLIP @ (p['t'] + p['m'] @ (np.array([x + i * w, y + j * h, z + q * d]) * p['k']))) for i in (0, 1) for j in (0, 1) for q in (0, 1)]
    return np.array(corners).min(0), np.array(corners).max(0)


def save(folder, name, model):
    (MOD / 'models' / folder).mkdir(parents=True, exist_ok=True)
    (MOD / 'items' / ('' if folder == 'item' else folder)).mkdir(parents=True, exist_ok=True)
    (MOD / 'models' / folder / f'{name}.json').write_text(json.dumps(model))
    (MOD / 'items' / ('' if folder == 'item' else folder) / f'{name}.json').write_text(
        json.dumps({'model': {'type': 'minecraft:model', 'model': f'mobcraft:{folder}/{name}'}}, indent=2) + '\n')


def item_model(parts, look):
    """Fitted to an item slot, seen from the look angles (down, round)."""
    view = turn(math.radians(look[0]), 0, 0) @ turn(0, math.radians(look[1]), 0)
    low, high = bounds(parts, view)
    longest = float(np.ptp(np.array(bounds(parts)), axis=0).max())
    scale = min(1.5, 30 / longest)
    model = elements(parts, scale, np.array([8, 8, 8]) - np.linalg.inv(view) @ ((low + high) / 2) * scale)
    slot = 15.2 / (max((high - low)[:2]) * scale)
    held = min(1, 18 / (longest * scale))
    pose = lambda rotation, translation, size: {'rotation': rotation, 'translation': translation, 'scale': [round(size, 3)] * 3}
    model['display'] = {'gui': pose([look[0], look[1], 0], [0, 0, 0], slot), 'ground': pose([0, 0, 0], [0, 3, 0], .4 * held),
                        'fixed': pose([0, 180, 0], [0, 0, 0], .75 * held), 'head': pose([0, 0, 0], [0, 12, 0], held)}
    for hand in ('righthand', 'lefthand'):
        model['display']['thirdperson_' + hand] = pose([10, 200, 0], [0, 3, 1], .5 * held)
        model['display']['firstperson_' + hand] = pose([5, 215, 0], [0, 3, 0], .5 * held)
    return model


E = 'entity/'
Q = math.pi / 2
SIDES = (1, -1)
HEAD = ('cat_ears', 'goat_horns', 'parrot_wings', 'wolf_hood', 'ancient_moss', 'nautilus_cap')
LEGS = ('scute_greaves', 'strider_boots', 'woolly_cuffs', 'magma_soles')
ITEMS = {}


def make(name, look=(20, 205)):
    def shape(build):
        parts = []
        limb('head' if name in HEAD else 'body')
        build(lambda *a: part(parts, *a))
        if name in LEGS:
            for p in parts:
                p['limb'] = 'left_leg' if p['t'][0] > 0 else 'right_leg'
        ITEMS[name] = (parts, look)
        return build
    return shape


# --- The shapes ---------------------------------------------------------------------------------

def boot(p,x,z,turn,s):
    T=(E+'strider/strider',64,128); at=lambda t,W,H: p(t,W,H,x,24.1,z).rot(0,turn,0)
    j=at(*T); at('block/magma',16,32).face((0,0,8,6),-2.45,-.8,-5.7,4.9,.8,8.9)                       # a hot sole
    j.box(0,42,-2.5,-2.7,-5.4,5,1.9,8.5,0,False,(4,2,4)); j.box(0,42,-2.5,-3.9,-4.2,5,1.3,7.3,0,False,(4,1,4))   # grey foot, stepping up from the toe
    j.box(0,39,-2.55,-6,-3.2,5.1,2.2,6.4,0,False,(4,2,4)); j.box(0,33,-2.55,-8.9,-3.2,5.1,3,6.4,0,False,(4,3,4))         # shaft, red melting into grey
    j.face((19,3,10,2),-2.75,-10.3,-3.45,5.5,1.6,6.9); j.face((19,6,10,1),-2.65,-9,-3.3,5.3,.5,6.6)                   # thick turned-down cuff
    for i,r in enumerate((-.6,-.1,.4)): j.at(s*2.6,-9.6,.2+i*1.1).size(.24).rot(0,s*-.7,s*(-.9+i*.25)).box(16,33+i*16,0 if s>0 else -12,0,0,12,0,16,0,s<0)
def boots_icon():
    o=[]; f=lambda t,W,H,x,y,z: part(o,t,W,H,x,y,z); boot(f,3.9,1.2,-.2,1); boot(f,-3.9,-1.2,.2,-1); return o
@make('woolly_cuffs',(24,205))
def _(p):
    puffs=((-1.6,-1.7,2.6,.2),(1.5,-1.9,2.9,-.3),(0,-2.1,2.5,.5),(-1.9,.2,2.7,-.4),(1.9,.3,2.5,.3),(-1.3,1.9,2.8,0),(1.4,1.8,2.6,-.5))
    for s in SIDES:
        j=p('block/white_wool',16,16,s*2.7,19.6,0); j.face((2,2,8,5),-2.4,-1.2,-2.4,4.8,2.6,4.8)
        for i,(x,z,w,y) in enumerate(puffs): j.face((i*2,i,3,3),x*s-w/2,y-w/2,z-w/2,w,w,w)
@make('turtle_shell',(18,30))
def _(p): p(E+'turtle/turtle',128,64,0,6,2.8).size(.56).box(7,37,-9.5,-10,0,19,20,6)
@make('cat_ears',(8,198))
def _(p):
    for s in SIDES:
        def ear(t,W=64,H=32): return p(t,W,H,s*3,-8.8,-.4).size(1.12).rot(-.1,s*-.2,s*.18)
        fur=ear(E+'cat/cat_black'); pink=ear('block/pink_concrete_powder',16,16); tuft=ear(E+'cat/cat_tabby')
        n=9
        for i in range(n):
            t=i/n; w=4.9*(1-t)**.8+.35; d=2-.9*t; x=s*.45*t; z=.35*t
            fur.face((20,8+i,4,1),x-w/2,-.62-i*.6,-d/2+z,w,.63,d)
            if 0<i<n-2: iw=w-1.5; pink.face((3,i,4,1),x-iw/2,-.62-i*.6,-d/2+z-.12,iw,.63,.5)
        for i,(x,h) in enumerate(((-1.3,1.5),(-.55,2.3),(.2,1.8),(.95,1.3))): tuft.face((26+i,8,1,3),x*s,-.3-h,-1.25,.6,h,.4)       # pale fur inside
@make('parrot_wings',(12,212))
def _(p):
    T=(E+'parrot/parrot_red_blue',32,32)
    for s in SIDES:
        p('block/gold_block',16,16,s*5.2,-5.6,-1).face((3,3,8,8),-.45,-1.3,-1.3,.9,2.6,2.6)
        for i,(a,L,w) in enumerate(((-.12,5,1.7),(-.42,7.4,1.9),(-.74,8.6,2),(-1.06,8,1.9),(-1.4,6.4,1.7))):          # long feathers, sweeping up and back
            j=p(*T,s*(5.35+i*.1),-5.4,-.8+i*.35).rot(0,0,s*.3).rot(a,0,0); j.face((19+(i%4)*2,16,2,-5),-.22,-L,-w/2,.44,L,w); j.face((21+(i%3)*2,16,1,-1),-.3,-L-.7,-w/2+.35,.4,.8,w-.7)
        for i,(a,L) in enumerate(((-.2,3.4),(-.6,4.2),(-1,4),(-1.35,3.2))):                                                 # short red ones over them
            p(*T,s*(5.75+i*.06),-5.4,-.7+i*.3).rot(0,0,s*.3).rot(a,0,0).face((3+i,12,2,4),-.2,-L,-.85,.4,L,1.7)
@make('goat_horns',(16,205))
def _(p):
    for s in SIDES: p(E+'goat/goat',64,64,s*2.6,-8.4,-1).size(1.1).rot(-.45,0,s*.22).box(12,55,-1,-7,-1,2,7,2)
@make('spinneret',(22,35))
def _(p):
    j=p(E+'spider/spider',64,32,0,11.4,2).size(.6).rot(-.3,0,0).box(0,12,-5,-4,0,10,8,12); j.at(0,1,12).box(0,0,-1.2,-1.2,0,2.4,2.4,1.6,0,False,(3,3,3))
    for r in (.5,-.5,0): p('block/cobweb',16,16,0,13,9.2).rot(0,r,0).face((0,0,16,16),-3,-2,0,6,6,0)
@make('wolf_hood',(14,212))
def _(p):
    T=(E+'wolf/wolf_ashen',64,32); D=(22,8,5,4); X=(44,8,6,5)
    h=p(*T,0,0,0)
    # the wolf's head as a hood over the helmet
    h.face(D,-5.7,-11,-3.4,11.4,3.6,9); h.face((5,1,5,4),-4.4,-12,-2.4,8.8,1.2,7); h.face((4,5,6,3),-4.6,-11.2,-4.6,9.2,3.7,1.4)
    for s in SIDES:
        h.face(X,5.3 if s>0 else -6.1,-7.8,-1.6,.8,7.4,7.2); h.face(D,5.35 if s>0 else -6.15,-7.8,-3.4,.8,3.6,2)
        e=p(*T,s*4,-11.4,.4).rot(-.1,s*-.2,s*.22); e.face(D,-1.5,-2.2,-.7,3,2.6,1.4); e.face(X,-1,-3.4,-.6,2,1.4,1.2); e.face((9,1,1,1),-.8,-2,-.85,1.6,1.8,.4)
        p('block/bone_block_side',16,16,s*1.7,-7.6,-7.9).face((4,4,2,4),-.35,-.1,-.35,.7,1.5,.7); p('block/bone_block_side',16,16,s*2,-7.6,-5.8).face((4,4,2,4),-.3,-.1,-.3,.6,.9,.6)
    m=p(*T,0,-7.4,-4.4); m.face((4,11,3,2),-2.4,-2.7,-4.3,4.8,1.9,4.6); m.face((5,14,3,2),-2.6,-1.1,-4.1,5.2,1.1,4.4); p('block/black_concrete',16,16,0,-7.4,-8.8).face((2,2,4,4),-1,-2.9,-.2,2,1.4,.8)
    h.face(X,-5.5,-7.6,5.3,11,8,.9)
    limb('body')
    # fur round the shoulders
    for i in range(16):
        a=i/16*2*math.pi; x,z=math.cos(a)*6.1,math.sin(a)*3.5; w=3+(i*7%5)*.18; p(*T,x,.7+(i%3)*.35,z).rot((i%3-1)*.25*-math.sin(a),a*0,(i%2-.5)*.35).face(D if i%2 else (29,4,5,4),-w/2,-1.5,-w/2,w,2.9+(i%3)*.5,w)
    # the pelt down the back, and its tail
    for i,(y,w,hh) in enumerate(((1.5,8.6,5),(6,7.2,4.6),(10,5.4,3.6))): p(*T,0,y,3.4+i*.16).rot(.05*i,0,0).face(D if i%2 else X,-w/2,0,-.1,w,hh,1.2)
    p(*T,0,12.8,4.1).rot(.22,0,0).box(9,18,-1.3,0,-.9,2.6,7.4,2.2,0,False,(2,8,2))
    # leather straps and a ring
    for s in SIDES: p('block/brown_terracotta',16,16,0,5,-3.3).rot(0,0,s*.8).face((2,2,12,3),0 if s<0 else -6.4,-.6,-.3,6.4,1.2,.5)
    p('block/iron_block',16,16,0,5,-3.6).face((3,3,6,6),-1.1,-1.1,-.35,2.2,2.2,.7); p('block/brown_terracotta',16,16,0,5,-4).face((3,3,2,2),-.5,-.5,-.1,1,1,.4)
@make('scute_greaves',(14,205))
def _(p):
    for s in SIDES:
        j=p(E+'armadillo/armadillo',64,64,s*2.1,12.6,-2.3)
        for i,(w,g) in enumerate(((4.6,0),(4.3,-.1),(3.9,-.2))): j.at(0,i*2.5,-.5+i*.16).rot(.16,0,0).face((10,11,10,6) if i==0 else (15,33,10,5),-w/2,-.4,-.7,w,3,1.3)
@make('raiders_quiver',(12,38))
def _(p):
    j=p(E+'illager/pillager',64,64,2.6,8.8,3.4).size(.9).rot(0,0,-.42); j.box(0,20,-2.2,-1,-1.4,4.4,7,2.8,0,False,(4,7,4)).box(0,22,-2.5,-1.3,-1.7,5,1.3,3.4,0,False,(4,1,4))
    for i,(x,z,r) in enumerate(((-1.2,-.3,.1),(.2,.5,-.05),(1.2,-.4,-.14))):
        a=p(E+'projectiles/arrow',32,32,0,0,0); a.t=j.t.copy(); a.m=j.m.copy(); a.k=j.k; a=a.at(x,-1,z).rot(0,0,r)
        for t in (0,Q): b=a.at(0,0,0).rot(0,t+.5,0).rot(0,0,Q); b.box(0,0,-6.2,-1.25,0,8,2.5,0,0,False,(8,5,0))

@make('ancient_moss',(24,205))
def _(p):
    j=p('block/moss_block',16,16,0,-9,0); j.face((0,0,11,11),-5.4,-1.1,-5.4,10.8,1.7,10.8)
    for i,(x,z,h,w) in enumerate(((-5.7,-3,3.2,3),(4.6,.5,4,3.4),(-2.5,-5.7,2.6,3),(1.2,-5.7,1.8,2.2),(1.5,4.6,4.4,3),(-3.4,4.6,2.6,2.6),(-5.7,1.8,2.2,2.4),(4.6,-4.4,2,2))):
        side=abs(x)>4.5; j.face((i,2*i%9,3,4),x,.4,z,1.1 if side else w,h,w if side else 1.1)
    for t in (.785,-.785): p('block/torchflower',16,16,.6,-9.8,.6).size(.6).rot(0,t,0).face((0,0,16,16),-8,-16,0,16,16,0)
@make('camel_hump', (18, 32))
def _(p):       # the camel's own hump, stood up against the back
    p(E+'camel/camel',128,128,0,1.2,2.9).size(.78).rot(-Q,0,0).box(74,0,-4.5,-5,0,9,5,11)
@make('strider_boots',(18,212))
def _(p):
    for s in SIDES: boot(p,s*2.56,0,0,s)
@make('magma_soles',(16,212))
def _(p):       # a boot made of a magma cube's slabs, with the core glowing between them
    T=(E+'slime/magmacube',64,64)
    for s in SIDES:
        at=lambda: p(*T,s*2.95,24.1,0)
        for low,tall,wide,front,back in ((-1.1,1.1,5.8,-5.4,3.5),(-3,1.2,5.7,-4.6,3.45),(-4.9,1.2,5.6,-3.6,3.4),(-6.8,1.2,5.8,-3.7,3.5)): at().face((8,0,8,8),-wide/2,low,front,wide,tall,back-front)
        for low,front in ((-1.8,-4.4),(-3.7,-3.4),(-5.6,-3.3)): at().face((28,44,4,4),-2.65,low,front,5.3,.7,3.25-front)
        for e in SIDES: at().face((9,35,2,1),e*1.3-.65,-2.85,-4.72,1.3,.85,.2)
@make('nautilus_cap',(12,232))
def _(p):
    T=(E+'nautilus/nautilus',128,128); j=p(*T,0,-8.2,.3).size(.6)
    j.box(0,0,-7.2,-8.6,-7.4,14.4,8.6,14.8,0,False,(14,10,16)); j.face((18,2,10,10),-5.6,-11,-5.6,11.2,2.6,11.4); j.face((20,3,7,7),-3.4,-12.8,-3,6.8,2,7)
    j.box(0,0,-5.6,-7.4,-9.4,11.2,7,2.2,0,False,(14,10,16)); j.box(0,0,-5.6,-7.4,7.2,11.2,7,2.2,0,False,(14,10,16))
    for i in range(6): p(*T,-3.6+i*1.44,-8.2,-5).rot(-.12,0,0).box(56,72,-.42,0,-.4,.84,1.7+(i*5%3)*.6,.8,0,False,(1,4,1))
@make('storm_coils',(12,30))
def _(p):
    B=lambda t,x,y,z: p('block/'+t,16,16,x,y,z)
    B('cut_copper',0,5.4,3).face((0,0,16,16),-3.4,-4,0,6.8,8,1.4); B('copper_block',0,5.4,4.3).face((3,3,8,8),-1.7,-2,0,3.4,4,.9); B('copper_bulb_lit',0,5.4,5).face((4,4,8,8),-1,-1.2,0,2,2.4,.7)
    for s in SIDES:
        j=B('copper_block',s*2.5,2,4.2).rot(-.12,0,s*.3); j.face((2,2,3,12),-.6,-9,-.6,1.2,10,1.2)
        for i in range(5): k=B('cut_copper' if i%2 else 'exposed_copper',s*2.5,2,4.2).rot(-.12,0,s*.3); w=2.9-i*.22; k.face((0,0,12,4),-w/2,-1-i*1.35,-w/2,w,.8,w)
        k=B('copper_bulb_lit_powered',s*2.5,2,4.2).rot(-.12,0,s*.3); k.face((0,0,16,16),-1.45,-11.6,-1.45,2.9,2.9,2.9)
    # the spark between them
    pts=[(-4.4,-8.3),(-2.8,-9.5),(-1.6,-7.6),(0,-9.3),(1.4,-7.7),(2.9,-9.4),(4.4,-8.3)]
    for (a,b),(c,d) in zip(pts,pts[1:]):
        L=math.hypot(c-a,d-b); j=B('sea_lantern',(a+c)/2,(b+d)/2,5.5).rot(0,0,math.atan2(d-b,c-a)); j.face((6,6,4,4),-L/2-.15,-.25,-.25,L+.3,.5,.5)
@make('phantom_cloak',(10,25))
def _(p):
    for s in SIDES:
        j=p(E+'phantom/phantom',64,64,s*.6,1.2,3.4).size(.82).rot(.06,s*-.12,s*1.12)
        j.at(0,0,0).rot(-Q,0,0).box(23,12,0 if s>0 else -6,-1,-4.5,6,2,9,-.3,s<0)
        j.at(s*5.6,0,0).rot(0,0,s*.3).rot(-Q,0,0).box(16,24,0 if s>0 else -13,-.5,-4.5,13,1,9,-.1,s<0)
@make('ravager_harness',(14,205))
def _(p):
    T=(E+'illager/ravager',128,128)
    for s in SIDES:
        j=p(*T,s*5.9,-.4,0).rot(0,0,s*.2)
        for i,(w,h) in enumerate(((7.4,2.2),(6.4,2),(5,1.6))): j.face((18+i,3+i*2,12,6),-w/2-(.3*i*s),-1.4-i*1.35,-w/2-.1,w,h,w+.2)
        j.face((64,35,24,6),-3.95,.5,-3.95,7.9,1.6,7.9)                                 # iron band round the bottom
        # the horn: thick at the root, sweeping out and forward, then up
        h=j.at(s*1.6,-3.2,-.6).rot(.35,0,s*.75); h.face((74,66,8,7),-1.6,-4,-1.6,3.2,4.6,3.2)
        h=h.at(0,-3.6,0).rot(.4,0,s*-.45); h.face((74,60,8,7),-1.25,-4.2,-1.25,2.5,4.8,2.5)
        h=h.at(0,-3.8,0).rot(.4,0,s*-.45); h.face((75,59,6,5),-.85,-3.4,-.85,1.7,3.8,1.7); h.at(0,-3.2,0).face((76,59,3,3),-.45,-1.6,-.45,.9,1.8,.9)
    p(*T,0,3.2,-3.35).face((50,75,18,16),-2.3,-2.1,-.6,4.6,4.2,.9)                      # the orange plate from its saddle
    for s in SIDES: p(*T,s*2,2.6,-3.3).rot(0,0,s*-.62).face((10,84,12,3),0 if s>0 else -4,-.6,-.25,4,1.2,.4)
@make('creaking_heart',(18,208))
def _(p):
    p('block/creaking_heart_awake',16,16,0,4.6,-3).face((0,0,16,16),-2.6,-2.6,-1.7,5.2,5.2,2)
    p('block/pale_oak_log',16,16,0,4.6,-3).face((0,0,3,16),-3.4,-3.2,-1.3,1,6.4,1.6).face((0,0,3,16),2.4,-3.2,-1.3,1,6.4,1.6).face((0,0,16,3),-3.4,-3.6,-1.4,6.8,1.1,1.7).face((0,0,16,3),-3.4,2.5,-1.4,6.8,1.1,1.7)


def allay(p, k=.62):
    T = (E+'allay/allay', 32, 32)
    at = lambda x, y, z: p(*T, x*k, y*k, z*k).size(k)
    at(0,0,0).box(0,0,-2.5,-5,-2.5,5,5,5).box(0,10,-1.5,0,-1,3,4,2).box(0,16,-1.5,0,-1,3,5,2,.2)
    at(-1.75,.5,0).rot(-.35,0,.25).box(23,0,-.75,-.5,-1,1,4,2)
    at(1.75,.5,0).rot(-.35,0,-.25).box(23,6,-.25,-.5,-1,1,4,2)


def allay_wing(p, turned=0., k=.62):
    p(E+'allay/allay', 32, 32, 0, 0, 0).size(k).rot(0, turned, 0).rot(.3, 0, 0).box(16,14,0,1,0,0,5,8)


@make('little_allay', (12, 205))
def _(p):
    allay(p)
    for s in SIDES:
        allay_wing(lambda t, w, h, x, y, z: p(t, w, h, s*.5*.62, 0, .6*.62), s*.75)


# --- Writing them ------------------------------------------------------------------------------

for name, (parts, look) in ITEMS.items():
    save('item', name, item_model(parts, look))
    if name == 'little_allay':
        continue            # it isn't worn, it flies: see client/AllayFlight
    for where in dict.fromkeys(p['limb'] for p in parts):
        pivot = (HIPS[where], 12, 0) if where in HIPS else (0, 0, 0)
        save('worn', f'{name}_{where}', elements([p for p in parts if p['limb'] == where], WORN_SCALE, np.array([8, 8, 8]), pivot))
save('item', 'strider_boots', item_model(boots_icon(), ITEMS['strider_boots'][1]))   # stood apart, so you can see there are two
apart = [dict(p, t=p['t'] + np.array([1.3, 0, 1.4]) * (1 if p['t'][0] > 0 else -1)) for p in ITEMS['magma_soles'][0]]
save('item', 'magma_soles', item_model(apart, ITEMS['magma_soles'][1]))
for name, build in (('allay', allay), ('allay_wing', allay_wing)):
    parts = []
    build(lambda *a: part(parts, *a))
    save('worn', name, elements(parts, WORN_SCALE, np.array([8, 8, 8])))

atlas = ROOT / 'minecraft/atlases/blocks.json'
sources = json.loads(atlas.read_text())['sources']
known = {s.get('resource') for s in sources}
for texture in sorted({p['texture'] for parts, _ in ITEMS.values() for p in parts if p['texture'].startswith(E)}):
    if 'minecraft:' + texture not in known:
        sources.append({'type': 'minecraft:single', 'resource': 'minecraft:' + texture})
atlas.write_text(json.dumps({'sources': sources}, indent=2) + '\n')
print(len(ITEMS), 'items')
