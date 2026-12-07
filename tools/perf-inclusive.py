import re
import sys
from collections import Counter

thread = sys.argv[1]
limit = float(sys.argv[2]) if len(sys.argv) > 2 else 1.0
under = sys.argv[3] if len(sys.argv) > 3 else None
upward = len(sys.argv) > 4 and sys.argv[4] == "callers"
noise = re.compile(r"::h[0-9a-f]{16}$|^\S+\s+")
inclusive = Counter()
own = Counter()
callees = Counter()
total = 0


def finish(comm, frames):
    global total
    if comm != thread or not frames:
        return
    total += 1
    own[frames[0]] += 1
    for name in set(frames):
        inclusive[name] += 1
    if under:
        for depth, name in enumerate(frames):
            if under in name:
                if upward:
                    callees[frames[depth + 1] if depth + 1 < len(frames) else "(root)"] += 1
                else:
                    callees[frames[depth - 1] if depth > 0 else "(self)"] += 1
                break


comm, frames = None, []
for line in sys.stdin:
    line = line.rstrip("\n")
    if not line:
        finish(comm, frames)
        comm, frames = None, []
    elif not line.startswith(("\t", " ")):
        comm = re.sub(r"\s+\d+(/\d+)?$", "", line.strip())
    else:
        name = noise.sub("", line.strip()).rsplit(" (", 1)[0]
        name = re.sub(r"\+0x[0-9a-f]+$", "", name)
        frames.append(name)
finish(comm, frames)
print(f"{total} samples on {thread}")
table = callees if under else inclusive
for name, count in table.most_common():
    share = 100 * count / total
    if share < limit:
        break
    print(f"{share:6.2f}% {100 * own[name] / total:6.2f}% {name[:150]}")
