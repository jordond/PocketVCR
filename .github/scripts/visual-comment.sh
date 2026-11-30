#!/usr/bin/env bash
# Posts or updates the visual comment on the pull request a ci run belongs to: what the run's
# `site visual` job found, with links to its artifacts. Comments when the pull request changes the
# site, when the job failed, or when the comment is already there.
#
# Runs with a token that can write, so it reads only names, ids and conclusions from the API:
# never an artifact's content, and nothing from the pull request's branch. It finds the pull
# request by the run's head commit, never by the branch name.
#
#   GH_TOKEN, GH_REPO  the token and this repository
#   RUN_ID, RUN_URL    the ci run
#   HEAD_SHA           the commit the run was for
#   HEAD_REPO          the repository that commit was pushed to (a fork's, for a fork's pull request)
set -euo pipefail

# shellcheck source=.github/scripts/visual-common.sh
source "$(dirname "${BASH_SOURCE[0]}")/visual-common.sh"

repo=${GH_REPO:?}
run_id=${RUN_ID:?}
run_url=${RUN_URL:?}
head_sha=${HEAD_SHA:?}
head_repo=${HEAD_REPO:?}
server=${GITHUB_SERVER_URL:-https://github.com}

if [[ ! $head_sha =~ ^[0-9a-f]{40}$ ]] || [[ ! $run_id =~ ^[0-9]+$ ]]; then
  echo "::error::Not a commit and a run: '$head_sha', '$run_id'"
  exit 1
fi

pulls=$(gh pr list --state open --limit 200 --json number,headRefOid,headRepository,headRepositoryOwner)
number=$(jq -r --arg sha "$head_sha" --arg repo "$head_repo" '
  [.[] | select(.headRefOid == $sha and (.headRepositoryOwner.login + "/" + .headRepository.name) == $repo) | .number][0] // empty
' <<< "$pulls")
if [ -z "$number" ]; then
  echo "No open pull request has $head_sha at its head."
  exit 0
fi

jobs=$(gh api "repos/$repo/actions/runs/$run_id/jobs?per_page=100" --paginate)
conclusion=$(jq -rs '[.[].jobs[] | select(.name == "site visual") | .conclusion][0] // empty' <<< "$jobs")

comments=$(gh api "repos/$repo/issues/$number/comments?per_page=100" --paginate)
existing=$(jq -rs --arg marker "$VISUAL_MARKER" '
  [.[][] | select(.user.login == "github-actions[bot]" and (.body | contains($marker))) | .id][0] // empty
' <<< "$comments")

site_changed=$(gh pr view "$number" --json files --jq '[.files[].path | select(startswith("site/"))] | length')

if [ "$conclusion" != failure ] && [ -z "$existing" ] && [ "$site_changed" = 0 ]; then
  echo "Nothing to say: the site is unchanged and its screenshots match."
  exit 0
fi

artifacts=$(gh api "repos/$repo/actions/runs/$run_id/artifacts?per_page=100")
link() { # artifact name -> markdown link, or nothing
  jq -r --arg name "$1" --arg base "$server/$repo/actions/runs/$run_id/artifacts" '
    [.artifacts[] | select(.name == $name) | "[\(.name)](\($base)/\(.id))"][0] // empty
  ' <<< "$artifacts"
}
shots=$(link site-screenshots)
baselines=$(link visual-baselines)
report=$(link visual-report)

body=$(mktemp)
{
  echo "$VISUAL_MARKER"
  case "$conclusion" in
    success) echo '### ✅ Site screenshots match their baselines' ;;
    failure) echo '### ❌ Site screenshots changed' ;;
    *) echo "### ⚠️ Site visual check did not finish (${conclusion:-not run})" ;;
  esac
  echo
  echo '| | |'
  echo '| --- | --- |'
  echo "| **Commit** | $head_sha |"
  echo "| **Run** | $run_url |"
  if [ -n "$shots" ]; then echo "| **Screenshots** | $shots |"; fi
  if [ -n "$report" ]; then echo "| **Diffs** | $report (open index.html) |"; fi
  if [ -n "$baselines" ]; then echo "| **New baselines** | $baselines |"; fi
  echo
  if [ "$conclusion" = failure ] && [ -n "$baselines" ]; then
    if [ "$head_repo" = "$repo" ]; then
      echo "$ACCEPT_BOX"
    else
      # shellcheck disable=SC2016 # the backticks are Markdown
      echo 'If the change is intended, unzip the new baselines into `site/test/visual/__screenshots__/` and commit them to this branch.'
    fi
    echo
  fi
  echo '_Updates when ci finishes on a new commit._'
} > "$body"

if [ -n "$existing" ]; then
  gh api -X PATCH "repos/$repo/issues/comments/$existing" -F body=@"$body" > /dev/null
  echo "Updated the comment on #$number."
else
  gh api -X POST "repos/$repo/issues/$number/comments" -F body=@"$body" > /dev/null
  echo "Commented on #$number."
fi
