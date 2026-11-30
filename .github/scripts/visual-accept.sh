#!/usr/bin/env bash
# Accepts the baselines ci rendered for a pull request, in the three steps visual-accept.yml runs:
#
#   prepare        Checks the actor can write and the branch is not a fork's, marks the visual
#                  comment as in progress, and finds ci's run for the head commit. Writes `branch`,
#                  `sha` and `run` to $GITHUB_OUTPUT.
#   commit <dir>   In <dir>, a checkout of that commit: checks the branch has not moved, copies the
#                  run's baselines in, commits and pushes.
#   restore        After a failure, puts the box back in the comment with a link to this run, in
#                  place of an earlier failure's link.
#
# It runs from the default branch's copy of this file, and pushes as the repository's GitHub App
# (app-push.sh), so the push starts ci. It copies only files named like a baseline that start as a
# PNG does, and runs nothing from the artifact or the branch.
#
#   GH_TOKEN, GH_REPO  the token and this repository
#   PR_NUMBER          the pull request
#   COMMENT_ID         the visual comment
#   RUN_URL            this workflow's run
#   ACTOR              who ticked the box (prepare, commit)
#   BRANCH, SHA        the pull request's branch and head commit (commit)
#   CI_RUN_ID          ci's run for that commit (commit)
#   CI_APP_ID, CI_APP_PRIVATE_KEY_BASE64  the App that pushes (commit)
set -euo pipefail

SCRIPTS=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
readonly SCRIPTS
# shellcheck source=.github/scripts/visual-common.sh
source "$SCRIPTS/visual-common.sh"
readonly BASELINE_DIR=site/test/visual/__screenshots__
readonly BASELINE_NAME='^[a-z0-9][a-z0-9-]*-(desktop|mobile)-linux\.png$'
readonly PNG_MAGIC=89504e470d0a1a0a
readonly IN_PROGRESS='⏳ Accepting the baselines'
readonly FAILED='❌ The last accept failed'

repo=${GH_REPO:?}
comment_id=${COMMENT_ID:?}
run_url=${RUN_URL:?}

fail() { # message
  echo "::error::$1"
  exit 1
}

rewrite_comment() { # sed expressions
  local body
  body=$(mktemp)
  gh api "repos/$repo/issues/comments/$comment_id" --jq .body > "$body"
  sed -E "$@" "$body" > "$body.new"
  gh api -X PATCH "repos/$repo/issues/comments/$comment_id" -F body=@"$body.new" > /dev/null
}

prepare() {
  local actor=${ACTOR:?} number=${PR_NUMBER:?}
  local permission pull branch sha run

  permission=$(gh api "repos/$repo/collaborators/$actor/permission" --jq .permission)
  case "$permission" in
    admin | maintain | write) echo "$actor has $permission access" ;;
    *) fail "$actor has '$permission' access; accepting baselines needs write" ;;
  esac

  pull=$(gh pr view "$number" --json headRefName,headRefOid,isCrossRepository)
  if [ "$(jq -r .isCrossRepository <<< "$pull")" != false ]; then
    fail "Refusing to push to a fork's branch"
  fi
  branch=$(jq -r .headRefName <<< "$pull")
  sha=$(jq -r .headRefOid <<< "$pull")
  if [[ ! $sha =~ ^[0-9a-f]{40}$ ]] || ! git check-ref-format "refs/heads/$branch"; then
    fail "Not a branch and a commit: '$branch', '$sha'"
  fi

  rewrite_comment \
    -e "s|^- \[x\] \*\*Accept these screenshots.*$ACCEPT_MARKER|$IN_PROGRESS ([run]($run_url)) $ACCEPT_MARKER|"

  run=$(gh run list --workflow ci.yml --commit "$sha" --status completed --json databaseId,event \
    --jq '[.[] | select(.event == "pull_request" or .event == "workflow_dispatch")][0].databaseId // empty')
  if [ -z "$run" ]; then
    fail "No finished ci run for $sha. Wait for ci, then tick the box again."
  fi

  {
    echo "branch=$branch"
    echo "sha=$sha"
    echo "run=$run"
  } >> "${GITHUB_OUTPUT:?}"
}

is_baseline() { # file
  [[ "$(basename "$1")" =~ $BASELINE_NAME ]] && [ -f "$1" ] && [ ! -L "$1" ] \
    && [ "$(head -c 8 "$1" | od -An -tx1 | tr -d ' \n')" = "$PNG_MAGIC" ]
}

commit() { # the checkout of the pull request's head
  local checkout=$1 actor=${ACTOR:?} branch=${BRANCH:?} sha=${SHA:?} run=${CI_RUN_ID:?}
  local head downloaded file copied=0

  head=$(git -C "$checkout" ls-remote origin "refs/heads/$branch" | cut -f1)
  if [ "$head" != "$sha" ]; then
    fail "The branch moved to ${head:-nothing} after ci ran on $sha. Wait for the new run, then tick again."
  fi

  downloaded=$(mktemp -d)
  if ! gh run download "$run" --name visual-baselines --dir "$downloaded"; then
    fail "ci run $run has no visual-baselines artifact (it is uploaded only when the screenshots changed)."
  fi

  mkdir -p "$checkout/$BASELINE_DIR"
  shopt -s nullglob
  for file in "$downloaded"/*; do
    if is_baseline "$file"; then
      cp -- "$file" "$checkout/$BASELINE_DIR/$(basename "$file")"
      copied=$((copied + 1))
    else
      echo "::warning::Skipped $(basename "$file"): not a baseline"
    fi
  done
  shopt -u nullglob

  cd "$checkout"
  git add -- "$BASELINE_DIR"
  if [ "$copied" = 0 ] || git diff --cached --quiet; then
    fail "The baselines from run $run match the committed ones; nothing to accept."
  fi
  git config user.name "github-actions[bot]"
  git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
  git commit -m "Accept the site's visual baselines" \
    -m "Rendered by ci run $run, accepted by @$actor in the pull request's visual comment."
  "$SCRIPTS/app-push.sh" "$branch"
}

restore() {
  rewrite_comment \
    -e "/^$FAILED/d" \
    -e "s|^$IN_PROGRESS.*$ACCEPT_MARKER|$ACCEPT_BOX|" \
    -e "s|^- \[x\] (\*\*Accept these screenshots.*$ACCEPT_MARKER)|- [ ] \1|" \
    -e "s|$ACCEPT_MARKER$|$ACCEPT_MARKER\n\n$FAILED: see [its run]($run_url).|"
}

case "${1:-}" in
  prepare) prepare ;;
  commit) commit "${2:?commit needs the checkout directory}" ;;
  restore) restore ;;
  *)
    echo "usage: $0 prepare | commit <checkout> | restore" >&2
    exit 2
    ;;
esac
