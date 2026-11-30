#!/usr/bin/env bash
# Writes the checksum of the Kotlin Toolchain the `kotlin` wrapper names to `kotlin` and
# `kotlin.bat`, and the version to `kotlin.bat`. When that changed a file, commits it, pushes it to
# HEAD_REF and starts ci there: a push made with the workflow's token starts no workflow itself.
#
#   HEAD_REF  the pull request's branch
#   GH_TOKEN  a token that can push to it and start a workflow
set -euo pipefail

branch=${HEAD_REF:?}

version=$(sed -n 's/^kotlin_cli_version=\([A-Za-z0-9._+-]*\)$/\1/p' kotlin)
if [ -z "$version" ]; then
  echo "::error::No kotlin_cli_version in kotlin"
  exit 1
fi

url="https://packages.jetbrains.team/maven/p/amper/amper/org/jetbrains/kotlin/kotlin-cli/$version/kotlin-cli-$version-dist.tgz"
sha=$(curl -fsSL --retry 5 "$url" | sha256sum | cut -d' ' -f1)
if [[ ! $sha =~ ^[0-9a-f]{64}$ ]]; then
  echo "::error::No checksum for $url"
  exit 1
fi

sed -i "s/^kotlin_cli_sha256=.*/kotlin_cli_sha256=$sha/" kotlin
sed -i "s/^set kotlin_cli_sha256=.*/set kotlin_cli_sha256=$sha/" kotlin.bat
sed -i "s/^set kotlin_cli_version=.*/set kotlin_cli_version=$version/" kotlin.bat
if git diff --quiet -- kotlin kotlin.bat; then
  echo "The checksum is current."
  exit 0
fi

git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git commit -m "chore(deps): the Kotlin Toolchain $version checksum" -- kotlin kotlin.bat
git push origin "HEAD:refs/heads/$branch"
gh workflow run ci.yml --ref "$branch" -f app=always
