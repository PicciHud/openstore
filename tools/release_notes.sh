#!/usr/bin/env bash
# Prints the changes of a release since <base>, the tag of the previous one, for its GitHub notes:
# the Unreleased section of CHANGELOG.md or, when it is empty or was already in the previous
# release, the feat, fix and perf commits. It only reads the repository.
# Usage: tools/release_notes.sh <base>
set -euo pipefail

base=${1:?Usage: tools/release_notes.sh <base tag or commit>}
cd "$(dirname "$0")/.."

# The text under "## Unreleased", without blank lines around it.
unreleased() {
  awk '/^## / { inside = ($0 == "## Unreleased"); next } inside' | sed '/./,$!d'
}

# The subjects of the commits of the given types, without the type and with a capital letter.
commits() {
  git log --no-merges --reverse --format='%s (%h)' "$base..HEAD" |
    sed -nE "s/^($1)(\([^)]*\))?!?: (.)/- \U\3/p"
}

written=$(unreleased < CHANGELOG.md)
released=$(git show "$base:CHANGELOG.md" 2> /dev/null | unreleased || true)

if [[ -n "$written" && "$written" != "$released" ]]; then
  printf '%s\n' "$written"
else
  echo "::warning::CHANGELOG.md has no new text under Unreleased: listing the commits." >&2
  new=$(commits 'feat')
  fixed=$(commits 'fix|perf')
  if [[ -n "$new" ]]; then printf '### New\n\n%s\n' "$new"; fi
  if [[ -n "$new" && -n "$fixed" ]]; then echo; fi
  if [[ -n "$fixed" ]]; then printf '### Fixed\n\n%s\n' "$fixed"; fi
  if [[ -z "$new$fixed" ]]; then echo 'No changes in the app.'; fi
fi
