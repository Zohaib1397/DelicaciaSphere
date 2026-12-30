"""The drawings, as SVG. Foods are 100 x 100, drinks 100 x 160, scenes have their own size.

The first list of each drawing holds the words that pick it by name. The longest match wins.
"""
import math

SHADOW = '<ellipse cx="50" cy="90" rx="34" ry="5" fill="#0b1437" opacity="0.08"/>'


def dots(points, r, fills):
    return ''.join(f'<circle cx="{x}" cy="{y}" r="{r}" fill="{fills[i % len(fills)]}"/>' for i, (x, y) in enumerate(points))


def spiral(n, cx, cy, step, sx=1.0, sy=1.0):
    return [(round(cx + math.cos(i * 2.4) * step * math.sqrt(i) * sx, 1), round(cy + math.sin(i * 2.4) * step * math.sqrt(i) * sy, 1)) for i in range(n)]


BOWL = ('<path d="M9 48c0 25 16 41 41 41s41-16 41-41Z" fill="#4361ee"/><path d="M62 87c17-5 29-19 29-39H80c0 19-7 32-18 39Z" fill="#2f49c9"/>'
        '<ellipse cx="50" cy="48" rx="41" ry="14" fill="#dfe6ff"/>')


def sauce(color, light, extra=''):
    return SHADOW + BOWL + (f'<ellipse cx="50" cy="48" rx="35" ry="10.5" fill="{color}"/>'
        f'<path d="M28 48c4-6 16-8 26-6s10 7 1 7-9-3-4-3" fill="none" stroke="{light}" stroke-width="3.2" stroke-linecap="round"/>') + extra


def flecks(color, r=1.5):
    return dots([(30, 52), (39, 43), (47, 54), (58, 53), (66, 45), (73, 50), (56, 41), (24, 47)], r, [color])


def heap(color, light, dark):
    return SHADOW + BOWL + (f'<path d="M15 48c5-19 18-31 35-31s30 12 35 31c-10 11-60 11-70 0Z" fill="{color}"/>'
        f'<path d="M29 36c4-7 10-11 17-12" fill="none" stroke="{light}" stroke-width="4" stroke-linecap="round"/>'
        f'<path d="M85 48c-10 11-60 11-70 0l1-3c14 8 54 8 68 0Z" fill="{dark}"/>')


HEAP = [(26, 46), (36, 49), (47, 51), (58, 50), (69, 48), (76, 45), (32, 38), (43, 41), (54, 42), (65, 39), (38, 30), (49, 32), (60, 31), (45, 23), (55, 23)]


def pile(base, fills, r=6.0):
    return SHADOW + BOWL + f'<path d="M17 47c5-17 17-27 33-27s28 10 33 27c-10 9-56 9-66 0Z" fill="{base}"/>' + dots(HEAP, r, fills)


def grains(base, fills):
    out = SHADOW + BOWL + f'<path d="M17 47c5-17 17-27 33-27s28 10 33 27c-10 9-56 9-66 0Z" fill="{base}"/>'
    for i, (x, y) in enumerate(HEAP + [(29, 43), (52, 47), (72, 41), (41, 36), (61, 36), (51, 27)]):
        out += f'<ellipse cx="{x}" cy="{y}" rx="5.4" ry="2" fill="{fills[i % len(fills)]}" transform="rotate({(i * 47) % 180} {x} {y})"/>'
    return out


def nuts(shape, dark, mid, light):
    out = SHADOW
    for x, y, turn in [(32, 62, -24), (66, 64, 30), (50, 40, 8)]:
        out += (f'<g transform="translate({x} {y}) rotate({turn})"><path d="{shape}" fill="{dark}" transform="translate(0 2.5)"/><path d="{shape}" fill="{mid}"/>'
                f'<path d="M-7-7c-3 4-4 9-3 14" fill="none" stroke="{light}" stroke-width="3" stroke-linecap="round"/></g>')
    return out


def leaf(x, y, turn, size=1.0, color='#3f9a3c', vein='#9bd884'):
    return (f'<g transform="translate({x} {y}) rotate({turn}) scale({size})"><path d="M0-22C14-14 15 6 0 20-15 6-14-14 0-22Z" fill="{color}"/>'
            f'<path d="M0-16V18M0-4l7-5M0-4l-7-5M0 6l7-5M0 6l-7-5" fill="none" stroke="{vein}" stroke-width="1.8" stroke-linecap="round"/></g>')


def herb(color, vein, dark):
    return SHADOW + (f'<path d="M50 88C50 70 49 52 50 34M50 66c-6-8-14-11-20-12M50 60c6-8 14-11 20-12" fill="none" stroke="{dark}" stroke-width="3.5" stroke-linecap="round"/>'
        + leaf(28, 48, -58, 0.95, color, vein) + leaf(72, 42, 58, 0.95, color, vein) + leaf(36, 26, -24, 0.9, color, vein) + leaf(64, 22, 24, 0.9, color, vein) + leaf(50, 20, 0, 0.75, color, vein))


def slices(rind, flesh, centre, seeds=None):
    out = SHADOW
    for x, y in [(36, 62), (66, 60), (50, 34)]:
        out += f'<circle cx="{x}" cy="{y + 2.5}" r="23" fill="#0b1437" opacity="0.10"/><circle cx="{x}" cy="{y}" r="23" fill="{rind}"/><circle cx="{x}" cy="{y}" r="19.5" fill="{flesh}"/><circle cx="{x}" cy="{y}" r="11" fill="{centre}"/>'
        if seeds:
            out += ''.join(f'<ellipse cx="{x}" cy="{y - 9}" rx="1.6" ry="3.2" fill="{seeds}" transform="rotate({a} {x} {y})"/>' for a in range(0, 360, 60))
    return out


def chilli(color, dark, light):
    return SHADOW + (f'<path d="M68 28c14 10 10 34-8 46-14 10-34 14-46 8 20-2 32-12 36-26 3-12 4-26 18-28Z" fill="{color}"/>'
        f'<path d="M73 36c4 12-1 26-14 35-11 8-28 13-40 12 15 4 34 0 46-9 14-10 18-26 8-38Z" fill="{dark}"/>'
        f'<path d="M62 38c-3 6-3 16-7 23" fill="none" stroke="{light}" stroke-width="4" stroke-linecap="round"/>'
        '<path d="M56 30c4-7 16-9 22-2 2 3 0 7-4 6-6-2-10-1-14 1-4 1-6-2-4-5Z" fill="#3f9a3c"/><path d="M70 25c0-6 4-11 10-13" fill="none" stroke="#2f7a31" stroke-width="5" stroke-linecap="round"/>')


def chunk(x, y, turn, color, dark, light):
    s = 'M-20-4c0-10 11-15 22-13 11 1 19 9 17 18-1 10-11 15-22 14-11 0-18-8-17-19Z'
    return (f'<g transform="translate({x} {y}) rotate({turn})"><path d="{s}" fill="{dark}" transform="translate(0 4)"/><path d="{s}" fill="{color}"/>'
            f'<path d="M-12-6c3-5 9-7 15-6" fill="none" stroke="{light}" stroke-width="3.5" stroke-linecap="round"/><path d="M-6 6l8-3M4 8l8-4" fill="none" stroke="{dark}" stroke-width="2.6" stroke-linecap="round"/></g>')


def chunks(color, dark, light):
    return SHADOW + chunk(50, 32, 6, color, dark, light) + chunk(31, 60, -16, color, dark, light) + chunk(68, 62, 20, color, dark, light)


def bread(crust, crumb, light):
    return SHADOW + (f'<path d="M16 40c-6-16 8-26 34-26s40 10 34 26c-2 4-4 5-4 9v30c0 5-3 8-8 8H28c-5 0-8-3-8-8V49c0-4-2-5-4-9Z" fill="{crust}"/>'
        f'<path d="M23 39c-4-11 7-18 27-18s31 7 27 18c-1 4-4 5-4 9v28c0 3-2 5-5 5H32c-3 0-5-2-5-5V48c0-4-3-5-4-9Z" fill="{crumb}"/>'
        f'<path d="M33 34c3-4 8-6 14-6" fill="none" stroke="{light}" stroke-width="4" stroke-linecap="round"/>') + dots([(40, 48), (56, 42), (62, 58), (44, 64), (54, 72), (36, 72)], 1.8, [crust])


def flatbread(color, dark, light):
    return SHADOW + (f'<ellipse cx="50" cy="66" rx="42" ry="18" fill="{dark}"/><ellipse cx="50" cy="62" rx="42" ry="18" fill="{color}"/><ellipse cx="50" cy="50" rx="41" ry="25" fill="{dark}"/><ellipse cx="50" cy="46" rx="41" ry="25" fill="{color}"/>'
        f'<path d="M24 38c6-6 14-9 23-10" fill="none" stroke="{light}" stroke-width="4" stroke-linecap="round"/><g fill="#a9662a"><ellipse cx="34" cy="48" rx="5" ry="3"/><ellipse cx="60" cy="36" rx="5" ry="3"/><ellipse cx="72" cy="50" rx="4.5" ry="3"/><ellipse cx="50" cy="59" rx="5" ry="2.6"/></g>')


def jar(fill, light, label, lid):
    return SHADOW + (f'<path d="M24 34c0-6 4-9 9-9h34c5 0 9 3 9 9v46c0 6-4 9-9 9H33c-5 0-9-3-9-9Z" fill="{fill}"/><path d="M66 25h1c5 0 9 3 9 9v46c0 6-4 9-9 9h-7c4-3 6-6 6-11Z" fill="#0b1437" opacity="0.10"/>'
        f'<rect x="28" y="11" width="44" height="14" rx="4" fill="{lid}"/><rect x="24" y="46" width="52" height="25" fill="{label}"/><path d="M32 33v9" stroke="{light}" stroke-width="4" stroke-linecap="round"/><path d="M50 51c6 5 8 9 8 12a8 8 0 0 1-16 0c0-3 2-7 8-12Z" fill="{fill}"/>')


ALMOND = 'M0-20C13-10 14 9 0 19-14 9-13-10 0-20Z'
CASHEW = 'M-14-10C-10-21 8-21 14-8 19 4 12 18 0 18c-6 0-7-6-2-9 5-2 6-8 2-11-4-2-6 2-10 2-4 0-6-5-4-10Z'
WALNUT = 'M0-18c12-3 20 6 18 17C17 12 9 18 0 18S-17 12-18-1C-20-12-12-21 0-18Z'
PEANUT = 'M-6-18C2-23 12-18 11-9 10-3 8-1 11 5c4 9-3 16-11 16S-14 14-10 5c3-6 1-8 0-13-1-4 1-8 4-10Z'

FOODS = {
    # Vegetables and herbs
    'tomato': (['tomato'], SHADOW + '<path d="M12 50c0-21 16-30 38-30s38 9 38 30-16 37-38 37S12 71 12 50Z" fill="#e23b2e"/><path d="M80 32c5 5 8 11 8 18 0 21-16 37-38 37-9 0-17-3-23-7 33 5 54-16 53-48Z" fill="#c02a20"/><path d="M23 44c2-8 8-13 16-14" fill="none" stroke="#ff9a8c" stroke-width="5" stroke-linecap="round"/><path d="M50 24c-6-8-16-8-22-3 7 0 11 4 13 9 4-2 7-3 9-3s6 1 9 4c1-6 6-10 13-10-6-6-16-5-22 3Z" fill="#3f9a3c"/><path d="M50 25c0-6 1-11 5-14" fill="none" stroke="#2f7a31" stroke-width="4.5" stroke-linecap="round"/>'),
    'caramelised_onion': (['caramelised onion', 'fried onion'], SHADOW + ''.join(f'<path d="M{x} {y}a{r} {r * .62:.1f} 0 1 1 {r * 1.6:.1f} 6" fill="none" stroke="{c}" stroke-width="6.5" stroke-linecap="round"/>' for x, y, r, c in [(14, 58, 20, '#a9601f'), (42, 66, 21, '#c47a2c'), (28, 38, 19, '#d6903d'), (50, 42, 17, '#8f4d17')])),
    'spring_onion': (['spring onion'], SHADOW + '<g fill="none" stroke-linecap="round"><path d="M34 86C36 62 32 36 22 12M42 86c0-26 0-50-4-76M52 86c2-26 8-52 18-74" stroke="#3f9a3c" stroke-width="7"/><path d="M36 86c1-8 1-16 0-22M43 86c0-8 0-16-1-22M51 86c0-8 1-16 3-22" stroke="#e8f3dc" stroke-width="7.5"/></g><rect x="28" y="60" width="32" height="7" rx="3.5" fill="#4361ee"/>'),
    'onion': (['onion'], SHADOW + '<path d="M50 14c4 10 38 14 38 40 0 20-17 33-38 33S12 74 12 54c0-26 34-30 38-40Z" fill="#a0488c"/><path d="M50 26c4 6 27 11 27 29 0 14-12 23-27 23S23 69 23 55c0-18 23-23 27-29Z" fill="#f8e6f3"/><path d="M50 38c3 4 17 8 17 18 0 8-7 14-17 14s-17-6-17-14c0-10 14-14 17-18Z" fill="none" stroke="#c987ba" stroke-width="3.4"/><path d="M50 50c2 2 7 4 7 8s-3 6-7 6-7-2-7-6 5-6 7-8Z" fill="#c987ba"/><path d="M44 87h12l-2 5h-8Z" fill="#d9b98c"/>'),
    'olives': (['olive'], SHADOW + ''.join(f'<g transform="translate({x} {y}) rotate({t})"><ellipse rx="20" ry="16" cy="2.5" fill="#1b1d2a"/><ellipse rx="20" ry="16" fill="#3b3f55"/><ellipse cx="9" rx="6" ry="7" fill="#e2463a"/><path d="M-12-6c3-4 7-6 11-6" fill="none" stroke="#8a90ab" stroke-width="3.4" stroke-linecap="round"/></g>' for x, y, t in [(34, 64, -14), (68, 60, 18), (48, 32, 4)])),
    'broccoli': (['broccoli'], SHADOW + '<path d="M42 54h18l5 28c0 5-6 7-14 7s-15-2-14-7Z" fill="#a5d27a"/><path d="M52 54h8l5 28c0 4-5 6-11 7Z" fill="#83b657"/>' + dots([(26, 48), (40, 38), (60, 36), (75, 47), (50, 24), (33, 28), (67, 26), (50, 50)], 15, ['#3f9a3c', '#4faf49', '#368a35']) + dots([(28, 40), (45, 20), (62, 22), (70, 40), (44, 38), (56, 44)], 3, ['#8fd07a'])),
    'bell_pepper': (['bell pepper', 'capsicum'], SHADOW + '<path d="M50 28c-10-10-36-6-36 18 0 22 14 42 24 41 5 0 7-2 12-2s7 2 12 2c10 1 24-19 24-41 0-24-26-28-36-18Z" fill="#3da348"/><path d="M50 28c10-10 36-6 36 18 0 22-14 42-24 41 10-12 12-42-12-59Z" fill="#2f8a3b"/><path d="M26 40c1-6 5-9 10-10" fill="none" stroke="#a6e29b" stroke-width="5" stroke-linecap="round"/><path d="M50 30c-2-8 0-14 6-19" fill="none" stroke="#2f6f2b" stroke-width="6" stroke-linecap="round"/>'),
    'jalapeno': (['jalape'], slices('#2f8a3b', '#a8d98a', '#d9f0c4', '#f6f2d0')),
    'chilli': (['green chilli', 'green chili'], chilli('#4caf4a', '#37923a', '#b7e8a6')),
    'chilli_oil': (['chilli oil', 'chili oil'], sauce('#d8431f', '#ffb27a', flecks('#7d1d0d', 1.9))),
    'chilli_sauce': (['chilli sauce', 'chili sauce', 'peri peri', 'hot sauce'], sauce('#c92a1d', '#ff8f7c', flecks('#ffd257', 1.4))),
    'red_chilli': (['chilli', 'chili'], chilli('#e23b2e', '#bd281d', '#ffa397')),
    'pickles': (['pickle', 'pickled cucumber', 'achaar'], slices('#6d8f2f', '#b9cf6a', '#d9e6a0', '#f3f3cf')),
    'cucumber': (['cucumber'], slices('#2f8a3b', '#cfeeb4', '#e9f8d9', '#ffffff')),
    'lemon': (['lemon', 'lime'], SHADOW + '<circle cx="50" cy="53" r="37" fill="#d9a400"/><circle cx="50" cy="50" r="37" fill="#ffd02e"/><circle cx="50" cy="50" r="31" fill="#fff6d1"/>' + ''.join(f'<path d="M50 46 41 26c5-4 13-4 18 0Z" fill="#ffdf55" transform="rotate({a} 50 50)"/>' for a in range(0, 360, 60))),
    'potato': (['potato', 'aloo'], SHADOW + '<path d="M14 56c-2-20 14-36 38-34 24 1 38 14 36 34-2 21-18 32-38 31-20 0-34-10-36-31Z" fill="#d9a866"/><path d="M82 36c4 5 6 12 6 20-2 21-18 32-38 31-10 0-19-3-25-8 34 4 58-14 57-43Z" fill="#bd8745"/><path d="M27 44c4-6 10-10 18-11" fill="none" stroke="#f4d7a8" stroke-width="5" stroke-linecap="round"/><g fill="#a06f35"><ellipse cx="42" cy="58" rx="3.4" ry="2.2"/><ellipse cx="60" cy="48" rx="3" ry="2"/><ellipse cx="56" cy="70" rx="3.4" ry="2.2"/></g>'),
    'carrot': (['carrot'], SHADOW + '<path d="M62 30c12 8 8 18-6 32C44 74 26 88 14 88c0-12 12-30 24-43 11-12 16-20 24-15Z" fill="#f58a2c"/><path d="M68 38c3 7-2 15-12 24C44 74 26 88 14 88c20-9 45-30 54-50Z" fill="#d96f17"/><path d="M36 56l8 7M46 45l9 8M27 68l6 6" stroke="#ffc48c" stroke-width="3.4" stroke-linecap="round"/><path d="M62 34C60 22 64 14 70 10M64 34c6-8 14-12 22-11M65 36c8-2 15 0 20 5" fill="none" stroke="#3f9a3c" stroke-width="6" stroke-linecap="round"/>'),
    'garlic': (['garlic'], SHADOW + '<path d="M50 12c1 12 6 16 16 23 13 9 20 19 20 30 0 15-14 23-36 23S14 80 14 65c0-11 7-21 20-30 10-7 15-11 16-23Z" fill="#f6f0ea"/><path d="M50 12c1 12 6 16 16 23 13 9 20 19 20 30 0 15-14 23-36 23 26-16 16-50 0-76Z" fill="#e3d6cc"/><path d="M50 32c-12 12-18 38-10 54M50 32c12 12 18 38 10 54" fill="none" stroke="#c7a8b8" stroke-width="2.8" stroke-linecap="round"/><path d="M42 89h16" stroke="#c9a27c" stroke-width="4" stroke-linecap="round"/>'),
    'ginger': (['ginger'], SHADOW + '<path d="M18 62c-8-8-4-20 6-20 5 0 8 2 12-1 4-4 0-12 6-18s18-4 20 5c2 7-3 12 2 16 5 3 12-1 19 4 9 7 5 21-7 22-8 1-10 2-14 8-6 9-19 11-26 3-4-5-3-9-8-12-3-2-7-3-10-7Z" fill="#dcb071"/><path d="M84 52c4 9-2 17-8 18-8 1-10 2-14 8-6 9-19 11-26 3 14 2 18-8 24-14 8-7 20-3 24-15Z" fill="#bf8f4e"/><path d="M27 50c4 1 8 1 12-1M48 32c3-3 7-3 10-1M66 56c4-1 7-1 10 1" fill="none" stroke="#a97b3f" stroke-width="2.8" stroke-linecap="round"/>'),
    'mushroom': (['mushroom'], SHADOW + '<path d="M38 52h24c-2 10 0 20 4 29 2 6-5 8-16 8s-18-2-16-8c4-9 6-19 4-29Z" fill="#f3e9dd"/><path d="M53 52h9c-2 10 0 20 4 29 2 5-3 7-11 8 3-12 2-26-2-37Z" fill="#ddcdbb"/><path d="M10 50c0-20 17-35 40-35s40 15 40 35c0 8-18 10-40 10S10 58 10 50Z" fill="#b98760"/><path d="M90 50c0 8-18 10-40 10S10 58 10 50c14 5 66 5 80 0Z" fill="#96663f"/><path d="M22 41c4-9 12-15 22-16" fill="none" stroke="#e2bd9d" stroke-width="5" stroke-linecap="round"/>'),
    'avocado': (['avocado'], SHADOW + '<path d="M50 10c14 0 18 14 22 28 4 13 12 18 12 30 0 14-15 21-34 21S16 82 16 68c0-12 8-17 12-30 4-14 8-28 22-28Z" fill="#3c6b2c"/><path d="M50 17c10 0 13 11 17 24 3 12 10 17 10 26 0 11-12 16-27 16s-27-5-27-16c0-9 7-14 10-26 4-13 7-24 17-24Z" fill="#cfe58c"/><path d="M50 24c7 0 9 9 12 20 3 10 8 14 8 22 0 8-9 11-20 11s-20-3-20-11c0-8 5-12 8-22 3-11 5-20 12-20Z" fill="#e8f3b8"/><circle cx="50" cy="61" r="13" fill="#7b4a26"/><path d="M42 58c1-4 4-6 8-6" fill="none" stroke="#b98760" stroke-width="3.4" stroke-linecap="round"/>'),
    'salad': (['salad', 'coleslaw'], SHADOW + BOWL + leaf(28, 38, -40, 1.0, '#62b245', '#c3eaa8') + leaf(46, 30, -10, 1.05, '#4c9f3f', '#a9dc93') + leaf(66, 34, 28, 1.05, '#62b245', '#c3eaa8') + '<circle cx="38" cy="45" r="9" fill="#d9342b"/><circle cx="38" cy="45" r="6" fill="#f2695a"/><circle cx="62" cy="46" r="9" fill="#2f8a3b"/><circle cx="62" cy="46" r="7" fill="#d9f0c4"/><path d="M14 50c12 10 60 10 72 0 0 6-1 10-3 14H17c-2-4-3-8-3-14Z" fill="#4361ee"/>'),
    'lettuce': (['lettuce', 'cabbage', 'spinach', 'palak'], SHADOW + '<path d="M50 88c-24 0-38-12-37-27-6-8 0-18 7-19-1-10 9-17 17-14 4-9 22-9 26 0 8-3 18 4 17 14 7 1 13 11 7 19 1 15-13 27-37 27Z" fill="#62b245"/><path d="M50 86c-14 0-24-9-23-21-3-7 2-13 7-14 1-9 11-13 16-13s15 4 16 13c5 1 10 7 7 14 1 12-9 21-23 21Z" fill="#a5dc7e"/><path d="M50 84V46M50 62l12-9M50 62l-12-9M50 74l12-8M50 74l-12-8" fill="none" stroke="#eafad8" stroke-width="3.2" stroke-linecap="round"/>'),
    'mint_chutney': (['chutney'], sauce('#5da637', '#c8eca6', flecks('#2f6f2b'))),
    'herbs': (['mint', 'coriander', 'basil', 'parsley', 'herb'], herb('#45a244', '#a6e29b', '#2f7a31')),
    'corn': (['corn', 'sweet corn'], pile('#e0a010', ['#ffd23f', '#ffc31f', '#ffdf70'], 6)),
    'peas': (['peas'], pile('#3f8f36', ['#62b245', '#7cc95c', '#4fa03c'], 6.6)),
    # Sauces and dairy
    'cream_cheese': (['cream cheese'], sauce('#fff4dd', '#e8d3a8')),
    'cheese_sauce': (['cheese sauce'], sauce('#ffb52e', '#ffe2a0')),
    'garlic_butter': (['garlic butter'], sauce('#ffe07a', '#fff6cf', flecks('#4c9f3f'))),
    'chocolate_sauce': (['chocolate sauce'], sauce('#5a2d1b', '#a4694c')),
    'soy_sauce': (['soy sauce'], sauce('#2b1a17', '#7d5a50')),
    'gravy': (['gravy', 'curry'], sauce('#a85a22', '#dc9a58', flecks('#4c9f3f'))),
    'raita': (['raita', 'garlic sauce', 'garlic mayo'], sauce('#fbfbf4', '#d8dccb', flecks('#4c9f3f'))),
    'ketchup': (['ketchup', 'tomato ketchup', 'tomato sauce'], sauce('#d42a20', '#ff9285')),
    'house_sauce': (['house sauce', 'burger sauce'], sauce('#f08a5d', '#ffd0b5', flecks('#b5432a'))),
    'hummus': (['hummus', 'tahini'], sauce('#e6c48c', '#fff0d0', '<ellipse cx="58" cy="48" rx="9" ry="3" fill="#c9821f"/>' + flecks('#b5432a', 1.3))),
    'mayonnaise': (['mayo', 'cream', 'yogurt', 'yoghurt', 'dahi', 'sauce'], sauce('#fffaf0', '#e5d9bf')),
    'milk': (['milk'], SHADOW + '<path d="M38 12h24v10l10 16v44c0 5-3 7-7 7H35c-4 0-7-2-7-7V38l10-16Z" fill="#dfe6ff"/><path d="M28 48h44v34c0 5-3 7-7 7H35c-4 0-7-2-7-7Z" fill="#ffffff"/><path d="M62 48h10v34c0 5-3 7-7 7h-7c3-2 4-5 4-8Z" fill="#c9d4f7"/><rect x="35" y="9" width="30" height="10" rx="3.5" fill="#4361ee"/><path d="M36 58v18" stroke="#c9d4f7" stroke-width="4" stroke-linecap="round"/>'),
    'butter': (['butter', 'makhan'], SHADOW + '<path d="M8 74h84l-6 10c-1 2-3 3-5 3H19c-2 0-4-1-5-3Z" fill="#c9d4f7"/><path d="M18 46 34 34h50v28L70 74H18Z" fill="#ffd84f"/><path d="M18 46h52v28H18Z" fill="#ffe486"/><path d="M70 46l14-12v28L70 74Z" fill="#eebc2b"/><path d="M34 46v28M50 46v28" stroke="#f3cd55" stroke-width="2.6"/>'),
    'cheese_slice': (['cheddar slice', 'cheese slice'], SHADOW + '<path d="M50 18 90 46 50 78 10 46Z" fill="#e59a10" transform="translate(0 5)"/><path d="M50 18 90 46 50 78 10 46Z" fill="#ffc234"/><path d="M50 26 24 45" stroke="#ffe08f" stroke-width="4.5" stroke-linecap="round"/>'),
    'mozzarella': (['mozzarella', 'feta', 'feta cheese', 'paneer'], SHADOW + ''.join(f'<g transform="translate({x} {y})"><path d="M-17-6 0-15l17 9v18L0 21l-17-9Z" fill="#fffdf5"/><path d="M0 3l17-9v18L0 21Z" fill="#dcd8c6"/><path d="M-17-6 0 3v18l-17-9Z" fill="#efebdb"/></g>' for x, y in [(32, 62), (68, 62), (50, 34)])),
    'cheese': (['cheese', 'cheddar', 'parmesan'], SHADOW + '<path d="M10 52 72 20c12 4 18 14 18 28v4Z" fill="#ffd257"/><path d="M10 52h80v32H10Z" fill="#ffb91f"/><path d="M10 52h80v5H10Z" fill="#ffe08f"/><g fill="#e59a10"><circle cx="28" cy="70" r="6"/><circle cx="54" cy="66" r="4.5"/><circle cx="72" cy="75" r="6"/><ellipse cx="66" cy="38" rx="6" ry="4"/></g>'),
    'boiled_egg': (['boiled egg'], SHADOW + ''.join(f'<g transform="translate({x} {y}) rotate({t})"><path d="M0-25C14-25 21-6 21 4c0 12-9 19-21 19S-21 16-21 4c0-10 7-29 21-29Z" fill="#dfe3ee" transform="translate(0 3)"/><path d="M0-25C14-25 21-6 21 4c0 12-9 19-21 19S-21 16-21 4c0-10 7-29 21-29Z" fill="#ffffff"/><circle cy="4" r="11" fill="#ffb91f"/><path d="M-6 1c1-3 3-4 6-4" fill="none" stroke="#ffe08f" stroke-width="3" stroke-linecap="round"/></g>' for x, y, t in [(33, 48, -14), (68, 56, 16)])),
    'fried_egg': (['fried egg', 'omelette'], SHADOW + '<path d="M22 30c10-16 26-8 36-10s26 0 28 18-8 18-6 28-8 22-24 18-18 2-30-2-16-14-12-24 0-16 8-28Z" fill="#dfe3ee" transform="translate(0 3)"/><path d="M22 30c10-16 26-8 36-10s26 0 28 18-8 18-6 28-8 22-24 18-18 2-30-2-16-14-12-24 0-16 8-28Z" fill="#ffffff"/><circle cx="50" cy="51" r="17" fill="#f59a16"/><circle cx="50" cy="49" r="17" fill="#ffb91f"/><path d="M41 45c2-4 5-6 10-6" fill="none" stroke="#ffe6a8" stroke-width="4" stroke-linecap="round"/>'),
    'egg': (['egg'], SHADOW + '<path d="M50 10c18 0 32 26 32 46 0 19-13 32-32 32S18 75 18 56c0-20 14-46 32-46Z" fill="#f2c9a0"/><path d="M66 20c10 10 16 25 16 36 0 19-13 32-32 32-7 0-13-2-18-5 32-4 42-34 34-63Z" fill="#dba877"/><path d="M31 46c2-9 6-16 12-21" fill="none" stroke="#fff0e0" stroke-width="5" stroke-linecap="round"/>'),
    # Meat and fish
    'drumstick': (['chicken piece', 'wings', 'chicken wings', 'drumstick', 'chicken leg'], SHADOW + '<path d="M58 60 78 80" stroke="#f7efe3" stroke-width="11" stroke-linecap="round"/><circle cx="83" cy="78" r="7" fill="#f7efe3"/><circle cx="76" cy="85" r="7" fill="#f7efe3"/><path d="M12 38c0-16 14-26 30-24 18 2 28 16 26 32-2 14-12 22-22 21C28 66 12 54 12 38Z" fill="#b8651f"/><path d="M12 36c0-15 14-24 29-22 17 2 27 15 25 30-2 13-11 20-21 19C28 61 12 51 12 36Z" fill="#dd8f36"/><path d="M23 34c2-7 8-11 15-11" fill="none" stroke="#f8c878" stroke-width="5" stroke-linecap="round"/><path d="M40 44l9-3M34 52l8-3M50 52l7-4" stroke="#b8651f" stroke-width="3" stroke-linecap="round"/>'),
    'grilled_chicken': (['tikka', 'chicken tikka', 'grilled chicken'], chunks('#d9662b', '#a8431a', '#ffb27a')),
    'chicken': (['chicken', 'nugget', 'fillet'], chunks('#e8ab55', '#c07f2d', '#fbdca4')),
    'patty': (['patty', 'kebab'], SHADOW + '<ellipse cx="50" cy="60" rx="40" ry="22" fill="#4d2614"/><ellipse cx="50" cy="51" rx="40" ry="22" fill="#7a4022"/><path d="M26 44l34 20M38 36l34 20M20 54l22 13" stroke="#4d2614" stroke-width="4" stroke-linecap="round"/><path d="M28 40c5-3 11-5 18-5" fill="none" stroke="#b06a42" stroke-width="3.6" stroke-linecap="round"/>'),
    'mince': (['mince', 'keema'], pile('#6a331d', ['#8f4a2a', '#a65f3a', '#7a3d22'], 6.4)),
    'pepperoni': (['pepperoni', 'salami'], SHADOW + ''.join(f'<circle cx="{x}" cy="{y + 3}" r="22" fill="#8d2015"/><circle cx="{x}" cy="{y}" r="22" fill="#b9321f"/><circle cx="{x}" cy="{y}" r="18.5" fill="#db5238"/>' + dots([(x - 8, y - 6), (x + 6, y - 9), (x + 9, y + 5), (x - 4, y + 8), (x - 12, y + 4)], 2.6, ['#f6a48e']) for x, y in [(34, 62), (68, 60), (50, 33)])),
    'sausage': (['sausage', 'hot dog'], SHADOW + '<path d="M18 66c14 8 44-2 58-28" fill="none" stroke="#8d2f1d" stroke-width="24" stroke-linecap="round"/><path d="M18 62c14 8 44-2 58-28" fill="none" stroke="#c9533a" stroke-width="22" stroke-linecap="round"/><path d="M24 55c12 2 30-5 40-18" fill="none" stroke="#f0a08c" stroke-width="4.5" stroke-linecap="round"/>'),
    'meat': (['beef', 'mutton', 'lamb', 'meat'], SHADOW + '<path d="M14 48c-4-20 16-34 38-30 24 3 38 16 35 34-3 20-20 20-30 28-9 7-24 8-29-3-4-9-11-14-14-29Z" fill="#8e2b26"/><path d="M15 44c-4-18 16-30 37-27 22 3 35 14 33 31-3 18-19 18-29 26-9 6-22 7-27-3-4-8-11-13-14-27Z" fill="#cf4f46"/><path d="M26 42c-2-9 10-16 23-15 15 2 25 9 24 19-2 10-13 11-20 17-5 4-13 4-16-3-3-6-9-9-11-18Z" fill="none" stroke="#f4b9b0" stroke-width="3.6"/><circle cx="50" cy="44" r="9" fill="#fff4ea"/><circle cx="50" cy="44" r="4.5" fill="#e2c0a8"/>'),
    'prawn': (['prawn', 'shrimp'], SHADOW + '<path d="M70 24C44 10 14 28 18 56c3 20 22 30 40 24 4-2 4-8 0-9-14-3-20-12-18-22 2-9 12-14 24-11 10 2 16-9 6-14Z" fill="#f58a5e"/><path d="M58 80c4-2 4-8 0-9-14-3-20-12-18-22 0-2 1-4 2-5-12 6-14 26 16 36Z" fill="#dc6a3d"/><path d="M52 19c0 7-2 13-6 18M34 24c3 6 6 11 8 17M21 42c7 0 13 2 19 5M22 66c6-4 12-7 20-7" fill="none" stroke="#ffd2bd" stroke-width="3.4" stroke-linecap="round"/><path d="M58 76l18-7M58 77l18 6" stroke="#f58a5e" stroke-width="7" stroke-linecap="round"/><circle cx="66" cy="29" r="2.8" fill="#30302f"/>'),
    'salmon': (['salmon', 'fish', 'tuna'], SHADOW + '<path d="M12 42C28 24 66 20 88 34c-2 22-16 42-34 48C34 82 16 66 12 42Z" fill="#e06a45"/><path d="M12 38C28 20 66 16 88 30c-2 22-16 42-34 48C34 78 16 62 12 38Z" fill="#ff936b"/><path d="M26 33c4 16 14 30 28 38M42 26c4 14 13 28 26 36M60 23c3 11 10 20 19 26" fill="none" stroke="#ffd0ba" stroke-width="4" stroke-linecap="round"/>'),
    # Grains, bread and sweets
    'brown_rice': (['brown rice'], grains('#a87440', ['#d1a06a', '#c08a50', '#e0b887'])),
    'rice': (['rice', 'biryani', 'pulao'], grains('#d8d4c4', ['#ffffff', '#f6f2e4', '#e9e4d2'])),
    'chickpeas': (['chickpea', 'chana'], pile('#b9843c', ['#eac07c', '#dcae66', '#f3d199'], 7)),
    'lentils': (['lentil', 'daal', 'dal'], pile('#241f1d', ['#4a423e', '#3a332f', '#5b524d'], 5.4)),
    'chocolate_chips': (['chocolate chip'], pile('#3a1b10', ['#6b3823', '#54291a', '#7d4730'], 6)),
    'raisins': (['raisin'], pile('#3c1e24', ['#6b3340', '#54262f', '#7f4452'], 6)),
    'seeds': (['sesame', 'seed'], grains('#cfae74', ['#fff1cf', '#f2dba8', '#5b4a35'])),
    'croutons': (['crouton'], SHADOW + ''.join(f'<g transform="translate({x} {y}) rotate({t})"><rect x="-14" y="-11" width="28" height="28" rx="5" fill="#b8712a"/><rect x="-14" y="-14" width="28" height="28" rx="5" fill="#e8ab55"/><rect x="-9" y="-9" width="18" height="18" rx="4" fill="#f8d79a"/></g>' for x, y, t in [(31, 62, -12), (68, 63, 14), (50, 31, 6)])),
    'gram_flour': (['gram flour', 'besan'], heap('#f0c75a', '#fff0bd', '#d5a531')),
    'flour': (['flour', 'whole wheat flour', 'milk powder', 'maida'], heap('#f7f1e4', '#ffffff', '#ddd3bd')),
    'semolina': (['semolina', 'bread crumbs', 'breadcrumbs'], heap('#e9c987', '#fff0cf', '#c9a159')),
    'sugar': (['sugar', 'salt'], SHADOW + ''.join(f'<g transform="translate({x} {y})"><path d="M-16-7 0-15l16 8v17L0 18l-16-8Z" fill="#ffffff"/><path d="M0 1l16-8v17L0 18Z" fill="#c9d4f7"/><path d="M-16-7 0 1v17l-16-8Z" fill="#e6ecff"/></g>' for x, y in [(33, 64), (67, 64), (50, 38)])),
    'cocoa': (['cocoa'], heap('#7a4527', '#b98760', '#54291a')),
    'black_pepper': (['black pepper'], pile('#2b2927', ['#4d4a47', '#3b3836', '#66625e'], 4.4)),
    'spices': (['masala', 'spice', 'cardamom', 'cumin', 'turmeric'], heap('#dc6b1f', '#ffc08a', '#b14e10')),
    'almonds': (['almond', 'badam'], nuts(ALMOND, '#8a4a1f', '#c47a3c', '#ecb983')),
    'cashews': (['cashew', 'kaju'], nuts(CASHEW, '#c99b56', '#f3d199', '#fff0d0')),
    'walnuts': (['walnut'], nuts(WALNUT, '#7d4a22', '#b87a42', '#e3b27e')),
    'peanuts': (['peanut'], nuts(PEANUT, '#a66f33', '#dcae66', '#f8dcae')),
    'pistachio': (['pistachio', 'pista', 'nuts'], nuts(ALMOND, '#b99a6a', '#9ccc62', '#dff2b8')),
    'chocolate': (['chocolate', 'brownie'], SHADOW + '<g transform="rotate(-8 50 50)"><rect x="18" y="17" width="64" height="70" rx="6" fill="#3a1b10"/><rect x="18" y="13" width="64" height="70" rx="6" fill="#6b3823"/><g fill="#84492f"><rect x="24" y="19" width="24" height="17" rx="3"/><rect x="52" y="19" width="24" height="17" rx="3"/><rect x="24" y="40" width="24" height="17" rx="3"/><rect x="52" y="40" width="24" height="17" rx="3"/></g><path d="M18 60h64v17c0 4-2 6-6 6H24c-4 0-6-2-6-6Z" fill="#4361ee"/><path d="M18 60h64v6H18Z" fill="#dfe6ff"/></g>'),
    'strawberry': (['strawberr'], SHADOW + '<path d="M50 88C30 82 12 58 16 40c3-14 20-18 34-10 14-8 31-4 34 10 4 18-14 42-34 48Z" fill="#e8344a"/><path d="M80 32c3 2 4 5 4 8 4 18-14 42-34 48 20-14 32-34 30-56Z" fill="#c4213a"/><g fill="#ffd98a"><ellipse cx="34" cy="46" rx="1.8" ry="3"/><ellipse cx="50" cy="44" rx="1.8" ry="3"/><ellipse cx="66" cy="46" rx="1.8" ry="3"/><ellipse cx="42" cy="58" rx="1.8" ry="3"/><ellipse cx="58" cy="58" rx="1.8" ry="3"/><ellipse cx="50" cy="71" rx="1.8" ry="3"/></g><path d="M50 32c-8 6-18 4-22-4 6 0 8-6 14-8 3-1 6 0 8 2 2-2 5-3 8-2 6 2 8 8 14 8-4 8-14 10-22 4Z" fill="#3f9a3c"/><path d="M50 22V11" stroke="#2f7a31" stroke-width="4.5" stroke-linecap="round"/>'),
    'noodles': (['noodle', 'chow mein'], SHADOW + BOWL + '<g fill="none" stroke="#f4c75c" stroke-width="5" stroke-linecap="round"><path d="M20 48c4-14 20-20 34-16s22 12 24 16"/><path d="M28 50c4-10 16-14 26-10s12 8 14 11" stroke="#ffe19a"/><path d="M24 42c10-14 36-16 50-2" stroke="#e0a53c"/><path d="M38 50c2-6 10-8 16-5" stroke="#f4c75c"/></g><path d="M62 38 86 8M69 41 94 13" stroke="#8a4a1f" stroke-width="4" stroke-linecap="round"/>'),
    'pita': (['pita', 'pita bread', 'paratha', 'tortilla', 'naan', 'roti', 'chapati', 'wrap'], flatbread('#f0d3a0', '#c99a57', '#fff0d2')),
    'brown_bread': (['brown bread', 'sourdough', 'whole wheat'], bread('#8f5a2c', '#d9a86c', '#f0d0a4')),
    'bread': (['bread', 'bun', 'toast'], bread('#c17f3a', '#fbe2b4', '#ffffff')),
    'ghee': (['ghee'], jar('#ffc93c', '#fff0bd', '#ffffff', '#4361ee')),
    'oil': (['oil', 'olive oil'], SHADOW + '<path d="M42 8h16v14c0 8 14 12 14 26v33c0 5-3 8-8 8H36c-5 0-8-3-8-8V48c0-14 14-18 14-26Z" fill="#e6b21e"/><path d="M58 22c0 8 14 12 14 26v33c0 5-3 8-8 8h-7c4-3 5-6 5-10V48c0-12-8-16-8-26Z" fill="#c08e0c"/><rect x="40" y="5" width="20" height="10" rx="3" fill="#2f6f2b"/><rect x="28" y="54" width="44" height="22" fill="#fff6d8"/><ellipse cx="50" cy="65" rx="8" ry="6" fill="#4c9f3f"/><path d="M36 48c1-6 5-10 9-15" fill="none" stroke="#fff0a8" stroke-width="4" stroke-linecap="round"/>'),
}

# ---- Drinks: 100 x 160 ----
FLOOR = '<ellipse cx="50" cy="152" rx="30" ry="5" fill="#0b1437" opacity="0.10"/>'


def bottle(liquid, dark, cap, label, mark, big=False):
    w = 'M41 {t}h18v12c0 10 {o} 14 {o} 30v{h}c0 7-4 10-10 10H{l}c-6 0-10-3-10-10v-{h}c0-16 {o} -20 {o}-30Z'
    if big:
        body, right, y = 'M41 14h18v12c0 11 17 15 17 33v81c0 7-4 11-11 11H35c-7 0-11-4-11-11V59c0-18 17-22 17-33Z', 'M59 26c0 11 17 15 17 33v81c0 7-4 11-11 11h-8c5-3 7-7 7-12V60c0-16-9-20-11-34Z', 74
        left = 'M33 62c1-9 7-13 10-20'
    else:
        body, right, y = 'M42 30h16v10c0 9 13 13 13 27v74c0 6-3 10-9 10H38c-6 0-9-4-9-10V67c0-14 13-18 13-27Z', 'M58 40c0 9 13 13 13 27v74c0 6-3 10-9 10h-7c4-3 5-6 5-10V68c0-13-6-17-8-28Z', 82
        left = 'M37 70c1-8 5-11 8-17'
    top = 14 if big else 30
    x, width = (24, 52) if big else (29, 42)
    return FLOOR + (f'<path d="{body}" fill="{liquid}"/><path d="{right}" fill="{dark}"/><rect x="{x}" y="{y}" width="{width}" height="38" fill="{label}"/>'
        f'<rect x="{x}" y="{y}" width="{width}" height="4" fill="{cap}"/><rect x="{x}" y="{y + 34}" width="{width}" height="4" fill="{cap}"/>{mark.format(x=50, y=y + 19)}'
        f'<path d="{left}" fill="none" stroke="#ffffff" stroke-width="4" stroke-linecap="round" opacity="0.7"/><rect x="38" y="{top - 11}" width="24" height="13" rx="3.5" fill="{cap}"/>')


def can(color, dark, mark):
    return FLOOR + (f'<path d="M26 52h48v90c0 6-4 9-10 9H36c-6 0-10-3-10-9Z" fill="{color}"/><path d="M62 52h12v90c0 6-4 9-10 9h-8c4-2 6-5 6-9Z" fill="{dark}"/>'
        f'<path d="M31 43h38l5 9H26Z" fill="#c9d0de"/><ellipse cx="50" cy="43" rx="19" ry="4.5" fill="#eef1f7"/><ellipse cx="50" cy="43" rx="7" ry="2" fill="#98a2b8"/>'
        f'<path d="M34 62v70" stroke="#ffffff" stroke-width="4" stroke-linecap="round" opacity="0.55"/>{mark.format(x=50, y=100)}<path d="M30 146h40" stroke="#c9d0de" stroke-width="4" stroke-linecap="round"/>')


WAVE = '<path d="M{x} {y}m-19 5c8-12 14-12 20-5s12 6 18-5" fill="none" stroke="#ffffff" stroke-width="6" stroke-linecap="round"/>'
DROP = '<path d="M{x} {y}m0-12c8 8 11 12 11 17a11 11 0 0 1-22 0c0-5 3-9 11-17Z" fill="#2f86ff"/>'
FRUIT = lambda rind, flesh: '<circle cx="{x}" cy="{y}" r="13" fill="' + rind + '"/><circle cx="{x}" cy="{y}" r="10" fill="' + flesh + '"/>'

ICE = ''.join(f'<rect x="{x}" y="{y}" width="15" height="15" rx="3.5" fill="#ffffff" opacity="0.55" transform="rotate({t} {x + 7} {y + 7})"/>' for x, y, t in [(32, 62, -12), (51, 58, 18), (42, 78, 8)])
STRAW = '<path d="M57 60 68 16l12-4" fill="none" stroke="#4361ee" stroke-width="6" stroke-linecap="round" stroke-linejoin="round"/>'


def wheel(rind, flesh):
    return f'<circle cx="26" cy="46" r="16" fill="{rind}"/><circle cx="26" cy="46" r="12.5" fill="#fff8df"/>' + ''.join(f'<path d="M26 44 22 36c2-2 6-2 8 0Z" fill="{flesh}" transform="rotate({a} 26 46)"/>' for a in range(0, 360, 60))


SPRIG = leaf(34, 38, -34, 0.72, '#45a244', '#b7ecab') + leaf(48, 32, 4, 0.72, '#3f9a3c', '#b7ecab')


def glass(liquid, dark, before='', after='', top=None, straw=True):
    top = top or liquid
    return FLOOR + (STRAW if straw else '') + before + (
        '<path d="M20 48h60l-8 96c0 5-4 7-8 7H36c-4 0-8-2-8-7Z" fill="#dbe7fb"/>'
        f'<path d="M22.500 58h55l-7 84c0 4-3 6-7 6H36.500c-4 0-7-2-7-6Z" fill="{liquid}"/><path d="M65 58h12.500l-7 84c0 4-3 6-7 6h-7c4-2 5-4 5.500-8Z" fill="{dark}"/>'
        f'<ellipse cx="50" cy="58" rx="27.500" ry="5" fill="{top}"/>') + after + '<path d="M31 72l5 58" stroke="#ffffff" stroke-width="4.5" stroke-linecap="round" opacity="0.6"/>'


FOAM = '<path d="M22 58c-2-10 8-14 14-11 3-9 20-10 24-2 9-3 19 3 18 13-10 6-46 6-56 0Z" fill="#fffaf2"/>'


def mug(liquid, light, cup='#4361ee', shade='#2f49c9', topping=''):
    return FLOOR + ('<g fill="none" stroke="#b9c3dc" stroke-width="4" stroke-linecap="round" opacity="0.8"><path d="M36 58c-6-8 6-12 0-21M50 54c-6-8 6-12 0-21M64 58c-6-8 6-12 0-21"/></g>'
        '<ellipse cx="50" cy="142" rx="42" ry="9" fill="#c9d4f7"/><ellipse cx="50" cy="139" rx="42" ry="9" fill="#eef2ff"/>'
        f'<path d="M76 86c18-4 20 24-2 27" fill="none" stroke="{shade}" stroke-width="7" stroke-linecap="round"/>'
        f'<path d="M16 78h66c0 36-8 60-22 60H38c-14 0-22-24-22-60Z" fill="{cup}"/><path d="M70 78h12c0 36-8 60-22 60h-8c12-6 18-30 18-60Z" fill="{shade}"/>'
        f'<ellipse cx="49" cy="78" rx="33" ry="9" fill="#ffffff"/><ellipse cx="49" cy="78.500" rx="28" ry="6.500" fill="{liquid}"/>'
        f'<path d="M34 78c5-3 12-4 18-3" fill="none" stroke="{light}" stroke-width="3" stroke-linecap="round"/>') + topping


COLA = ('#4a1f14', '#2f110a', '#d9263b', '#d9263b', WAVE)

DRINKS = {
    # The size in a name picks the shape: a can to 345 ml, a bottle, or a large bottle from 1 litre.
    'cola_can': (['cola 345', 'cola 330', 'cola 250', 'cola can'], can('#d9263b', '#ad1429', WAVE)),
    'cola_large': (['cola 1', 'cola 2'], bottle(*COLA, big=True)),
    'cola': (['cola', 'coke'], bottle(*COLA)),
    'orange_can': (['orange drink', 'orange soda'], can('#ff8a1f', '#dd6a08', FRUIT('#ffffff', '#ffb35c'))),
    'lemon_can': (['lemon drink', 'lemon soda'], can('#2fa84f', '#1d8439', FRUIT('#fff7c2', '#ffe04a'))),
    'water': (['water'], bottle('#bfe0ff', '#93c6f7', '#2f86ff', '#ffffff', DROP)),
    'peach_tea': (['peach tea'], glass('#e58a3a', '#c96f22', wheel('#f59a4c', '#ffc48c'), ICE)),
    'lemon_tea': (['iced tea', 'ice tea'], glass('#c9792b', '#a85f1a', wheel('#ffd02e', '#ffdf55'), ICE)),
    'latte': (['iced latte', 'iced coffee', 'cold coffee', 'frappe'], glass('#c79468', '#a87449', '', ICE, '#f3dfc8')),
    'margarita': (['margarita', 'mojito'], glass('#7cc95c', '#5cac40', SPRIG, ICE)),
    'lemonade': (['lemonade'], glass('#e6ec8a', '#cdd462', wheel('#ffd02e', '#ffdf55') + leaf(46, 34, 10, 0.72, '#45a244', '#b7ecab'), ICE)),
    'lime_soda': (['lime', 'soda'], glass('#dcf3c4', '#bfe09c', wheel('#5cb548', '#a8dc7c'), ICE + dots([(40, 104), (52, 116), (60, 98), (46, 130)], 2.4, ['#ffffff']))),
    'orange_juice': (['orange juice', 'orange'], glass('#ff9f1f', '#e58208', wheel('#ff8a1f', '#ffb35c'))),
    'green_juice': (['detox', 'green juice'], glass('#5da637', '#468a25', SPRIG)),
    'mango': (['mango', 'mango smoothie', 'mango lassi', 'mango shake'], glass('#ffb91f', '#eb9d08', '', '<path d="M24 52c4-14 18-18 26-10 10-6 24 0 26 12-12 8-42 8-52-2Z" fill="#ffd257"/>' + leaf(56, 38, 40, 0.6))),
    'chocolate_shake': (['chocolate shake', 'shake'], glass('#8a5335', '#6b3823', '', FOAM + '<path d="M34 50c6 4 10-4 16 0s10-4 16 0" fill="none" stroke="#54291a" stroke-width="3" stroke-linecap="round"/>')),
    'lassi': (['lassi', 'ayran', 'smoothie', 'milk'], glass('#fff8ea', '#eadfc8', '', FOAM + leaf(58, 42, 36, 0.6), straw=False)),
    'juice': (['juice', 'punch', 'drink'], glass('#ff6f61', '#e2463a', wheel('#ff8a1f', '#ffb35c'), ICE)),
    'kashmiri_chai': (['kashmiri', 'pink tea'], mug('#f2a3b3', '#ffd9e0', topping=dots([(42, 80), (54, 78), (60, 81)], 1.8, ['#6fa84f']))),
    'green_tea': (['green tea', 'kahwa'], mug('#b9cf6a', '#e6f1b8', '#2fa84f', '#1d8439')),
    'hot_chocolate': (['hot chocolate'], mug('#5a2d1b', '#a4694c', '#e2463a', '#b9321f', '<ellipse cx="40" cy="77" rx="6" ry="4" fill="#fffaf2"/><ellipse cx="54" cy="79" rx="6" ry="4" fill="#fffaf2"/>')),
    'coffee': (['cappuccino', 'coffee', 'espresso', 'americano', 'latte'], mug('#d9ad7c', '#fff4e4', '#6b3823', '#4d2614', '<path d="M49 82c-6-3-9-5-7-7s5-1 7 1c2-2 5-3 7-1s-1 4-7 7Z" fill="#fff4e4"/>')),
    'chai': (['chai', 'tea'], mug('#c98a4c', '#efc79a')),
    'drink': ([], glass('#8fb4ff', '#6b93ee', '', ICE)),
}
