"""Palica zakladateľa (Signature): 3D model do ruky. Zdroj geometrie; výstup models/item/cane_hand.json.
Textúra item/cane_model.png (32x32) vzniká v gen.py: lak 0..2, striebro 2..6 x 0..4, kryštál 6..14 x 0..8, krídlo 6..13 x 8..16 (v jednotkách UV 0..16).
Spustenie z koreňa repozitára: python3 tools/art/elite/cane.py"""
import json

LAC, SIL, CRY, WING = [0, 0, 2, 16], [2, 0, 6, 4], [6, 0, 14, 8], [6, 8, 13, 16]
els = []


def box(name, a, b, uv, rot=None, glow=0, faces='north south east west up down'):
    e = {'name': name, 'from': a, 'to': b, 'faces': {f: {'uv': uv, 'texture': '#0'} for f in faces.split()}}
    if rot:
        e['rotation'] = rot
    if glow:
        e['light_emission'] = glow
    els.append(e)


def ry(angle, o):
    return {'angle': angle, 'axis': 'y', 'origin': o}


C = 8
box('ferrule', [7.25, 0, 7.25], [8.75, 0.9, 8.75], SIL)
box('ferrule_ring', [7.1, 0.9, 7.1], [8.9, 1.3, 8.9], SIL)
box('shaft', [7.4, 1.3, 7.4], [8.6, 10.6, 8.6], LAC)
box('shaft_facets', [7.4, 1.3, 7.4], [8.6, 10.6, 8.6], LAC, ry(45, [C, 6, C]))
box('band_low', [7.2, 4.2, 7.2], [8.8, 4.5, 8.8], SIL)
box('grip_wrap', [7.25, 8.4, 7.25], [8.75, 9.9, 8.75], [0, 0, 2, 3], ry(45, [C, 9, C]))
box('band_high', [7.15, 9.9, 7.15], [8.85, 10.3, 8.85], SIL)
box('collar', [6.95, 10.6, 6.95], [9.05, 11.1, 9.05], SIL)
box('collar_top', [7.15, 11.1, 7.15], [8.85, 11.6, 8.85], SIL, ry(45, [C, 11, C]))
for i, (dx, dz) in enumerate(((-1, -1), (1, -1), (-1, 1), (1, 1))):          # štyri pazúriky držia kryštál
    x, z = C + dx * 0.95, C + dz * 0.95
    box(f'claw_{i}', [x - 0.22, 11.4, z - 0.22], [x + 0.22, 13.0, z + 0.22], SIL)
box('crystal_base', [7.45, 11.5, 7.45], [8.55, 12.3, 8.55], CRY, ry(45, [C, 12, C]), glow=12)
box('crystal_core', [6.95, 12.3, 6.95], [9.05, 14.5, 9.05], CRY, ry(45, [C, 13, C]), glow=15)
box('crystal_body', [7.15, 12.1, 7.15], [8.85, 14.9, 8.85], CRY, glow=15)
box('crystal_shoulder', [7.35, 14.5, 7.35], [8.65, 15.5, 8.65], CRY, ry(45, [C, 15, C]), glow=15)
box('crystal_tip', [7.65, 15.3, 7.65], [8.35, 16.0, 8.35], CRY, glow=15)
# Strieborné krídla mory po stranách kryštálu: tenké dosky, pánt pri tele, mierne dvihnuté.
els.append({'name': 'wing_east', 'from': [9.0, 11.6, 7.95], 'to': [12.5, 15.6, 8.05], 'rotation': {'angle': 22.5, 'axis': 'z', 'origin': [9.0, 12.4, 8]},
            'faces': {'north': {'uv': [13, 8, 6, 16], 'texture': '#0'}, 'south': {'uv': [6, 8, 13, 16], 'texture': '#0'}}})
els.append({'name': 'wing_west', 'from': [3.5, 11.6, 7.95], 'to': [7.0, 15.6, 8.05], 'rotation': {'angle': -22.5, 'axis': 'z', 'origin': [7.0, 12.4, 8]},
            'faces': {'north': {'uv': [6, 8, 13, 16], 'texture': '#0'}, 'south': {'uv': [13, 8, 6, 16], 'texture': '#0'}}})

model = {'credit': 'REALMS Elite, vlastný model (tools/art/elite/cane.py)', 'texture_size': [32, 32], 'textures': {'0': 'realms_elite:item/cane_model', 'particle': 'realms_elite:item/cane_model'},
         'elements': els,
         'display': {
             # V ruke: zvislo pod dlaňou, kryštál hore, hrot pri zemi (vychádzková palica).
             'thirdperson_righthand': {'rotation': [90, 0, 0], 'translation': [0, -2, -7.5], 'scale': [0.8, 0.8, 0.8]},
             'thirdperson_lefthand': {'rotation': [90, 0, 0], 'translation': [0, -2, -7.5], 'scale': [0.8, 0.8, 0.8]},
             'firstperson_righthand': {'rotation': [-8, 20, 6], 'translation': [1.5, 3.5, 0], 'scale': [0.9, 0.9, 0.9]},
             'firstperson_lefthand': {'rotation': [-8, -20, -6], 'translation': [1.5, 3.5, 0], 'scale': [0.9, 0.9, 0.9]},
             'head': {'translation': [0, 12, 0]}}}
p = 'elite/src/main/resources/assets/realms_elite/models/item/cane_hand.json'
json.dump(model, open(p, 'w'), indent=1)
print(len(els), 'prvkov ->', p)
