"""Draws shapes and liveries as SVG the way Livery.java does, for looking at them on a computer."""
import subprocess, os, tempfile, html, math
def color(c):
    if c.startswith('#') and len(c) == 9: return 'fill="#%s" fill-opacity="%.2f"' % (c[3:], int(c[1:3], 16) / 255)
    return 'fill="%s"' % c
uid = [0]
from PIL import ImageFont
FONT = ImageFont.truetype(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'assets', 'Figtree-Medium.ttf'), 100)
def lettering(sh, t):
    """Where the name goes: left, baseline, size, right."""
    x, y, d, end = sh['t']; big = t.get('big'); x += t.get('x', 0) * d
    size = d * t.get('size', .56 if big else .27); per = FONT.getlength(t['s']) / 100 + t.get('sp', 0) * len(t['s'])
    size = min(size, ((end - x + d * .6) if big else 330) / per)
    return x, y + (d * .38 + size * .36 if big else d * .27), size, x + per * size
def paint(ops, sh, defs):
    out = ''
    for o in ops:
        fr, path, col = o[0], o[1], o[2]
        if fr == 'b': x, y, w, h = sh['b']; m = (w, 0, 0, h, x, y)
        elif fr == 'c': x, y, h = sh['c']; m = (h, 0, 0, h, x, y)
        elif fr == 'r': x, y, d = sh['r']; m = (d, 0, 0, d, x, y)
        elif fr == 't': x, y, d = sh['t'][:3]; m = (d, 0, 0, d, x, y)
        else: a, b, c, d, e, f = sh['f']; m = (c - a, d - b, e - a, f - b, a, b)
        if path[0] == '=':
            size, tx, ty, bold, slant, turn = o[3:]; a, b, c, d, e, g = m
            out += f'<g transform="matrix({a:.4f} {b:.4f} {c:.4f} {d:.4f} {e:.4f} {g:.4f}) translate({tx} {ty}) rotate({turn * 57.2958:.2f}) scale({size / 100}) skewX({-math.degrees(math.atan(slant)):.2f})"><text text-anchor="middle" font-family="Figtree" font-size="100" {color(col)} stroke="{col}" stroke-width="{bold * 100:.1f}">{html.escape(path[1:])}</text></g>'
            continue
        t = 'transform="matrix(%s)"' % ' '.join('%.4f' % v for v in m)
        if '>' in col:
            c1, c2 = col.split('>'); uid[0] += 1; g = 'q%d' % uid[0]
            defs.append(f'<linearGradient id="{g}" x1="{"0" if fr!="f" else "0"}" y1="0" x2="{0 if fr=="f" else 0}" y2="1" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="{c1}"/><stop offset="1" stop-color="{c2}"/></linearGradient>')
            fill = f'fill="url(#{g})"'
        else: fill = color(col)
        if len(o) > 3: out += f'<path d="{path}" {t} fill="none" {fill.replace("fill", "stroke", 1)} stroke-width="{o[3]}"/>'
        else: out += f'<path d="{path}" {t} {fill}/>'
    return out
def grad(defs, y0, y1, stops, x=False):
    uid[0] += 1; g = 'q%d' % uid[0]
    ax = f'x1="0" y1="{y0}" x2="0" y2="{y1}"' if not x else f'x1="{y0}" y1="0" x2="{y1}" y2="0"'
    defs.append(f'<linearGradient id="{g}" {ax} gradientUnits="userSpaceOnUse">' + ''.join(f'<stop offset="{o}" stop-color="{c}" stop-opacity="{a}"/>' for o, c, a in stops) + '</linearGradient>'); return f'url(#{g})'
ROUND = [(0, '#fff', .10), (.16, '#fff', .38), (.34, '#fff', 0), (.55, '#0a1626', .03), (1, '#0a1626', .48)]
def tail_number(sh, L, reg):
    """Where the tail number goes, and how large: on the body or tail boom, an engine, or the fin."""
    ink, at = L['reg'][:2]; x, y, size = sh['n']; lean = 0
    if at == 'fin':
        if 'nf' in sh: x, y, size, lean = sh['nf']
        else: x, y, h = sh['c']; y += h * .12; size = h * .2
    return x, y + size * .36, size, ink, lean
def svg(sh, L, reg='N565AB'):
    defs, out = [], ''; uid[0] += 1; k = uid[0]
    for i in ('body', 'fin'): defs.append(f'<clipPath id="{i}{k}"><path d="{sh[i]}"/></clipPath>')
    t = L.get('text')
    for s in sh['steps']:
        w = s[0]
        if w == 'fin':
            a, b, c, d, e, f = sh['f']
            out += f'<g clip-path="url(#fin{k})">{paint([["f","M-2 -1 L3 -1 L3 2 L-2 2 Z",L.get("base","#f7f9fb")]]+L["fin"], sh, defs)}<path d="{sh["fin"]}" fill="{grad(defs, a, e + (c-a)*.7, [(0,"#fff",.2),(.5,"#fff",0),(1,"#000",.18)], True)}"/></g>'
        elif w == 'body':
            x, y, wd, h = sh['b']
            out += f'<g clip-path="url(#body{k})">{paint([["b","M-1 -1 L2 -1 L2 2 L-1 2 Z",L.get("base","#f7f9fb")]]+L["body"], sh, defs)}<path d="{sh["body"]}" fill="{grad(defs, y, y+h, ROUND)}"/></g>'
        elif w == 'eng':
            _, p, x0, y0, x1, y1 = s[:6]; uid[0] += 1; q = uid[0]; defs.append(f'<clipPath id="e{q}"><path d="{p}"/></clipPath>'); wd = x1 - x0
            out += f'<g clip-path="url(#e{q})"><path d="{p}" fill="{L.get("eng","#e9edf1")}"/><path d="{p}" fill="{grad(defs, y0, y1, [(0,"#fff",.12),(.22,"#fff",.42),(.5,"#fff",0),(1,"#050b14",.5)])}"/>'
            if len(s) < 7: out += f'<rect x="{x0}" y="{y0}" width="{wd*.085}" height="{y1-y0}" fill="#e3e8ee"/><rect x="{x0+wd*.78}" y="{y0}" width="{wd*.3}" height="{y1-y0}" fill="#5c6570"/>'
            out += '</g>'
        elif w == 'wl':
            out += f'<path d="{s[1]}" {color(L.get("wl", "#d5dce4"))}/>'
            if L.get('tip'): uid[0] += 1; q = uid[0]; defs.append(f'<clipPath id="w{q}"><path d="{s[1]}"/></clipPath>'); out += f'<g clip-path="url(#w{q})">{paint(L["tip"], sh, defs)}</g>'
        elif w == 'p': out += f'<path d="{s[1]}" {color(s[2])}/>'
        elif w == 's': out += f'<path d="{s[1]}" fill="none" {color(s[2]).replace("fill","stroke")} stroke-width="{s[3]}"/>'
        elif w == 'g': out += f'<path d="{s[1]}" fill="{grad(defs, s[4], s[5], [(0,s[2],1),(1,s[3],1)])}"/>'
        elif w == 'win':
            if L.get('cargo'): continue
            _, a, b, y, st, ww, hh = s; x = a
            gap = lettering(sh, t) if t and t.get('big') else None
            if gap and not gap[1] - gap[2] * .8 < y + hh and y < gap[1]: gap = None
            while x < b:
                if gap and gap[0] - st < x < gap[3] + st * .3: x += st; continue
                out += f'<rect x="{x:.1f}" y="{y:.1f}" width="{ww:.1f}" height="{hh:.1f}" rx="{ww*.45:.1f}" {color(L.get("win", "#263442"))}/>'; x += st
        elif w == 'reg' and L.get('reg'):
            x, y, size, ink, lean = tail_number(sh, L, reg)
            if len(L['reg']) > 2: out += f'<text transform="translate({x:.1f} {y:.1f}) skewX({-lean*57.3*.95:.1f})" text-anchor="middle" font-family="Figtree" font-size="{size:.1f}" fill="{L["reg"][2]}" stroke="{L["reg"][2]}" stroke-width="{size*.3:.2f}" stroke-linejoin="round" letter-spacing="{size*.05:.2f}">{reg}</text>'
            out += f'<text transform="translate({x:.1f} {y:.1f}) skewX({-lean*57.3*.95:.1f})" text-anchor="middle" font-family="Figtree" font-size="{size:.1f}" fill="{ink}" stroke="{ink}" stroke-width="{size*.05:.2f}" letter-spacing="{size*.05:.2f}">{reg}</text>'
        elif w == 'text' and t:
            x, base, size, _ = lettering(sh, t); it = ' skewX(-14)' if t.get('i') else ''
            parts = ''.join(f'<tspan fill="{c}" stroke="{c}">{html.escape(q)}</tspan>' for q, c in (t['parts'] if 'parts' in t else [(t['s'], t['c'])]))
            out += f'<text transform="translate({x:.1f} {base:.1f}){it}" font-family="Figtree" font-size="{size:.1f}" stroke-width="{size*.035:.2f}" letter-spacing="{t.get("sp",0)*size:.2f}">{parts}</text>'
    return f'<svg viewBox="0 0 1000 {sh["h"]}" xmlns="http://www.w3.org/2000/svg"><defs>{"".join(defs)}</defs>{out}</svg>'
def sheet(items, png, cols=4, wide=1600, row=150):
    rows = -(-len(items) // cols); H = rows * row + 20
    here = os.path.dirname(os.path.abspath(__file__)).replace('\\', '/')
    cells = ''.join(f'<div style="height:{row-8}px;background:#1b2a24;border-radius:12px;padding:4px 10px;overflow:hidden"><div style="font-size:12px;color:#b9c5bf">{n}</div>{svg(s, l)}</div>' for n, s, l in items)
    d = tempfile.mkdtemp(); f = os.path.join(d, 'a.html')
    open(f, 'w', encoding='utf-8').write(f'<meta charset=utf-8><style>@font-face{{font-family:Figtree;src:url("file:///{here}/../../assets/Figtree-Medium.ttf")}}body{{margin:0;padding:10px;width:{wide}px;box-sizing:border-box;background:#0f1815;font-family:Figtree}}svg{{display:block;width:100%;max-height:{row-30}px}}</style><div style="display:grid;gap:8px;grid-template-columns:repeat({cols},1fr)">{cells}</div>')
    e = next(p for p in ('C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', 'C:/Program Files/Google/Chrome/Application/chrome.exe') if os.path.exists(p))
    subprocess.run([e, '--headless=new', '--disable-gpu', '--hide-scrollbars', '--allow-file-access-from-files', '--user-data-dir=' + os.path.join(d, 'p'), f'--window-size={wide},{H}', '--screenshot=' + os.path.abspath(png), 'file:///' + f.replace('\\', '/')], timeout=50, capture_output=True)
