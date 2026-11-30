#!/usr/bin/env bash
# Writes `app=true` or `app=false` to $GITHUB_OUTPUT: whether the change touches a file the app's
# jobs read. Asks GitHub to compare BASE and HEAD, so no history is fetched. Answers true when it
# cannot tell: a new branch, a failed compare, or 300 files or more, where the compare stops
# listing them.
#
#   EVENT      the workflow's event name
#   APP_INPUT  the `app` input of a run started by hand: anything but `changed` answers true
#   BASE       the commit or branch to compare from
#   HEAD       the commit to compare to
set -euo pipefail

# The compare lists at most this many files.
readonly FILE_LIMIT=300

answer() { # true|false, why
  echo "app=$1: $2"
  echo "app=$1" >> "${GITHUB_OUTPUT:-/dev/null}"
  exit 0
}

touches_app() { # path
  case "$1" in
    mobile/* | tools/* | contract/* | templates/* | libs.versions.toml | project.yaml | \
      kotlin | kotlin.bat | mise.toml | .editorconfig | .kit/kit.config.ts | .kit/package.json | .kit/bun.lock | \
      .github/workflows/ci.yml | .github/scripts/ci-*) return 0 ;;
  esac
  return 1
}

event=${EVENT:-}
base=${BASE:-}
head=${HEAD:-}

if [ "$event" = workflow_dispatch ] && [ "${APP_INPUT:-}" != changed ]; then
  answer true "started by hand with app=${APP_INPUT:-always}"
fi
if [[ ! $head =~ ^[0-9a-f]{40}$ ]]; then
  answer true "HEAD '$head' is not a commit"
fi
if [[ $base =~ ^0+$ ]]; then
  answer true "a new branch has no commit to compare from"
fi
if [[ ! $base =~ ^[A-Za-z0-9._/-]+$ ]] || [[ $base == *..* ]]; then
  answer true "BASE '$base' is not a commit or a branch"
fi

if ! comparison=$(gh api "repos/${GITHUB_REPOSITORY:?}/compare/$base...$head"); then
  answer true "the compare of $base and $head failed"
fi
if ! count=$(jq -er '.files | arrays | length' <<< "$comparison"); then
  answer true "the compare of $base and $head lists no files"
fi
if [ "$count" -ge "$FILE_LIMIT" ]; then
  answer true "$count files changed, and the compare lists no more than $FILE_LIMIT"
fi

# A moved file counts under both of its paths.
files=$(jq -r '.files[] | .filename, (.previous_filename // empty)' <<< "$comparison")
while IFS= read -r file; do
  if touches_app "$file"; then
    answer true "$file changed"
  fi
done <<< "$files"
answer false "none of the $count changed files is the app's"
