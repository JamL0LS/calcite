#!/usr/bin/env bash
set -euo pipefail

commit=${1:-HEAD}
measured='^(crates/[^/]+/(src/|build|data/|Cargo\.toml$)|Cargo\.(toml|lock)$|\.cargo/|tools/(budget|bench-players\.sh$|bench-common\.sh$))'
if git rev-parse -q --verify "$commit^" > /dev/null; then
  changed=$(git diff --name-only "$commit^" "$commit")
else
  changed=$(git diff-tree --root --no-commit-id --name-only -r "$commit")
fi
grep -q -E "$measured" <<< "$changed"
