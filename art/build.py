#!/usr/bin/env python3
"""Writes the drawings for both apps: SVG assets for iOS, vector drawables for Android,
and the table that finds a drawing by name. Run from anywhere: python3 art/build.py [--sheet FILE]"""
import json
import re
import shutil
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

from pictures import DRINKS, FOODS
from scenes import MEALS, SCOOTER

ROOT = Path(__file__).resolve().parent.parent
# Real brands use the photos the designer supplied (Assets/Drinks).
BRANDS = {'pepsi': 'pepsi', 'coca cola': 'cocacola', 'coca-cola': 'cocacola', 'sprite': 'sprite', 'fanta': 'fanta', '7up': '7up', '7 up': '7up', 'mountain dew': 'dew',
          'mirinda': 'mirinda', 'cola next': 'nextcola', 'sting': 'sting', 'red bull': 'redbull'}
IOS = ROOT / 'DelicaciaSphere/Assets.xcassets/Art'
RES = ROOT / 'android/app/src/main/res/drawable'
SWIFT = ROOT / 'DelicaciaSphere/Customer/Components/ArtNames.swift'
KOTLIN = ROOT / 'android/app/src/main/java/com/backcaps/delicaciasphere/ui/ArtNames.kt'

art = {f'food_{k}': (100, 100, v[1]) for k, v in FOODS.items()}
art |= {f'drink_{k}': (100, 160, v[1]) for k, v in DRINKS.items()}
art |= {f'meal_{k}': (100, 100, v[1]) for k, v in MEALS.items()}
art['scene_delivery'] = (260, 180, SCOOTER)


def svg(w, h, body):
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}" fill="none">{body}</svg>\n'


def num(v):
    return f'{float(v):.3f}'.rstrip('0').rstrip('.')


def ellipse(cx, cy, rx, ry):
    return f'M{num(cx - rx)} {num(cy)}a{num(rx)} {num(ry)} 0 1 0 {num(2 * rx)} 0a{num(rx)} {num(ry)} 0 1 0 {num(-2 * rx)} 0Z'


def rect(x, y, w, h, r):
    r = min(r, w / 2, h / 2)
    if not r:
        return f'M{num(x)} {num(y)}h{num(w)}v{num(h)}h{num(-w)}Z'
    a = f'a{num(r)} {num(r)} 0 0 1'
    return f'M{num(x + r)} {num(y)}h{num(w - 2 * r)}{a} {num(r)} {num(r)}v{num(h - 2 * r)}{a} {num(-r)} {num(r)}h{num(2 * r - w)}{a} {num(-r)} {num(-r)}v{num(2 * r - h)}{a} {num(r)} {num(-r)}Z'


def color(c):
    c = c.lstrip('#')
    return '#FF' + (''.join(x * 2 for x in c) if len(c) == 3 else c).upper()


def groups(transform):
    """Each step of an SVG transform as the attributes of one Android group, outermost first."""
    out = []
    for name, args in re.findall(r'(\w+)\(([^)]*)\)', transform or ''):
        v = [float(x) for x in re.split(r'[ ,]+', args.strip())]
        if name == 'translate':
            out.append({'translateX': v[0], 'translateY': v[1] if len(v) > 1 else 0})
        elif name == 'rotate':
            out.append({'rotation': v[0], **({'pivotX': v[1], 'pivotY': v[2]} if len(v) == 3 else {})})
        elif name == 'scale':
            out.append({'scaleX': v[0], 'scaleY': v[-1]})
        else:
            raise ValueError(name)
    return out


def android(node, inherited, depth):
    tag = node.tag.split('}')[-1]
    style = {**inherited, **{k: node.get(k) for k in ('fill', 'stroke', 'stroke-width', 'stroke-linecap', 'stroke-linejoin') if node.get(k) is not None}}
    style['opacity'] = inherited.get('opacity', 1.0) * float(node.get('opacity', 1))
    f = lambda k: float(node.get(k, 0))
    if tag in ('svg', 'g'):
        inner = ''.join(android(c, style, depth + 1) for c in node)
    else:
        d = {'path': lambda: node.get('d'), 'circle': lambda: ellipse(f('cx'), f('cy'), f('r'), f('r')), 'ellipse': lambda: ellipse(f('cx'), f('cy'), f('rx'), f('ry')),
             'rect': lambda: rect(f('x'), f('y'), f('width'), f('height'), f('rx'))}[tag]()
        a = [f'android:pathData="{d}"']
        alpha = num(style['opacity'])
        if style.get('fill', 'none') != 'none':
            a.append(f'android:fillColor="{color(style["fill"])}"' + (f' android:fillAlpha="{alpha}"' if alpha != '1' else ''))
        if style.get('stroke', 'none') != 'none':
            a.append(f'android:strokeColor="{color(style["stroke"])}" android:strokeWidth="{num(style.get("stroke-width", 1))}"' + (f' android:strokeAlpha="{alpha}"' if alpha != '1' else ''))
            a += [f'android:strokeLineCap="{style["stroke-linecap"]}"'] if 'stroke-linecap' in style else []
            a += [f'android:strokeLineJoin="{style["stroke-linejoin"]}"'] if 'stroke-linejoin' in style else []
        inner = f'<path {" ".join(a)}/>\n'
    for g in reversed(groups(node.get('transform'))):
        inner = '<group ' + ' '.join(f'android:{k}="{num(v)}"' for k, v in g.items()) + f'>\n{inner}</group>\n'
    return inner


def vector(w, h, body):
    root = ET.fromstring(svg(w, h, body))
    return (f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{w}dp" android:height="{h}dp" android:viewportWidth="{w}" android:viewportHeight="{h}">\n'
            f'{android(root, {"fill": "none"}, 0)}</vector>\n')


def table(prefix, items):
    return [(word, f'{prefix}_{name}') for name, (words, _) in items.items() for word in words]


def write():
    shutil.rmtree(IOS, ignore_errors=True)
    IOS.mkdir(parents=True)
    RES.mkdir(parents=True, exist_ok=True)
    info = {'author': 'xcode', 'version': 1}
    (IOS / 'Contents.json').write_text(json.dumps({'info': info}))
    for old in list(RES.glob('food_*.xml')) + list(RES.glob('drink_*.xml')) + list(RES.glob('meal_*.xml')) + list(RES.glob('scene_*.xml')):
        old.unlink()
    for name, (w, h, body) in art.items():
        folder = IOS / f'{name}.imageset'
        folder.mkdir()
        (folder / f'{name}.svg').write_text(svg(w, h, body))
        (folder / 'Contents.json').write_text(json.dumps({'images': [{'filename': f'{name}.svg', 'idiom': 'universal'}], 'info': info, 'properties': {'preserves-vector-representation': True}}))
        (RES / f'{name}.xml').write_text(vector(w, h, body))

    for name in set(BRANDS.values()):
        shutil.copy(next((ROOT / 'Assets/Drinks').glob(f'{name}.png')), RES.parent / f'drawable-nodpi/brand_{"n" if name[0].isdigit() else ""}{name}.png')
    lists = {'foods': table('food', FOODS), 'drinks': table('drink', DRINKS), 'meals': table('meal', MEALS)}
    note = '// Written by art/build.py. Change the drawings there, not here.\n'
    lists['brands'] = list(BRANDS.items())
    SWIFT.write_text(note + '\nenum ArtNames {\n' + ''.join(
        f'    static let {k}: [(word: String, picture: String)] = [\n' + ''.join(f'        ("{w}", "{p}"),\n' for w, p in v) + '    ]\n' for k, v in lists.items()) + '}\n')
    lists['brands'] = [(w, 'brand_' + ('n' if p[0].isdigit() else '') + p) for w, p in BRANDS.items()]
    KOTLIN.write_text(note + 'package com.backcaps.delicaciasphere.ui\n\nimport com.backcaps.delicaciasphere.R\n\ninternal object ArtNames {\n' + ''.join(
        f'    val {k} = listOf(\n' + ''.join(f'        "{w}" to R.drawable.{p},\n' for w, p in v) + '    )\n' for k, v in lists.items()) + '}\n')
    print(len(art), 'drawings')


def find(name, *tables):
    """The same rule as Art.find in both apps: the longest matching words win."""
    best = ('', None)
    for word, picture in (item for t in tables for item in t):
        if word in name.lower() and len(word) > len(best[0]):
            best = (word, picture)
    return best[1]


def sheet(path, prefix, columns):
    items = [(n, a) for n, a in art.items() if n.startswith(prefix)]
    rows = -(-len(items) // columns)
    cell_h = 122 if prefix != 'drink' else 182
    body = f'<rect x="0" y="0" width="{columns * 112}" height="{rows * cell_h}" fill="#ffffff"/>'
    for i, (n, (w, h, b)) in enumerate(items):
        body += f'<g transform="translate({i % columns * 112 + 6} {i // columns * cell_h + 4})">{b}</g>'
    Path(path).write_text(svg(columns * 112, rows * cell_h, body))
    print(' '.join(n.split('_', 1)[1] for n, _ in items))


if '--sheet' in sys.argv:
    folder = Path(sys.argv[sys.argv.index('--sheet') + 1])
    sheet(folder / 'food.svg', 'food', 12), sheet(folder / 'drink.svg', 'drink', 12), sheet(folder / 'meal.svg', 'meal', 6)
    (folder / 'scene.svg').write_text(svg(260, 180, '<rect x="0" y="0" width="260" height="180" fill="#ffffff"/>' + SCOOTER))
elif __name__ == "__main__":
    write()
