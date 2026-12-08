#!/usr/bin/env bash
set -euo pipefail

repo=Droid-ify/client
tag=$(gh api "repos/$repo/releases/latest" --jq '.tag_name')
if [[ ! "$tag" =~ ^v[0-9]+([.][0-9]+)*$ ]]; then
  echo "::error::Unsupported stable Droid-ify release tag: $tag" >&2
  exit 1
fi

git fetch --no-tags "https://github.com/$repo.git" "refs/tags/$tag"
printf '%s\n' "$tag"
