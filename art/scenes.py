"""The website's meal drawings (FoodArt.tsx), and the delivery scooter."""
import math

SOFT = '<ellipse cx="50" cy="88" rx="38" ry="5.5" fill="#0b1437" opacity="0.07"/>'


def leaf(at, turn=0):
    return f'<g transform="translate({at}) rotate({turn})"><path d="M-8 0C-4-7 4-7 9 0 4 6-4 6-8 0Z" fill="#3f9a3c"/><path d="M-6 0H7" stroke="#8fd07a" stroke-width="1"/></g>'


def tomato(at):
    return f'<g transform="translate({at})"><circle r="6.5" fill="#d9342b"/><circle r="4.6" fill="#f2695a"/><path d="M0-4V4M-4 0H4" stroke="#d9342b" stroke-width="1.5"/></g>'


def nugget(at, turn):
    p = 'M-17-3c1-9 11-13 20-11 10 1 16 8 14 16-1 9-10 13-20 12-10 0-16-7-14-17Z'
    return (f'<g transform="translate({at}) rotate({turn})"><path d="{p}" fill="#b8671c" transform="translate(0 3)"/><path d="{p}" fill="#e59a35"/><path d="M-11-4c2-5 8-7 14-6" stroke="#f8c878" stroke-width="3" stroke-linecap="round" fill="none"/>'
            '<g fill="#c5782a"><circle cx="-5" cy="5" r="1.5"/><circle cx="6" cy="1" r="1.5"/><circle cx="3" cy="8" r="1.2"/><circle cx="11" cy="-4" r="1.2"/></g></g>')


WRAP = ('<path d="M-12-30C-12-38 12-38 12-30L10 32C9 39-9 39-10 32Z" fill="#edc88d"/><path d="M5-34C12-33 12-31 12-30L10 32C9 36 6 37 3 37Z" fill="#d7a55e"/><ellipse cy="-31" rx="12" ry="7" fill="#8fc65a"/><circle cx="-5" cy="-32" r="4" fill="#a65f2c"/><circle cx="4" cy="-30" r="4" fill="#bb7236"/>'
        '<circle cx="0" cy="-35" r="3" fill="#e2463a"/><circle cx="7" cy="-34" r="2.5" fill="#fff0cd"/><g fill="#b9803c"><ellipse cx="-5" cy="-12" rx="2.5" ry="4"/><ellipse cx="2" cy="4" rx="2.5" ry="4"/><ellipse cx="-4" cy="20" rx="2.5" ry="4"/></g>')


def biryani():
    out = '<circle cx="50" cy="52" r="44" fill="#2c2420"/><circle cx="50" cy="50" r="44" fill="#57453b"/><circle cx="50" cy="49" r="36" fill="#d9932f"/>'
    for i in range(46):
        a, r = i * 2.4, 4.2 * math.sqrt(i)
        x, y = round(50 + math.cos(a) * r * 1.08), round(48 + math.sin(a) * r * 0.95)
        out += f'<ellipse cx="{x}" cy="{y}" rx="5" ry="1.9" fill="{["#fff3cf", "#f6c445", "#fbe3a0", "#ee9d2b"][i % 4]}" transform="rotate({(i * 47) % 180} {x} {y})"/>'
    return out + '<path d="M36 51c1-11 14-16 24-11 8 4 8 14 0 18-10 5-25 4-24-7Z" fill="#96471c"/><path d="M41 48c3-6 10-8 16-6" stroke="#cf7c3c" stroke-width="3" stroke-linecap="round" fill="none"/>' + leaf('34 34', -30) + leaf('66 66', 20) + leaf('70 35', 60)


MEALS = {
    'burger': (['burger', 'zinger', 'sandwich'], '<path d="M14 74h72c0 10-6 15-15 15H29c-9 0-15-5-15-15Z" fill="#d98a35"/><rect x="11" y="62" width="78" height="14" rx="7" fill="#66351d"/><path d="M14 56h72L70 64l-8 7-9-7Z" fill="#ffc234"/><rect x="16" y="50" width="68" height="8" rx="4" fill="#e2463a"/>'
        '<path d="M9 48c5-5 9 3 14-1s9 3 14-1 9 4 14 0 9 4 14 0 9 4 14 0 8 1 12 3c-2 6-8 7-12 3-5 6-10 5-14 0-5 6-10 5-14 0-5 6-10 5-14 0-5 6-10 5-14 0-5 4-12 3-14-4Z" fill="#62b245"/><path d="M14 45c0-21 16-32 36-32s36 11 36 32Z" fill="#e39a40"/><path d="M22 37c3-11 12-17 22-18" stroke="#f7c67c" stroke-width="4" stroke-linecap="round" fill="none"/>'
        '<g fill="#fff1cf"><ellipse cx="50" cy="21" rx="3" ry="1.8"/><ellipse cx="64" cy="25" rx="3" ry="1.8" transform="rotate(25 64 25)"/><ellipse cx="40" cy="30" rx="3" ry="1.8" transform="rotate(-20 40 30)"/><ellipse cx="57" cy="33" rx="3" ry="1.8"/><ellipse cx="74" cy="35" rx="3" ry="1.8" transform="rotate(35 74 35)"/></g>'),
    'pizza': (['pizza', 'margherita'], '<circle cx="50" cy="51" r="44" fill="#b96a24"/><circle cx="50" cy="49" r="44" fill="#e2a04c"/><circle cx="50" cy="49" r="37" fill="#d5482f"/><circle cx="50" cy="49" r="35" fill="#f9cf63"/><path d="M50 14v70M20 31.5l60 35M20 66.5l60-35" stroke="#e0a53c" stroke-width="1.5"/>'
        + ''.join(f'<g transform="translate({a})"><circle r="7.5" fill="#b9321f"/><circle r="6" fill="#db5238"/><circle cx="-2" cy="-2" r="1.2" fill="#f08a6c"/></g>' for a in ['37 28', '64 30', '74 52', '60 71', '35 69', '25 47', '50 49'])
        + ''.join(f'<circle cx="{x}" cy="{y}" r="3" fill="none" stroke="#30302f" stroke-width="2.2"/>' for x, y in [(50, 24), (72, 40), (48, 66), (37, 47), (73, 66)]) + leaf('60 42', -30) + leaf('36 57', 35) + leaf('54 80', 10)),
    'snacks': (['nuggets', 'snack', 'tender', 'pakora', 'samosa', 'bbq', 'tikka', 'boti', 'kebab', 'handi', 'karahi', 'desi'], SOFT + nugget('50 29', 8) + nugget('31 50', -18) + nugget('69 51', 24) + nugget('24 71', 6) + nugget('50 71', -8) + nugget('76 72', 12)),
    'pasta': (['pasta', 'spaghetti', 'alfredo', 'chinese', 'noodle', 'chow mein'], '<circle cx="50" cy="52" r="44" fill="#d9dde6"/><circle cx="50" cy="50" r="44" fill="#ffffff"/><circle cx="50" cy="50" r="34" fill="#f0c95f"/><g fill="none" stroke="#fbe49b" stroke-width="3.5" stroke-linecap="round"><path d="M24 45c8-18 32-22 46-9M22 56c10-22 40-26 54-8M27 66c6-22 36-26 48-9M38 75c2-18 24-22 35-10"/><path d="M34 28c-8 16 4 36 22 40M50 22c-12 14-4 36 16 42" stroke="#e0ad3c" stroke-width="2.5"/></g>'
        + tomato('36 40') + tomato('63 37') + tomato('57 65') + leaf('50 48', -25) + leaf('38 61', 30) + leaf('70 53', 70)),
    'biryani': (['biryani', 'pulao', 'rice'], biryani()),
    'ice_cream': (['ice cream', 'icecream', 'kulfi'], '<path d="M30 51h40L50 95Z" fill="#dc9b4c"/><path d="m37 52 18 31M49 52l11 20M63 52 45 83M51 52 40 72" stroke="#b87630" stroke-width="1.8"/><circle cx="36" cy="41" r="17" fill="#fff0cf"/><circle cx="64" cy="41" r="17" fill="#7b4326"/><circle cx="50" cy="26" r="18" fill="#f78fb0"/><path d="M38 24c2-6 6-9 11-9" stroke="#ffd0df" stroke-width="3.5" stroke-linecap="round" fill="none"/><path d="M25 49c6-4 9 4 14 0s9 4 13 0 9 4 13 0 7 0 10 1c-2 7-9 8-13 4-4 5-8 5-12 0-4 5-8 5-12 0-5 4-12 3-13-5Z" fill="#fff0cf"/><circle cx="55" cy="8" r="5" fill="#d9263b"/>'),
    'shake': (['shake'], '<path d="M58 32 67 4l9 2" stroke="#e2463a" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" fill="none"/><path d="M28 32h44l-6 56c0 4-3 6-6 6H40c-3 0-6-2-6-6Z" fill="#f9a9bd"/><path d="M60 32h12l-6 56c0 4-3 6-6 6h-5Z" fill="#ec839f"/><path d="M36 42l4 40" stroke="#ffd9e3" stroke-width="4" stroke-linecap="round"/><path d="M24 33c-2-8 6-11 10-9 1-8 12-12 18-6 8-3 14 3 13 8 8-1 13 5 10 9Z" fill="#fff6ee"/><path d="M38 27c3-4 8-5 12-3" stroke="#ead9cd" stroke-width="2.5" stroke-linecap="round" fill="none"/><circle cx="45" cy="13" r="5.5" fill="#d9263b"/><rect x="23" y="31" width="54" height="5" rx="2.5" fill="#f3dfd6"/>'),
    'shawarma': (['shawarma', 'wrap', 'roll'], SOFT + f'<g transform="translate(65 50) rotate(24)">{WRAP}</g><g transform="translate(37 52) rotate(-20)">{WRAP}<path d="M-12 2 12-6 10 32C9 39-9 39-10 32Z" fill="#ffffff"/><path d="M-11 12 11 4M-11 22 10 14" stroke="#4361ee" stroke-width="2.5" opacity="0.55"/></g>'),
    'dessert': (['cake', 'dessert', 'bakery', 'brownie', 'cookie', 'kheer', 'jamun', 'sweet'], '<ellipse cx="50" cy="86" rx="44" ry="7" fill="#dfe4ee"/><path d="M12 46 76 34c8 2 12 8 12 14v32H12Z" fill="#54291a"/><path d="M12 55h76v7H12ZM12 70h76v5H12Z" fill="#f9b7c9"/><path d="M12 46 72 26c10 3 16 12 16 22H12Z" fill="#f386a6"/><path d="M12 46h76v5c-3 8-8 8-10 1-3 10-10 10-12 0-3 7-9 7-11 0-3 10-10 10-12 0-3 7-9 7-11 0-3 8-9 8-11 0-3 5-8 4-9-1Z" fill="#f386a6"/><path d="M52 27c-3-7 5-11 9-8 5-4 13 0 11 7-4 5-15 6-20 1Z" fill="#fff6ee"/><circle cx="62" cy="13" r="6.5" fill="#d9263b"/><path d="M62 8c0-4 3-6 7-6" stroke="#4d7d33" stroke-width="2" stroke-linecap="round" fill="none"/>'),
    'paratha': (['paratha', 'bread', 'naan', 'roti', 'breakfast', 'puri'], '<ellipse cx="50" cy="76" rx="42" ry="14" fill="#c98a3d"/><ellipse cx="50" cy="71" rx="42" ry="14" fill="#efc782"/><ellipse cx="50" cy="64" rx="41" ry="14" fill="#c98a3d"/><ellipse cx="50" cy="59" rx="41" ry="14" fill="#efc782"/><ellipse cx="50" cy="47" rx="40" ry="27" fill="#c98a3d"/><ellipse cx="50" cy="43" rx="40" ry="27" fill="#f3cf8e"/><path d="M50 43c5-4 11 1 8 6-4 7-18 5-19-4-1-11 16-16 27-9 12 8 7 24-9 26-19 3-34-9-29-23" fill="none" stroke="#dba656" stroke-width="2.5" stroke-linecap="round"/><g fill="#a9662a"><ellipse cx="30" cy="34" rx="5" ry="3"/><ellipse cx="63" cy="27" rx="5" ry="3"/><ellipse cx="75" cy="46" rx="4" ry="3"/><ellipse cx="46" cy="57" rx="5" ry="2.5"/><ellipse cx="22" cy="49" rx="3" ry="2"/></g>'),
    'fries': (['fries', 'chips'], ''.join(f'<rect x="{x}" y="{y}" width="8" height="60" rx="1.5" fill="{"#ffd25e" if i % 2 else "#f5b935"}" transform="rotate({(i - 2.5) * 3} {x} 70)"/>' for i, (x, y) in enumerate(zip([24, 33, 42, 51, 60, 69], [16, 7, 13, 4, 12, 17]))) + '<path d="M18 44c18 11 46 11 64 0l-7 46c0 3-2 5-5 5H30c-3 0-5-2-5-5Z" fill="#4361ee"/><path d="M70 50c4-1 8-3 12-6l-7 46c0 3-2 5-5 5h-7Z" fill="#2f49c9"/>'),
    'plate': ([], '<circle cx="50" cy="53" r="38" fill="#c9d4f7"/><circle cx="50" cy="50" r="38" fill="#ffffff"/><circle cx="50" cy="50" r="38" fill="none" stroke="#dfe6ff" stroke-width="3"/><circle cx="50" cy="50" r="25" fill="#eef2ff"/><g stroke="#4361ee" stroke-width="4.5" stroke-linecap="round" fill="none"><path d="M42 36v28M36 36v8c0 4 12 4 12 0v-8M60 64V36c-6 3-8 10-7 17h7"/></g>'),
}

# 260 x 180. The rider on the way, in the brand blue.
SCOOTER = (
    '<path d="M8 142c-6-34 14-58 44-54 10-30 56-36 72-10 24-16 58 0 58 26 28-8 60 6 66 38Z" fill="#4361ee" opacity="0.09"/>'
    '<g fill="#4361ee" opacity="0.13"><rect x="192" y="62" width="22" height="80" rx="3"/><rect x="218" y="82" width="24" height="60" rx="3"/><rect x="18" y="92" width="22" height="50" rx="3"/></g>'
    '<path d="M10 160h240" stroke="#c9d4f7" stroke-width="5" stroke-linecap="round"/><path d="M18 118h26M8 132h30M22 146h20" stroke="#9db0f5" stroke-width="4.5" stroke-linecap="round"/>'
    # wheels
    '<circle cx="86" cy="144" r="19" fill="#1c2546"/><circle cx="86" cy="144" r="10.5" fill="#dfe6ff"/><circle cx="86" cy="144" r="4" fill="#1c2546"/><circle cx="188" cy="144" r="19" fill="#1c2546"/><circle cx="188" cy="144" r="10.5" fill="#dfe6ff"/><circle cx="188" cy="144" r="4" fill="#1c2546"/>'
    # body
    '<path d="M54 138c0-24 14-36 36-36h34c6 0 9 5 9 11 0 9 5 15 14 15h10c4 0 6-4 6-9l-6-46h14l10 58c1 6-3 11-9 11h-66c0-16-9-24-20-24-13 0-22 9-23 21Z" fill="#4361ee"/>'
    '<path d="M54 138c0-13 9-29 32-29 18 0 27 14 27 32h-8c0-14-8-21-18-21-11 0-19 7-21 19Z" fill="#2f49c9"/><path d="M168 122c10-6 24-4 34 8 2 3 0 6-4 6h-24Z" fill="#2f49c9"/>'
    '<path d="M78 101c0-6 4-9 10-9h36c5 0 8 4 8 9Z" fill="#1c2546"/><path d="M157 73h18M160 73l-10-7" stroke="#1c2546" stroke-width="6" stroke-linecap="round"/><circle cx="178" cy="82" r="7" fill="#ffd257"/>'
    # box
    '<rect x="40" y="48" width="48" height="44" rx="5" fill="#ff8a3d"/><path d="M76 48h7c3 0 5 2 5 5v34c0 3-2 5-5 5h-7Z" fill="#dd6a1c"/><rect x="38" y="44" width="52" height="10" rx="4" fill="#ffa662"/><g stroke="#ffffff" stroke-width="3" stroke-linecap="round" fill="none"><path d="M57 62v20M53 62v6c0 3 8 3 8 0v-6M69 82V62c-4 2-5 7-5 11h5"/></g>'
    # rider
    '<path d="M108 92h30c6 0 9 4 10 9l5 28h-15l-6-20h-24Z" fill="#26325f"/><path d="M136 128h19c4 0 6 3 6 7h-25Z" fill="#111a3a"/>'
    '<path d="M100 92c0-22 6-40 24-40 14 0 18 12 18 22v20h-42Z" fill="#2f86ff"/><path d="M100 92c0-22 6-40 24-40-8 8-12 24-12 42h-12Z" fill="#1d6fe0"/>'
    '<path d="M130 60l14 16 16-3" fill="none" stroke="#5aa2ff" stroke-width="10" stroke-linecap="round" stroke-linejoin="round"/><circle cx="162" cy="72" r="5.5" fill="#e9b48f"/>'
    '<path d="M118 44h16v12c-5 4-11 4-16 0Z" fill="#d99f78"/><circle cx="129" cy="34" r="16" fill="#f0c09c"/><path d="M110 36c-3-20 8-28 20-28 13 0 20 9 19 22l-18 1c-3 0-5 2-5 5v11h-6c-6 0-9-4-10-11Z" fill="#4361ee"/><path d="M114 24c3-7 8-10 15-10" fill="none" stroke="#9db0f5" stroke-width="4" stroke-linecap="round"/>'
    '<circle cx="139" cy="34" r="2" fill="#26325f"/><path d="M135 42c3 2 6 1 8-1" fill="none" stroke="#b5714b" stroke-width="2.4" stroke-linecap="round"/>'
    # map pin
    '<path d="M222 14c13 0 22 9 22 21 0 15-22 33-22 33s-22-18-22-33c0-12 9-21 22-21Z" fill="#e2463a"/><circle cx="222" cy="35" r="9" fill="#ffffff"/>'
)
