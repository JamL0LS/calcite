#!/usr/bin/env bash
set -euo pipefail

report=${1:?usage: symbolize.sh <crash report>}
root=$(cd "$(dirname "$0")/.." && pwd)
build=$(grep -m1 -o 'Calcite Build: [0-9-]*' "$report" | cut -d' ' -f3)
symbols=$root/symbols/calcite-server-$build.debug
if [[ ! -f $symbols ]]; then
  echo "no symbols for build '$build' in $root/symbols" >&2
  exit 1
fi
grep -o 'calcite-server+0x[0-9a-f]*' "$report" | cut -d+ -f2 | while read -r offset; do
  printf '%#x\n' $((offset - 1))
done | addr2line -f -C -i -p -e "$symbols"
