#!/usr/bin/env bash
set -euo pipefail

linker=${CARGO_TARGET_X86_64_UNKNOWN_LINUX_GNU_LINKER:?relocs-link.sh runs under cargo zigbuild, which names its zig linker there}
log=$(mktemp)
trap 'rm -f "$log"' EXIT
status=0
ZIG_VERBOSE_LINK=1 "$linker" "$@" 2> "$log" || status=$?
grep -v '^ld\.lld ' "$log" >&2 || true
(( status == 0 )) || exit "$status"
link=$(grep '^ld\.lld ' "$log" | grep -v ' -r ' | tail -1)
read -ra args <<< "${link#ld.lld }"
zig ld.lld "${args[@]}" --emit-relocs
