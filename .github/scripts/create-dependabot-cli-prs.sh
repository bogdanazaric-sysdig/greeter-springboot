#!/usr/bin/env bash
# Opens one PR per "create_pull_request" event in the JSON-lines output of `dependabot update`.
#
# Usage: create-dependabot-cli-prs.sh <ecosystem> <result.jsonl>
#   ecosystem: the Dependabot package manager the output came from (gradle, docker_compose, github_actions)
#
# Each PR goes on branch dependabot-cli/<ecosystem>/..., which is how the gate recognises these PRs, and is
# labelled "dependencies", "dependabot-cli" and its class:
#   easy   - any Docker image bump, or a semver patch bump
#   medium - a semver minor bump
#   (none) - a major bump, or versions that aren't semver
# An update is skipped when its branch already exists or an open PR has the same title (e.g. Dependabot's own).
#
# Env: BASE_BRANCH (default main), DRY_RUN=true to print what would happen without touching git or GitHub.
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "Usage: $0 <ecosystem> <result.jsonl>" >&2
  exit 2
fi
ecosystem=$1
input=$2
base=${BASE_BRANCH:-main}
dry_run=${DRY_RUN:-false}

run() {
  if [[ "$dry_run" == true ]]; then
    echo "  [dry run] $*"
  else
    "$@"
  fi
}

# Prints "major", "minor", "patch" or "unknown" for a version change.
semver_change() {
  local prev=${1#v} new=${2#v}
  prev=${prev%%[-+]*}
  new=${new%%[-+]*}
  local re='^[0-9]+(\.[0-9]+){0,2}$'
  if [[ ! "$prev" =~ $re || ! "$new" =~ $re ]]; then
    echo unknown
    return
  fi
  local pM pm nM nm
  IFS=. read -r pM pm _ <<<"$prev"
  IFS=. read -r nM nm _ <<<"$new"
  if (( 10#${pM:-0} != 10#${nM:-0} )); then
    echo major
  elif (( 10#${pm:-0} != 10#${nm:-0} )); then
    echo minor
  else
    echo patch
  fi
}

# Prints easy, medium or nothing for one create_pull_request event.
classify() {
  local event=$1
  if [[ "$ecosystem" == docker* ]]; then
    echo easy
    return
  fi
  local class=easy prev new
  while IFS=$'\t' read -r prev new; do
    case $(semver_change "$prev" "$new") in
      patch) ;;
      minor) class=medium ;;
      *) echo ""; return ;;
    esac
  done < <(jq -r '.data.dependencies[] | [."previous-version" // "", .version // ""] | @tsv' <<<"$event")
  echo "$class"
}

slug() {
  tr -c 'A-Za-z0-9._-' '-' <<<"$1" | sed -e 's/--*/-/g' -e 's/^-//' -e 's/-$//'
}

if [[ "$dry_run" != true ]]; then
  # Only create missing labels: creating labels needs the token's Issues permission, using them doesn't.
  existing_labels=$(gh label list --limit 500 --json name --jq '.[].name')
  ensure_label() {
    grep -qxF "$1" <<<"$existing_labels" && return
    if ! gh label create "$1" --color "$2" --description "$3"; then
      echo "::error::Cannot create label '$1'. Create it in the repo, or give DEPENDABOT_CLI_TOKEN the Issues permission." >&2
      exit 1
    fi
  }
  ensure_label dependencies   0366d6 "Dependency update"
  ensure_label dependabot-cli 5319e7 "Opened by the on-demand Dependabot workflow"
  ensure_label easy           0e8a16 "Dependabot: Docker bump or patch update"
  ensure_label medium         fbca04 "Dependabot: minor update"
  git config user.name "Dependabot CLI"
  git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
  git config advice.detachedHead false
  open_titles=$(gh pr list --state open --base "$base" --limit 500 --json title --jq '.[].title')
else
  open_titles=${OPEN_TITLES:-}
fi

created=0
skipped=0
while IFS= read -r event; do
  title=$(jq -r '.data."pr-title"' <<<"$event")
  body=$(jq -r '.data."pr-body"' <<<"$event")
  message=$(jq -r '.data."commit-message"' <<<"$event")
  base_sha=$(jq -r '.data."base-commit-sha"' <<<"$event")

  if (( $(jq '.data.dependencies | length' <<<"$event") == 1 )); then
    suffix=$(slug "$(jq -r '.data.dependencies[0] | "\(.name)-\(.version)"' <<<"$event")")
  else
    suffix=$(printf '%s' "$message" | shasum | cut -c1-12)
  fi
  branch="dependabot-cli/$ecosystem/$suffix"
  class=$(classify "$event")
  echo "PR: $title"
  echo "  branch=$branch class=${class:-none} base=$base_sha"

  if grep -qxF "$title" <<<"$open_titles"; then
    echo "  skipped: an open PR already has this title"
    skipped=$((skipped + 1))
    continue
  fi
  if [[ "$dry_run" != true ]] && git ls-remote --exit-code --heads origin "$branch" >/dev/null; then
    echo "  skipped: branch already exists"
    skipped=$((skipped + 1))
    continue
  fi

  run git checkout --quiet "$base_sha"
  run git checkout --quiet -b "$branch"

  while IFS= read -r file; do
    path=$(jq -r '(.directory + "/" + .name) | sub("^/+"; "")' <<<"$file")
    if [[ "$path" == /* || "/$path/" == */../* ]]; then
      echo "  refusing to write outside the repo: $path" >&2
      exit 1
    fi
    if [[ $(jq -r '.deleted' <<<"$file") == true ]]; then
      run git rm --quiet -f -- "$path"
    elif [[ "$dry_run" == true ]]; then
      echo "  [dry run] write $path ($(jq -r '.content_encoding // "utf-8"' <<<"$file"))"
    else
      mkdir -p "$(dirname "$path")"
      if [[ $(jq -r '.content_encoding // ""' <<<"$file") == base64 ]]; then
        jq -j '.content' <<<"$file" | base64 -d >"$path"
      else
        jq -j '.content' <<<"$file" >"$path"
      fi
      git add -- "$path"
    fi
  done < <(jq -c '.data."updated-dependency-files"[]' <<<"$event")

  run git commit --quiet -m "$message"
  run git push --quiet origin "$branch"

  labels=(--label dependencies --label dependabot-cli)
  [[ -n "$class" ]] && labels+=(--label "$class")
  run gh pr create --base "$base" --head "$branch" --title "$title" --body "$body" "${labels[@]}"
  open_titles+=$'\n'"$title"
  created=$((created + 1))
done < <(jq -c 'select(.type == "create_pull_request")' "$input")

echo "Created $created PR(s), skipped $skipped."
