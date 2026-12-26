#!/usr/bin/env python3
"""Pozadia pre koncept zjednodušenej Economy (docs/economy/60): pultík pod plachtou, štyri veľkosti podniku a ulica. REVIEW_SCENE=podnikanie."""
import pathlib, sys

L = []
def cmd(*c): L.extend('CMD ' + x for x in c)
def person(x, z, yaw, prof='none', hand=''): L.append(f'PERSON {x} {z} {yaw} {prof} {hand}'.strip())
def shot(name, x, y, z, yaw, pitch): L.extend([f'LOOK {x} {y} {z} {yaw} {pitch}', f'SHOT podnikanie/{name}'])

def stall(x, z, cloth='orange'):
    """Pultík pod plachtou: prvý podnik."""
    cmd(f'fill {x-3} -61 {z-3} {x+4} -61 {z+4} minecraft:polished_andesite', f'fill {x-2} -61 {z-2} {x+3} -61 {z-1} minecraft:spruce_planks')
    L.append(f'PULT {x} {z}')
    for px in (x - 2, x + 3): cmd(f'fill {px} -60 {z} {px} -58 {z} minecraft:dark_oak_fence', f'fill {px} -60 {z-2} {px} -58 {z-2} minecraft:dark_oak_fence')
    for i in range(-2, 4):
        c = cloth if i % 2 == 0 else 'white'
        cmd(f'fill {x+i} -57 {z-2} {x+i} -57 {z} minecraft:{c}_wool')
    cmd(f'setblock {x-2} -60 {z-1} minecraft:barrel[facing=up]', f'setblock {x+3} -60 {z-1} minecraft:hay_block', f'setblock {x+3} -59 {z-1} minecraft:potted_azure_bluet',
        f'setblock {x+1} -58 {z-1} minecraft:lantern[hanging=true]')

cmd('gamemode spectator @a', 'time set 4000', 'weather clear', 'forceload add -48 -64 200 64')
L.append('WAIT 40')
# námestie: pultík stojí oproti domom
cmd('fill -40 -61 9 60 -61 44 minecraft:polished_andesite', 'fill -40 -61 12 60 -61 13 minecraft:smooth_stone', 'fill 120 -61 14 200 -61 44 minecraft:polished_andesite')
L.extend(['BUILD krajcir1 -20 0 Krajčír Ihla', 'BUILD pekaren1 0 0 Pekáreň U Šimona', 'BUILD restauracia1 22 0 Zlatá lyžica', 'BUILD banka9 44 0 Zlatý dukát',
          'BUILD investicna4 130 0 Dom Magnát', 'BUILD banka4 170 0 Impérium'])
stall(10, 19)
for x in (-1, 21):
    cmd(f'setblock {x} -60 18 minecraft:barrel', f'setblock {x} -59 18 minecraft:potted_red_tulip')
L.append('WAIT 100')
shot('00_prazdny', 10.6, 1.0, 25.6, 180, 7)
person(9.3, 21.3, 175, 'farmer'); person(12.0, 21.9, 160, 'librarian'); person(14.6, 23.2, -75, 'mason', 'bread'); person(6.0, 23.0, 215, 'fletcher')
person(3.5, 15.5, 80, 'shepherd'); person(18.5, 15.0, -60, 'leatherworker', 'bread')
SIGN = 'SIGN 10 19 9 Pekáreň U Šimona'
def busy(name, *look): L.extend(['LOOK ' + ' '.join(map(str, look)), SIGN, f'SHOT podnikanie/{name}'])
L.append('WAIT 60')
busy('01_pultik', 10.6, 1.0, 26.4, 180, 6)
busy('02_pultik_bok', 16.4, 1.4, 26.2, 143, 8)
busy('03_pohlad_predavaca', 10.6, .9, 16.4, 0, 9)
shot('04_pekaren', 0.5, 3.4, 22, 180, 4)
shot('05_restauracia', 22.5, 4.6, 27, 180, 4)
shot('06_banka', 44.5, 7, 36, 180, 4)
shot('07_dom', 130.5, 11, 48, 180, 4)
shot('08_velka', 170.5, 10, 46, 180, 4)
shot('09_ulica', -28, 5, 30, 235, 6)
cmd('time set 12700')
L.append('WAIT 60')
busy('10_vecer', 10.6, 1.0, 26.4, 180, 6)
pathlib.Path(sys.argv[1]).write_text('\n'.join(L) + '\n')
