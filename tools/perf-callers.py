import sys, re, collections
target = sys.argv[1]
depth = int(sys.argv[2]) if len(sys.argv) > 2 else 3
stacks = []
cur = None
for line in sys.stdin:
    if not line.strip():
        if cur: stacks.append(cur)
        cur = None
        continue
    if not line.startswith((' ', '\t')):
        cur = {'comm': line, 'frames': []}
    elif cur is not None:
        parts = line.strip().split(None, 1)
        cur['frames'].append(parts[1] if len(parts) > 1 else '?')
if cur: stacks.append(cur)
counts = collections.Counter()
names = collections.Counter()
total = 0
for s in stacks:
    if 'Server thread' not in s['comm']: continue
    total += 1
    f = s['frames']
    if f and target in f[0]:
        names[f[0][:200]] += 1
        counts[' <- '.join(x[:90] for x in f[1:1+depth])] += 1
print(total)
for n, c in names.most_common(3): print(c, n)
for k, c in counts.most_common(12): print(c, k)
