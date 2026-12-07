import json
import subprocess
import sys
from collections import Counter

recording, thread = sys.argv[1], sys.argv[2]
limit = float(sys.argv[3]) if len(sys.argv) > 3 else 1.0
jfr = sys.argv[4] if len(sys.argv) > 4 else "jfr"
printed = subprocess.run(
    [jfr, "print", "--json", "--stack-depth", "512", "--events", "jdk.ExecutionSample", recording],
    capture_output=True, text=True, check=True,
).stdout
events = json.loads(printed)["recording"]["events"]
inclusive = Counter()
own = Counter()
total = 0
for event in events:
    values = event["values"]
    if (values.get("sampledThread") or {}).get("javaName") != thread:
        continue
    frames = values["stackTrace"]["frames"]
    names = [f'{frame["method"]["type"]["name"].rsplit(".", 1)[-1]}.{frame["method"]["name"]}' for frame in frames]
    if not names:
        continue
    total += 1
    own[names[0]] += 1
    for name in set(names):
        inclusive[name] += 1
print(f"{total} samples on {thread}")
for name, count in inclusive.most_common():
    share = 100 * count / total
    if share < limit:
        break
    print(f"{share:6.2f}% {100 * own[name] / total:6.2f}% {name}")
