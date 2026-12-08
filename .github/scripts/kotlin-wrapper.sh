#!/usr/bin/env bash
# Writes the checksum of the Kotlin Toolchain the `kotlin` wrapper names to `kotlin` and
# `kotlin.bat`, and the version to `kotlin.bat`, with `kit deps wrapper`. When that changed a file,
# commits it, pushes it to HEAD_REF and starts ci there: a push made with the workflow's token starts
# no workflow itself. kit checks the checksum against the registry's own and writes nothing when the
# two differ.
#
#   HEAD_REF  the pull request's branch
#   GH_TOKEN  a token that can push to it and start a workflow
set -euo pipefail

branch=${HEAD_REF:?}

kit deps wrapper
version=$(sed -n 's/^kotlin_cli_version=\([A-Za-z0-9._+-]*\)$/\1/p' kotlin)
if git diff --quiet -- kotlin kotlin.bat; then
  echo "The checksum is current."
  exit 0
fi

git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git commit -m "chore(deps): the Kotlin Toolchain $version checksum" -- kotlin kotlin.bat
git push origin "HEAD:refs/heads/$branch"
gh workflow run ci.yml --ref "$branch" -f app=always
