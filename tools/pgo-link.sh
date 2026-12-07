#!/usr/bin/env bash
set -euo pipefail

linker=${CARGO_TARGET_X86_64_UNKNOWN_LINUX_GNU_LINKER:?pgo-link.sh runs under cargo zigbuild, which names its zig linker there}
args=()
while (( $# > 0 )); do
  if [[ $1 == -u && $# -gt 1 ]]; then
    args+=("-Wl,-u,$2")
    shift 2
  else
    args+=("$1")
    shift
  fi
done
exec "$linker" "${args[@]}"
