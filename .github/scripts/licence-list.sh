#!/usr/bin/env bash
# Commits the licence list ci regenerated for a pull request, or offers it in a comment, in the
# steps licence-comment.yml and licence-accept.yml run:
#
#   find           Finds the pull request a ci run belongs to and whether the run uploaded a
#                  regenerated list. Writes `artifact`, `number`, `branch`, `sha` and `author` to
#                  $GITHUB_OUTPUT. With no list, rewrites a licence comment that is already there.
#   review <dir>   In <dir>, a checkout of the run's commit: copies the list in. Commits it when
#                  only versions moved and Renovate wrote the pull request. Otherwise posts the
#                  licence comment: what changed, and a box that accepts it.
#   prepare        Checks who ticked the box can write, the branch is not a fork's and its head is
#                  still the commit the comment names, and marks the comment as in progress. Writes
#                  `branch`, `sha` and `run` (the ci run the comment names) to $GITHUB_OUTPUT.
#   accept <dir>   In <dir>, a checkout of that commit: copies the run's list in, commits, pushes
#                  and starts ci on the branch.
#   restore        After a failed accept, puts the box back in the comment with a link to this run.
#
# It runs with a token that can push, from the default branch's copy of this file. It reads the
# artifact as data: it copies `libraries.json` and the files in `texts/` named like a licence text,
# and runs nothing from the artifact or the branch.
#
#   GH_TOKEN, GH_REPO  the token and this repository
#   RUN_ID             the ci run (find, review, accept)
#   RUN_URL            the ci run (find, review), or this workflow's run (prepare, restore)
#   HEAD_SHA           the commit the ci run was for (find)
#   NUMBER             the pull request (review, prepare, accept)
#   BRANCH, SHA        the pull request's branch and head commit (review, accept)
#   AUTHOR             who opened the pull request (review)
#   ACTOR              who ticked the box (prepare, accept)
#   COMMENT_ID         the licence comment (prepare, restore)
set -euo pipefail

readonly LIST_DIR=mobile/core/composeResources/files/licences
readonly TEXT_NAME='^[a-z0-9][a-z0-9.-]*\.txt$'
readonly MAX_BYTES=1048576
readonly MAX_ROWS=60
readonly ARTIFACT=licence-list
readonly RENOVATE='renovate[bot]'
readonly SUBJECT='Regenerate the licence list'

# Marks the comment as the licence one. The `if` of licence-accept.yml's job matches it and the
# ticked box: change it with these.
readonly LICENCE_MARKER='<!-- licence-list -->'
# Ends the line that holds the accept box, whatever state it is in.
readonly ACCEPT_MARKER='<!-- accept-licences -->'
readonly ACCEPT_BOX="- [ ] **Accept the regenerated licence list** (commits it to this branch) $ACCEPT_MARKER"
readonly IN_PROGRESS='⏳ Accepting the licence list'
readonly FAILED='❌ The last accept failed'
# Names the commit and the ci run a comment's box accepts: `<!-- licence-run <sha> <run> -->`.
readonly RUN_MARKER='licence-run'

repo=${GH_REPO:?}

fail() { # message
  echo "::error::$1"
  exit 1
}

output() { # name=value ...
  printf '%s\n' "$@" >> "${GITHUB_OUTPUT:?}"
}

comment_id() { # pull request -> the licence comment's id, or nothing
  gh api "repos/$repo/issues/$1/comments?per_page=100" --paginate \
    | jq -rs --arg marker "$LICENCE_MARKER" '
        [.[][] | select(.user.login == "github-actions[bot]" and (.body | contains($marker))) | .id][0] // empty'
}

put_comment() { # pull request, body file
  local existing
  existing=$(comment_id "$1")
  if [ -n "$existing" ]; then
    gh api -X PATCH "repos/$repo/issues/comments/$existing" -F body=@"$2" > /dev/null
    echo "Updated the comment on #$1."
  else
    gh api -X POST "repos/$repo/issues/$1/comments" -F body=@"$2" > /dev/null
    echo "Commented on #$1."
  fi
}

rewrite_comment() { # sed expressions
  local id=${COMMENT_ID:?} body
  body=$(mktemp)
  gh api "repos/$repo/issues/comments/$id" --jq .body > "$body"
  sed -E "$@" "$body" > "$body.new"
  gh api -X PATCH "repos/$repo/issues/comments/$id" -F body=@"$body.new" > /dev/null
}

locate() {
  local run=${RUN_ID:?} run_url=${RUN_URL:?} sha=${HEAD_SHA:?}
  local number pull count existing conclusion body

  if [[ ! $sha =~ ^[0-9a-f]{40}$ ]] || [[ ! $run =~ ^[0-9]+$ ]]; then
    fail "Not a commit and a run: '$sha', '$run'"
  fi

  number=$(gh pr list --state open --limit 200 --json number,headRefOid,isCrossRepository \
    | jq -r --arg sha "$sha" '[.[] | select(.headRefOid == $sha and .isCrossRepository == false) | .number][0] // empty')
  if [ -z "$number" ]; then
    echo "No open pull request of this repository has $sha at its head."
    output artifact=false
    return
  fi

  count=$(gh api "repos/$repo/actions/runs/$run/artifacts?per_page=100" \
    --jq "[.artifacts[] | select(.name == \"$ARTIFACT\" and .expired == false)] | length")
  if [ "$count" != 0 ]; then
    pull=$(gh api "repos/$repo/pulls/$number")
    output artifact=true "number=$number" "sha=$sha" \
      "branch=$(jq -r .head.ref <<< "$pull")" "author=$(jq -r .user.login <<< "$pull")"
    return
  fi

  output artifact=false
  existing=$(comment_id "$number")
  if [ -z "$existing" ]; then
    echo "Nothing to say: ci regenerated no licence list."
    return
  fi
  conclusion=$(gh api "repos/$repo/actions/runs/$run/jobs?per_page=100" --paginate \
    | jq -rs '[.[].jobs[] | select(.name == "app-test") | .conclusion][0] // empty')
  body=$(mktemp)
  {
    echo "$LICENCE_MARKER"
    case "$conclusion" in
      success | skipped) echo '### ✅ Licence list is current' ;;
      *) echo "### ⚠️ ci regenerated no licence list (app-test: ${conclusion:-not run})" ;;
    esac
    echo
    echo '| | |'
    echo '| --- | --- |'
    echo "| **Commit** | $sha |"
    echo "| **Run** | $run_url |"
    echo
    echo '_Updates when ci finishes on a new commit._'
  } > "$body"
  put_comment "$number" "$body"
}

is_data() { # file: a regular file of text, of a sane size
  [ -f "$1" ] && [ ! -L "$1" ] && [ "$(wc -c < "$1")" -le "$MAX_BYTES" ] && [ "$(tr -d '\0' < "$1" | wc -c)" -eq "$(wc -c < "$1")" ]
}

# Copies the list ci regenerated over the committed one and stages it.
stage() { # checkout, ci run
  local checkout=$1 run=$2 downloaded file name
  local target="$checkout/$LIST_DIR"

  downloaded=$(mktemp -d)
  if ! gh run download "$run" --name "$ARTIFACT" --dir "$downloaded"; then
    fail "ci run $run has no $ARTIFACT artifact (it is uploaded only when the list is stale and can be regenerated)."
  fi
  if [ "$(find "$downloaded" -mindepth 1 -maxdepth 1 | sort | tr '\n' ' ')" != "$downloaded/libraries.json $downloaded/texts " ] \
    || [ ! -d "$downloaded/texts" ] || [ -L "$downloaded/texts" ]; then
    fail "The $ARTIFACT artifact is not libraries.json and texts/"
  fi
  if ! is_data "$downloaded/libraries.json" || ! jq -e '.libraries | type == "array"' "$downloaded/libraries.json" > /dev/null; then
    fail "libraries.json in the artifact is not a licence list"
  fi
  if [ "$(realpath "$target")" != "$(realpath "$checkout")/$LIST_DIR" ]; then
    fail "$LIST_DIR is not a plain directory on the branch"
  fi

  git -C "$checkout" rm -q -r --ignore-unmatch -- "$LIST_DIR/texts" "$LIST_DIR/libraries.json"
  mkdir -p "$target/texts"
  cp -- "$downloaded/libraries.json" "$target/libraries.json"
  shopt -s nullglob dotglob
  for file in "$downloaded"/texts/*; do
    name=$(basename "$file")
    if [[ ! $name =~ $TEXT_NAME ]] || ! is_data "$file"; then
      fail "texts/$name in the artifact is not a licence text"
    fi
    cp -- "$file" "$target/texts/$name"
  done
  shopt -u nullglob dotglob
  git -C "$checkout" add -A -- "$LIST_DIR"
}

staged() { # checkout: whether stage changed anything
  ! git -C "$1" diff --cached --quiet -- "$LIST_DIR"
}

# Whether the staged list differs from the committed one only in versions: the same libraries,
# every field but `version` equal, a `url` that changed only by its version, and the same texts.
only_versions() { # checkout
  local old
  git -C "$1" diff --cached --quiet -- "$LIST_DIR/texts" || return 1
  old=$(mktemp)
  git -C "$1" show "HEAD:$LIST_DIR/libraries.json" > "$old" || return 1
  jq -en --slurpfile old "$old" --slurpfile new "$1/$LIST_DIR/libraries.json" '
    def by_id: .libraries | map({key: .id, value: .}) | from_entries;
    ($old[0] | by_id) as $o | ($new[0] | by_id) as $n
    | ($new[0] | keys) == ["libraries"]
      and ($new[0].libraries | length) == ($n | length)
      and ($o | keys) == ($n | keys)
      and all($n | keys[]; . as $id | $o[$id] as $a | $n[$id] as $b
        | $a == $b
          or (($a | del(.version, .url)) == ($b | del(.version, .url))
            and ($a.version | type) == "string" and ($b.version | type) == "string"
            and ($a.url == $b.url
              or (($a.url | type) == "string" and ($a.url | split($a.version) | join($b.version)) == $b.url))))
  ' > /dev/null 2>&1
}

# The rows of the comment's table: one for each library added, removed or changed. Every value is
# cut down to a few plain characters, so nothing in the list can write Markdown into the comment.
changed_rows() { # checkout
  local old
  old=$(mktemp)
  git -C "$1" show "HEAD:$LIST_DIR/libraries.json" > "$old" 2> /dev/null || echo '{"libraries":[]}' > "$old"
  jq -rn --slurpfile old "$old" --slurpfile new "$1/$LIST_DIR/libraries.json" '
    def safe: tostring | gsub("[^A-Za-z0-9 ,._+()/-]"; "?") | .[0:80];
    def by_id: (.libraries // []) | map({key: (.id | tostring), value: .}) | from_entries;
    ($old[0] | by_id) as $o | ($new[0] | by_id) as $n
    | ( ($n | keys[]) as $id | select($o[$id] == null)
        | "| \($id | safe) | added | \($n[$id].version | safe), \($n[$id].licence | safe) |" ),
      ( ($o | keys[]) as $id | select($n[$id] == null)
        | "| \($id | safe) | removed | \($o[$id].version | safe), \($o[$id].licence | safe) |" ),
      ( ($n | keys[]) as $id | select($o[$id] != null and $o[$id] != $n[$id])
        | $o[$id] as $a | $n[$id] as $b
        | [($a | keys + ($b | keys) | unique[]) as $k | select($a[$k] != $b[$k]) | $k] as $fields
        | [ (select($a.version != $b.version) | "\($a.version | safe) → \($b.version | safe)"),
            (select($a.licence != $b.licence) | "**licence \($a.licence | safe) → \($b.licence | safe)**") ] as $detail
        | "| \($id | safe) | \($fields | join(", ") | safe) | \($detail | join(", ")) |" )
  '
}

push_commit() { # checkout, why, the `app` input ci starts with
  local checkout=$1 why=$2 app=$3 branch=${BRANCH:?} sha=${SHA:?} head

  if [[ ! $sha =~ ^[0-9a-f]{40}$ ]] || ! git check-ref-format "refs/heads/$branch"; then
    fail "Not a branch and a commit: '$branch', '$sha'"
  fi
  head=$(git -C "$checkout" ls-remote origin "refs/heads/$branch" | cut -f1)
  if [ "$head" != "$sha" ]; then
    fail "The branch moved to ${head:-nothing} after ci ran on $sha. Wait for the new run."
  fi

  cd "$checkout"
  git config user.name "github-actions[bot]"
  git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
  git commit -q -m "$SUBJECT" -m "$why"
  git push origin "HEAD:refs/heads/$branch"
  gh workflow run ci.yml --ref "$branch" -f "app=$app"
}

review() { # the checkout of the run's commit
  local checkout=$1 run=${RUN_ID:?} run_url=${RUN_URL:?} number=${NUMBER:?} sha=${SHA:?} author=${AUTHOR:?}
  local rows texts body

  stage "$checkout" "$run"
  body=$(mktemp)
  if ! staged "$checkout"; then
    # ci checks a pull request merged with its base, and regenerates the list for the branch alone.
    {
      echo "$LICENCE_MARKER"
      echo '### ⚠️ Licence list is stale only once merged with the base branch'
      echo
      echo 'The list is current for this branch alone. Update the branch from its base, and ci checks it again.'
      echo
      echo '| | |'
      echo '| --- | --- |'
      echo "| **Commit** | $sha |"
      echo "| **Run** | $run_url |"
      echo
      echo '_Updates when ci finishes on a new commit._'
    } > "$body"
    put_comment "$number" "$body"
    return
  fi

  # A second commit in a row means the generator and the check disagree: leave that to a person.
  # Starts ci with `always`, which compiles iOS too: Renovate merges this branch with no review.
  if [ "$author" = "$RENOVATE" ] && only_versions "$checkout" \
    && [ "$(git -C "$checkout" log -1 --format=%s)" != "$SUBJECT" ]; then
    push_commit "$checkout" "Written by ci run $run. Committed without a review: only versions moved." always
    return
  fi

  rows=$(changed_rows "$checkout")
  texts=$(git -C "$checkout" diff --cached --no-renames --name-status -- "$LIST_DIR/texts" \
    | sed "s|$LIST_DIR/||g" | tr -c 'A-Za-z0-9 ._/\n\t-' '?')
  {
    echo "$LICENCE_MARKER"
    echo "<!-- $RUN_MARKER $sha $run -->"
    echo '### ❌ Licence list is stale'
    echo
    # shellcheck disable=SC2016 # the backticks are Markdown
    echo 'The libraries this branch resolves differ from the committed `libraries.json`. ci regenerated it:'
    echo
    if [ -n "$rows" ]; then
      echo '| Library | Changed | |'
      echo '| --- | --- | --- |'
      head -n "$MAX_ROWS" <<< "$rows"
      if [ "$(wc -l <<< "$rows")" -gt "$MAX_ROWS" ]; then
        echo
        echo "…and more: the first $MAX_ROWS are shown."
      fi
      echo
    fi
    if [ -n "$texts" ]; then
      echo 'Licence texts added (A), removed (D) or changed (M):'
      echo
      echo '```'
      head -n "$MAX_ROWS" <<< "$texts"
      echo '```'
      echo
    fi
    echo '| | |'
    echo '| --- | --- |'
    echo "| **Commit** | $sha |"
    echo "| **Run** | $run_url |"
    echo
    echo "$ACCEPT_BOX"
    echo
    echo '_Updates when ci finishes on a new commit._'
  } > "$body"
  put_comment "$number" "$body"
}

prepare() {
  local actor=${ACTOR:?} number=${NUMBER:?} run_url=${RUN_URL:?}
  local permission pull branch sha named run

  permission=$(gh api "repos/$repo/collaborators/$actor/permission" --jq .permission)
  case "$permission" in
    admin | maintain | write) echo "$actor has $permission access" ;;
    *) fail "$actor has '$permission' access; accepting the licence list needs write" ;;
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
    -e "s|^- \[x\] \*\*Accept the regenerated licence list.*$ACCEPT_MARKER|$IN_PROGRESS ([run]($run_url)) $ACCEPT_MARKER|"

  named=$(gh api "repos/$repo/issues/comments/${COMMENT_ID:?}" --jq .body \
    | sed -n -E "s/^<!-- $RUN_MARKER ([0-9a-f]{40}) ([0-9]+) -->\$/\1 \2/p" | head -n 1)
  run=${named#* }
  if [ -z "$named" ]; then
    fail "The comment names no ci run."
  fi
  if [ "${named% *}" != "$sha" ]; then
    fail "The branch moved to $sha after the comment was written for ${named% *}. Wait for ci, then tick the box again."
  fi

  output "branch=$branch" "sha=$sha" "run=$run"
}

accept() { # the checkout of the pull request's head
  local checkout=$1 actor=${ACTOR:?} run=${RUN_ID:?} number=${NUMBER:?}

  stage "$checkout" "$run"
  if ! staged "$checkout"; then
    fail "The list from run $run matches the committed one; nothing to accept."
  fi
  push_commit "$checkout" "Written by ci run $run, accepted by @$actor in the licence comment of #$number." changed
}

restore() {
  local run_url=${RUN_URL:?}
  rewrite_comment \
    -e "/^$FAILED/d" \
    -e "s|^$IN_PROGRESS.*$ACCEPT_MARKER|$ACCEPT_BOX|" \
    -e "s|^- \[x\] (\*\*Accept the regenerated licence list.*$ACCEPT_MARKER)|- [ ] \1|" \
    -e "s|$ACCEPT_MARKER$|$ACCEPT_MARKER\n\n$FAILED: see [its run]($run_url).|"
}

case "${1:-}" in
  find) locate ;;
  review) review "${2:?review needs the checkout directory}" ;;
  prepare) prepare ;;
  accept) accept "${2:?accept needs the checkout directory}" ;;
  restore) restore ;;
  *)
    echo "usage: $0 find | review <checkout> | prepare | accept <checkout> | restore" >&2
    exit 2
    ;;
esac
