"""Packs assets/liveries.txt for frames to pick up by themselves. See LIVERIES.md.

Usage: python tools/publish_liveries.py
Writes release/liveries/latest.json and the file it names, and prints how to publish them. It publishes nothing itself.
"""
import gzip, hashlib, json, pathlib, re, shutil, sys, urllib.error, urllib.request

if len(sys.argv) != 1: sys.exit(__doc__)
ROOT = pathlib.Path(__file__).resolve().parent.parent
text = (ROOT / 'assets' / 'liveries.txt').read_bytes().replace(b'\r\n', b'\n')  # Git on Windows may have changed the line ends.
first = re.match(rb'V (\d+) (\d{10})\n', text)
if not first: sys.exit('assets/liveries.txt has no number. Run tools/make_liveries.py first.')
number = int(first[2])
shapes, geared = (set(re.findall(rb'^%s (\S+) ' % k, text, re.M)) for k in (b'S', b'G'))
if shapes - geared: sys.exit('No landing gear and lights for: %s. Add them in tools/liveries/gear.py and run tools/make_liveries.py. Without any, frames would use the app\'s own older ones.' % b' '.join(sorted(shapes - geared)).decode())
size = len(text) / 1048576
if size > 12: sys.exit('%.1f MB unpacked: frames take at most 12 (MAX_BYTES in LiveryFile.java)' % size)
if size > 6: print('NOTE: %.1f MB unpacked. Frames with version 1.10.0 or older take at most 6 and would keep the file they have.' % size)
where = re.search(r'FROM = "(https://github\.com/([^/"]+/[^/"]+)/releases/download/(liveries-v(\d+))/)"', (ROOT / 'src/com/flightframe/LiveryFile.java').read_text(encoding='utf-8'))
if not where: sys.exit('FROM in LiveryFile.java does not point at a GitHub release')
if where[4] != first[1].decode(): sys.exit('The file is version %s, but the app reads %s' % (first[1].decode(), where[3]))
try:
    with urllib.request.urlopen(where[1] + 'latest.json', timeout=30) as r: out = json.load(r)['number']
except urllib.error.HTTPError as e:
    if e.code != 404: raise
    out = 0
if out >= number: sys.exit('%d is already out. Run tools/make_liveries.py after a change to raise the number.' % out)

to = ROOT / 'release' / 'liveries'; shutil.rmtree(to, ignore_errors=True); to.mkdir(parents=True)
packed = gzip.compress(text, 9, mtime=0); name = '%d.txt.gz' % number
(to / name).write_bytes(packed)
(to / 'latest.json').write_text(json.dumps({'number': number, 'file': name, 'sha256': hashlib.sha256(packed).hexdigest()}) + '\n', encoding='utf-8')
print('%s, %d KB, is ready in %s' % (name, len(packed) // 1024, to))
print('Publish it with the GitHub CLI, in this order:')
if not out: print('  gh release create %s --repo %s --prerelease --latest=false --title "Liveries" --notes "Paint for the frames. Not an app version."      (only if there is no such release yet)' % (where[3], where[2]))
print('  gh release upload %s release/liveries/%s --repo %s' % (where[3], name, where[2]))
print('  gh release upload %s release/liveries/latest.json --clobber --repo %s' % (where[3], where[2]))
