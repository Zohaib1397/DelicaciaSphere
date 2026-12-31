#!/usr/bin/env python3
"""Draws the Lottie animations both apps play. Run from anywhere: python3 art/animations.py
Everything in a group named "accent" takes the color scheme's color in the app."""
import json
import math
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = [ROOT / 'DelicaciaSphere/Animations', ROOT / 'android/app/src/main/res/raw']
FPS, SIZE = 60, 160
BLUE, WHITE = [0.263, 0.38, 0.933, 1], [1, 1, 1, 1]
CONFETTI = [[1, 0.72, 0.2, 1], [0.95, 0.35, 0.42, 1], [0.2, 0.75, 0.55, 1], [0.35, 0.6, 1, 1]]


def fixed(v): return {'a': 0, 'k': v}


def keys(*frames):
    """(frame, value) pairs, eased in and out."""
    out = []
    for i, (t, v) in enumerate(frames):
        v = v if isinstance(v, list) else [v]
        k = {'t': t, 's': v}
        if i < len(frames) - 1:
            k |= {'o': {'x': [0.4] * len(v), 'y': [0] * len(v)}, 'i': {'x': [0.6] * len(v), 'y': [1] * len(v)}}
        out.append(k)
    return {'a': 1, 'k': out}


def prop(v): return v if isinstance(v, dict) else fixed(v)


def path(d):
    """An SVG path of M, L, C and Z with absolute places."""
    v, i, o, closed = [], [], [], False
    for step, args in re.findall(r'([MLCZ])([^MLCZ]*)', d):
        n = [float(x) for x in re.split(r'[ ,]+', args.strip()) if x]
        if step == 'Z':
            closed = True
        elif step == 'C':
            for a in range(0, len(n), 6):
                x1, y1, x2, y2, x, y = n[a:a + 6]
                o[-1] = [x1 - v[-1][0], y1 - v[-1][1]]
                v.append([x, y]); i.append([x2 - x, y2 - y]); o.append([0, 0])
        else:
            for a in range(0, len(n), 2):
                v.append(n[a:a + 2]); i.append([0, 0]); o.append([0, 0])
    if closed and v[0] == v[-1] and len(v) > 1:
        i[0] = i.pop(); v.pop(); o.pop()
    return {'ty': 'sh', 'nm': 'Path', 'ks': fixed({'c': closed, 'v': v, 'i': i, 'o': o})}


def arc(cx, cy, r, start, end):
    """Degrees, clockwise from the right."""
    parts = math.ceil(abs(end - start) / 90)
    step = math.radians((end - start) / parts)
    k = 4 / 3 * math.tan(step / 4) * r
    v, i, o = [], [], []
    for n in range(parts + 1):
        a = math.radians(start) + step * n
        t = [-math.sin(a) * k, math.cos(a) * k]
        v.append([cx + r * math.cos(a), cy + r * math.sin(a)])
        i.append([-t[0], -t[1]] if n else [0, 0]); o.append(t if n < parts else [0, 0])
    return {'ty': 'sh', 'nm': 'Path', 'ks': fixed({'c': False, 'v': v, 'i': i, 'o': o})}


def ellipse(cx, cy, w, h=None): return {'ty': 'el', 'nm': 'Ellipse', 'p': fixed([cx, cy]), 's': fixed([w, h or w])}
def rect(cx, cy, w, h, r=0): return {'ty': 'rc', 'nm': 'Rect', 'p': fixed([cx, cy]), 's': fixed([w, h]), 'r': fixed(r)}


def group(shapes, paint, name, trim=None):
    end = {'ty': 'tr', 'nm': 'Transform', 'p': fixed([0, 0]), 'a': fixed([0, 0]), 's': fixed([100, 100]), 'r': fixed(0), 'o': fixed(100)}
    trims = [{'ty': 'tm', 'nm': 'Trim', 's': fixed(0), 'e': trim, 'o': fixed(0), 'm': 1}] if trim else []
    return {'ty': 'gr', 'nm': name, 'it': [*shapes, *trims, paint, end]}


def fill(*shapes, color=None, opacity=100):
    return group(shapes, {'ty': 'fl', 'nm': 'Fill', 'c': fixed(color or BLUE), 'o': prop(opacity), 'r': 1}, 'fixed' if color else 'accent')


def line(*shapes, width=6, color=None, opacity=100, trim=None):
    return group(shapes, {'ty': 'st', 'nm': 'Stroke', 'c': fixed(color or BLUE), 'o': prop(opacity), 'w': fixed(width), 'lc': 2, 'lj': 2}, 'fixed' if color else 'accent', trim)


def layer(name, *shapes, pivot=(80, 80), move=None, turn=0, scale=100, opacity=100):
    """Shapes in front come first. Turns and grows around the pivot."""
    if isinstance(scale, (int, float)):
        scale = [scale, scale, 100]
    return {'ty': 4, 'nm': name, 'sr': 1, 'bm': 0, 'st': 0, 'ip': 0, 'ddd': 0, 'shapes': list(shapes),
            'ks': {'a': fixed([*pivot, 0]), 'p': move or fixed([*pivot, 0]), 'r': prop(turn), 's': prop(scale), 'o': prop(opacity)}}


def to(pivot, *frames): return keys(*[(t, [pivot[0] + x, pivot[1] + y, 0]) for t, x, y in frames])
def size(*frames): return keys(*[(t, [s, s, 100]) for t, s in frames])


def ripple(cx, cy, delay, length):
    return layer(f'ripple {delay}', line(ellipse(cx, cy, 60, 18), width=4), pivot=(cx, cy),
                 scale=size((delay, 20), (length, 130)), opacity=keys((delay, 0), (delay + 8, 60), (length, 0)))


HEART = 'M80 112C60 98 44 84 44 67C44 55 53 47 63 47C71 47 77 52 80 58C83 52 89 47 97 47C107 47 116 55 116 67C116 84 100 98 80 112Z'
SOFT = 22


def steam(x, delay, length):
    d = f'M{x} 58C{x - 7} 50 {x + 7} 44 {x} 34'
    return layer(f'steam {x}', line(path(d), width=5), pivot=(x, 46), move=to((x, 46), (delay, 0, 10), (length, 0, -14)),
                 opacity=keys((delay, 0), ((delay + length) // 2, 75), (length, 0)))


animations = {}

# An open box with steam.
animations['orders'] = (120, [
    steam(68, 0, 90), steam(92, 25, 118),
    layer('box', line(path('M50 78L110 78L104 122L56 122Z'), path('M50 78L38 66'), path('M110 78L122 66'), path('M52 92L108 92')), fill(path('M50 78L110 78L104 122L56 122Z'), opacity=SOFT),
          pivot=(80, 122), turn=keys((0, 0), (30, -3), (60, 3), (90, -2), (119, 0))),
])
animations['bell'] = (150, [
    layer('ring left', line(arc(80, 76, 50, 150, 205), width=5), opacity=keys((0, 0), (18, 70), (45, 0), (149, 0))),
    layer('ring right', line(arc(80, 76, 50, -25, 30), width=5), opacity=keys((0, 0), (18, 70), (45, 0), (149, 0))),
    layer('clapper', fill(ellipse(80, 118, 16)), pivot=(80, 44), turn=keys((0, 0), (12, -12), (26, 11), (40, -8), (54, 5), (70, 0), (149, 0))),
    layer('bell', line(path('M80 46C62 46 56 60 56 74C56 92 48 98 46 106L114 106C112 98 104 92 104 74C104 60 98 46 80 46Z'), path('M80 46L80 40')),
          fill(path('M80 46C62 46 56 60 56 74C56 92 48 98 46 106L114 106C112 98 104 92 104 74C104 60 98 46 80 46Z'), opacity=SOFT),
          pivot=(80, 44), turn=keys((0, 0), (10, 15), (24, -13), (38, 9), (52, -5), (66, 0), (149, 0))),
])


def dot(x, delay): return layer(f'dot {x}', fill(ellipse(x, 73, 9)), pivot=(x, 73), move=to((x, 73), (delay, 0, 0), (delay + 14, 0, -9), (delay + 28, 0, 0), (119, 0, 0)))


BUBBLE = 'M52 46L108 46C116 46 122 52 122 60L122 86C122 94 116 100 108 100L78 100L60 116L60 100L52 100C44 100 38 94 38 86L38 60C38 52 44 46 52 46Z'
animations['chat'] = (120, [
    dot(62, 4), dot(80, 14), dot(98, 24),
    layer('bubble', line(path(BUBBLE)), fill(path(BUBBLE), opacity=SOFT), pivot=(60, 116), scale=size((0, 100), (30, 104), (60, 100), (119, 100))),
])
animations['search'] = (150, [
    layer('glass', line(ellipse(74, 74, 48), path('M92 92L114 114'), width=7), line(arc(74, 74, 14, 190, 260), width=4), fill(ellipse(74, 74, 48), opacity=SOFT),
          move=to((80, 80), (0, 0, 0), (35, -14, 8), (75, 12, 10), (110, 8, -12), (149, 0, 0)), turn=keys((0, 0), (35, -8), (75, 6), (149, 0))),
])


def small_heart(x, delay, length):
    return layer(f'small {x}', fill(path(HEART)), move=to((x, 60), (delay, 0, 0), (length, 0, -34)), scale=size((delay, 10), (length, 24)), opacity=keys((delay, 0), (delay + 12, 80), (length, 0)))


animations['heart'] = (120, [
    small_heart(50, 10, 80), small_heart(112, 34, 110),
    layer('heart', line(path(HEART)), fill(path(HEART), opacity=30), scale=size((0, 100), (10, 114), (20, 100), (30, 110), (42, 100), (119, 100))),
])
PIN = 'M80 116C64 96 54 84 54 69C54 54 66 43 80 43C94 43 106 54 106 69C106 84 96 96 80 116Z'
animations['pin'] = (120, [
    layer('pin', line(path(PIN), ellipse(80, 69, 18)), fill(path(PIN), opacity=SOFT), pivot=(80, 116), move=to((80, 116), (0, 0, 0), (22, 0, -18), (44, 0, 0), (56, 0, -6), (68, 0, 0), (119, 0, 0)),
          scale=keys((0, [100, 100, 100]), (22, [98, 104, 100]), (46, [108, 92, 100]), (60, [100, 100, 100]), (119, [100, 100, 100]))),
    ripple(80, 118, 44, 110),
])


def wave(r, delay): return layer(f'wave {r}', line(arc(80, 108, r, 225, 315), width=7), opacity=keys((0, 25), (delay, 25), (delay + 14, 100), (100, 100), (119, 25)))


animations['offline'] = (120, [layer('dot', fill(ellipse(80, 108, 13)), pivot=(80, 108), scale=size((0, 100), (12, 125), (24, 100), (119, 100))), wave(24, 14), wave(43, 30), wave(62, 46)])
ROOF = 'M46 52L114 52L122 72L38 72Z'
animations['shop'] = (140, [
    layer('door', line(path('M88 118L88 94L104 94L104 118')), pivot=(88, 118)),
    layer('window', line(rect(66, 97, 18, 16, 3)), fill(rect(66, 97, 18, 16, 3), opacity=keys((0, 15), (40, 70), (90, 70), (139, 15)))),
    layer('roof', line(path(ROOF), arc(48, 72, 10, 0, 180), arc(69, 72, 10, 0, 180), arc(91, 72, 10, 0, 180), arc(112, 72, 10, 0, 180)), fill(path(ROOF), opacity=30),
          pivot=(80, 72), move=to((80, 72), (0, 0, 0), (30, 0, -5), (60, 0, 0), (139, 0, 0))),
    layer('walls', line(path('M46 82L46 118L114 118L114 82')), pivot=(80, 118)),
])
points = [(80 + r * math.sin(math.radians(a)), 82 - r * math.cos(math.radians(a))) for n, a in enumerate(range(0, 360, 36)) for r in [40 if n % 2 == 0 else 18]]
STAR = 'M' + 'L'.join(f'{x:.2f} {y:.2f}' for x, y in points) + 'Z'
animations['star'] = (130, [layer('star', line(path(STAR)), fill(path(STAR), opacity=30), pivot=(80, 82), turn=keys((0, 0), (45, 72), (129, 72)), scale=size((0, 100), (22, 78), (50, 110), (64, 100), (129, 100)))])
animations['question'] = (130, [
    layer('mark', line(path('M68 66C68 56 74 51 81 51C89 51 94 56 94 63C94 73 81 74 81 84'), width=7), fill(ellipse(81, 97, 9)), pivot=(80, 97), turn=keys((0, 0), (20, -10), (45, 9), (70, 0), (129, 0))),
    layer('bubble', line(path('M80 34C106 34 124 52 124 75C124 98 106 115 80 115C73 115 66 114 60 111L42 118L46 101C39 94 36 85 36 75C36 52 54 34 80 34Z')), fill(ellipse(80, 75, 84, 78), opacity=14)),
])

# A pot on the fire, while the shop prepares the order.
animations['cooking'] = (96, [
    steam(66, 0, 70), steam(84, 18, 94), steam(100, 6, 80),
    layer('lid', line(path('M48 76L118 76'), path('M76 76C76 68 90 68 90 76'), width=6), pivot=(118, 76), turn=keys((0, 0), (12, 5), (24, 0), (36, 6), (50, 0), (62, 4), (74, 0), (95, 0))),
    layer('pot', line(path('M52 84L114 84L110 116C109 120 106 122 102 122L64 122C60 122 57 120 56 116Z'), path('M52 92L42 92'), path('M114 92L124 92')), fill(path('M52 84L114 84L110 116C109 120 106 122 102 122L64 122C60 122 57 120 56 116Z'), opacity=30), pivot=(83, 122)),
])


def wheel(x):
    return [layer(f'spokes {x}', line(path(f'M{x - 7} 114L{x + 7} 114'), path(f'M{x} 107L{x} 121'), width=3), pivot=(x, 114), turn={'a': 1, 'k': [{'t': 0, 's': [0], 'o': {'x': [0], 'y': [0]}, 'i': {'x': [1], 'y': [1]}}, {'t': 59, 's': [354]}]}),
            layer(f'wheel {x}', line(ellipse(x, 114, 24), width=6), pivot=(x, 114))]


def wind(y, delay, width):
    x = 34
    return layer(f'wind {y}', line(path(f'M{x} {y}L{x - width} {y}'), width=4), pivot=(x, y), move=to((x, y), (delay, 8, 0), (delay + 30, -14, 0)), opacity=keys((delay, 0), (delay + 10, 70), (delay + 30, 0)))


# The scooter rides while the order is on its way.
animations['riding'] = (60, [
    wind(66, 0, 16), wind(82, 14, 22), wind(98, 26, 14), *wheel(56), *wheel(116),
    layer('scooter', line(path('M56 100C44 100 42 92 46 88L76 88L82 104L100 104L108 62L98 58'), path('M108 74C116 84 120 92 118 100')), fill(path('M56 102C44 102 42 92 46 88L76 88L82 104Z'), opacity=30),
          fill(rect(56, 70, 32, 28, 5), opacity=100), move=to((80, 80), (0, 0, 0), (15, 0, -2.5), (30, 0, 0), (45, 0, -1.5), (59, 0, 0))),
])

# The order is placed. Plays once.
burst = []
for n in range(12):
    a = math.radians(n * 30 + 10)
    far = 66 if n % 2 else 56
    shape = ellipse(80, 80, 7) if n % 3 else rect(80, 80, 6, 11, 2)
    burst.append(layer(f'confetti {n}', fill(shape, color=CONFETTI[n % 4]), move=to((80, 80), (20, 0, 0), (52, math.cos(a) * far, math.sin(a) * far), (84, math.cos(a) * far * 1.06, math.sin(a) * far + 12)),
                       turn=keys((20, 0), (84, 200)), scale=size((20, 0), (34, 100), (60, 100), (84, 0)), opacity=keys((19, 0), (22, 100), (62, 100), (84, 0))))
animations['success'] = (100, [
    layer('check', line(path('M61 81L75 95L101 68'), width=9, color=WHITE, trim=keys((20, 0), (42, 100))), opacity=keys((19, 0), (20, 100))),
    layer('disc', fill(ellipse(80, 80, 82)), scale=size((0, 0), (20, 112), (32, 96), (42, 100))),
    *burst,
    layer('halo', fill(ellipse(80, 80, 82), opacity=25), scale=size((14, 60), (60, 165)), opacity=keys((13, 0), (14, 100), (60, 0))),
])

for folder in OUT:
    folder.mkdir(parents=True, exist_ok=True)
for name, (length, layers) in animations.items():
    for n, one in enumerate(layers):
        one |= {'ind': n + 1, 'op': length}
    text = json.dumps({'v': '5.9.0', 'fr': FPS, 'ip': 0, 'op': length, 'w': SIZE, 'h': SIZE, 'nm': name, 'ddd': 0, 'assets': [], 'layers': layers},
                      default=str, separators=(',', ':'))
    text = re.sub(r'(\d+\.\d{3})\d+', r'\1', text)
    for folder, file in zip(OUT, (f'{name}.json', f'anim_{name}.json')):
        (folder / file).write_text(text)
print(f'{len(animations)} animations')
