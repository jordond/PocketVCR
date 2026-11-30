#!/usr/bin/env bash
# Pushes HEAD of the checkout it runs in to a branch, as the repository's GitHub App.
#
# A push with a workflow's own token starts ci held for an approval, and `gate` from a run started
# by hand does not count for a pull request. A push by the App starts ci as any other push does.
#
# Asks GitHub for a token of the App's installation that can write this repository's contents and
# nothing else, and hands it to git for the one push. The token is never printed or written down.
#
#   usage: app-push.sh <branch>
#
#   CI_APP_ID                  the App's id
#   CI_APP_PRIVATE_KEY_BASE64  the App's private key, its .pem file in base64
#   GH_REPO                    this repository, owner/name
set -euo pipefail

readonly API=https://api.github.com

branch=${1:?usage: app-push.sh <branch>}
repo=${GH_REPO:?}
app=${CI_APP_ID:?The ci-commit environment has no CI_APP_ID}
: "${CI_APP_PRIVATE_KEY_BASE64:?The ci-commit environment has no CI_APP_PRIVATE_KEY_BASE64}"

fail() { # message
  echo "::error::$1"
  exit 1
}

base64url() {
  openssl base64 -A | tr '+/' '-_' | tr -d '='
}

if [[ ! $app =~ ^[0-9]+$ ]]; then
  fail "CI_APP_ID is not an App id"
fi
if ! git check-ref-format "refs/heads/$branch"; then
  fail "Not a branch: '$branch'"
fi

umask 077
key=$(mktemp)
trap 'rm -f "$key"' EXIT
if ! base64 -d <<< "$CI_APP_PRIVATE_KEY_BASE64" > "$key" 2> /dev/null || ! openssl pkey -in "$key" -noout 2> /dev/null; then
  fail "CI_APP_PRIVATE_KEY_BASE64 is not a private key in base64"
fi

# GitHub refuses a token that claims to be issued in its future, or to last more than ten minutes.
now=$(date +%s)
unsigned="$(printf '{"alg":"RS256","typ":"JWT"}' | base64url).$(printf '{"iat":%d,"exp":%d,"iss":"%s"}' "$((now - 60))" "$((now + 300))" "$app" | base64url)"
jwt="$unsigned.$(printf '%s' "$unsigned" | openssl dgst -sha256 -sign "$key" -binary | base64url)"

as_app() { # curl arguments
  curl -fsS -H "Authorization: Bearer $jwt" -H 'Accept: application/vnd.github+json' \
    -H 'X-GitHub-Api-Version: 2022-11-28' "$@"
}

if ! installation=$(as_app "$API/repos/$repo/installation" | jq -er .id); then
  fail "The App $app is not installed on $repo, or its key is not this one"
fi
request=$(jq -cn --arg name "${repo#*/}" '{repositories: [$name], permissions: {contents: "write"}}')
if ! token=$(as_app -X POST "$API/app/installations/$installation/access_tokens" -d "$request" | jq -er .token); then
  fail "The App $app cannot write the contents of $repo"
fi
echo "::add-mask::$token"

# The checkout keeps no credentials. git asks this helper, which reads the token from the
# environment: it is on no command line and in no file.
# shellcheck disable=SC2016 # the helper's shell expands it, not this one
APP_TOKEN=$token git \
  -c credential.helper= \
  -c credential.helper='!f() { echo username=x-access-token; echo "password=$APP_TOKEN"; }; f' \
  push origin "HEAD:refs/heads/$branch"
