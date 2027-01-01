"""shrunk.py assets/liveries.txt: what the published file has that this one lacks, and its size. A frame only notices when a fifth of a kind is gone."""
import gzip, json, sys, urllib.request
FROM = 'https://github.com/CasperClarke/FlightTrackerFrame/releases/download/liveries-v1/'


def get(name): return urllib.request.urlopen(FROM + name, timeout=60).read()


def names(text):
    """What each line is about: its first two words, or up to the first tab or |."""
    out = set()
    for l in text.splitlines()[1:]:
        if l[:1] in 'OSAGR': out.add(' '.join(l.split(' ')[:2]))
        elif l[:1] in 'KE': out.add(l.split('|')[0])
        elif l[:2] in ('mV', 'mD', 'mB'): out.add('\t'.join(l.split('\t')[:2]))
        elif l[:1] in 'WBDI': out.add(l.split('\t')[0])
        elif l.startswith('Q calls'): out.add('Q calls')  # Which ships have some goes with the season.
        elif l[:1] == 'Q': out.add('\t'.join(l.split('\t')[:3 if l[2:6] in ('rare', 'tour') else 2]))
        elif l[:1] == 'T': out.update('T ' + t for t in l.split(' ')[2:])
    return out


new = open(sys.argv[1], encoding='utf-8').read()
number = lambda t: int(t.split()[2])
size = len(new.encode()) / 2 ** 20
print('%.2f MB unpacked%s' % (size, '' if size < 6 else ': versions up to 1.10.0 no longer take it' if size < 11.5 else ' WRONG: frames take 12 at most'))
try:
    latest = json.loads(get('latest.json'))
    old = gzip.decompress(get(latest['file'])).decode()
except OSError as e: sys.exit('the published file could not be read (%s), so nothing was compared' % e)
lost = sorted(names(old) - names(new))
print('number %d, published %d%s' % (number(new), number(old), '' if number(new) > number(old) or new == old else ' WRONG: frames would skip it'))
print('gone since the published file: ' + ('nothing' if not lost else 'WRONG unless meant so: ' + '; '.join(x[:50] for x in lost[:40])))
