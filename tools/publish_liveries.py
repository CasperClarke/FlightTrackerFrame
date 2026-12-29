"""Packs assets/liveries.txt for frames to pick up by themselves. See LIVERIES.md.

Usage: python tools/publish_liveries.py FOLDER      (a clone of the repository FROM in LiveryFile.java points at)
Writes FOLDER/v1/latest.json and the file it names, and deletes all but the three newest. Commit and push the folder after.
"""
import gzip, hashlib, json, pathlib, re, sys

if len(sys.argv) != 2 or not pathlib.Path(sys.argv[1]).is_dir(): sys.exit(__doc__)
text = (pathlib.Path(__file__).resolve().parent.parent / 'assets' / 'liveries.txt').read_bytes()
first = re.match(rb'V (\d+) (\d{10})\n', text)
if not first: sys.exit('assets/liveries.txt has no number. Run tools/make_liveries.py first.')
number = int(first[2]); to = pathlib.Path(sys.argv[1]) / ('v' + first[1].decode()); to.mkdir(exist_ok=True)
latest = to / 'latest.json'
if latest.exists() and json.loads(latest.read_text())['number'] >= number: sys.exit('%d is already out, or a newer one is.' % number)
packed = gzip.compress(text, 9, mtime=0)
(to / ('%d.txt.gz' % number)).write_bytes(packed)
latest.write_text(json.dumps({'number': number, 'file': '%d.txt.gz' % number, 'sha256': hashlib.sha256(packed).hexdigest()}) + '\n')
for old in sorted(to.glob('*.txt.gz'))[:-3]: old.unlink()
print('%d, %d KB' % (number, len(packed) // 1024))
