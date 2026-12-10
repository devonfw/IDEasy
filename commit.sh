#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
source "$SCRIPT_DIR/git-hooks/harness.sh"

# Only accept options that cannot add unstaged files or change the selected paths.
ARGS=()
CHECK_ARGS=(--fix)
ALLOW_UNCHANGED=false
while (($#)); do
  case "$1" in
    -m|--message|-F|--file)
      [[ $# -ge 2 ]] || harness_fail "$1 requires a value."
      ARGS+=("$1" "$2")
      shift ;;
    --quick) CHECK_ARGS+=(--quick) ;;
    --amend|--allow-empty)
      ALLOW_UNCHANGED=true
      ARGS+=("$1") ;;
    --message=*|--file=*|--no-edit|-e|--edit|-s|--signoff|-v|--verbose|-q|--quiet)
      ARGS+=("$1") ;;
    -h|--help)
      echo "Usage: bash commit.sh [--quick] [-m MESSAGE | -F FILE] [--amend] [--no-edit]"
      echo "Formats, lints, builds and tests an isolated staged snapshot, then commits."
      echo "  --quick  Skip build and tests; run formatting and lint only."
      echo "Use ordinary git commit for other options or intermediate checkpoints."
      exit 0 ;;
    *) harness_fail "Unsupported commit option: $1. Stage files first, or use ordinary git commit." ;;
  esac
  shift
done

harness_init
TREE=$(git write-tree) || harness_fail "Resolve conflicts before using the commit wrapper."
HEAD_BEFORE=$(git rev-parse --verify HEAD 2>/dev/null || :)
BRANCH_BEFORE=$(git symbolic-ref -q HEAD || :)
if [[ -n $HEAD_BEFORE ]]; then
  HEAD_TREE=$(git rev-parse --verify "$HEAD_BEFORE^{tree}") \
    || harness_fail "Cannot resolve the current commit's tree."
else
  HEAD_TREE=$(git hash-object -t tree --stdin </dev/null) \
    || harness_fail "Cannot determine the empty tree."
fi
MERGE_HEAD=$(git rev-parse --git-path MERGE_HEAD) || harness_fail "Cannot locate merge state."
if [[ $TREE == "$HEAD_TREE" && ! -f $MERGE_HEAD ]] && ! $ALLOW_UNCHANGED; then
  harness_fail "Nothing staged to commit. Stage changes or use --allow-empty."
fi
harness_snapshot "$HEAD_BEFORE" "$TREE"
BASE_ARGS=(--base HEAD)
if [[ -z $HEAD_BEFORE ]]; then BASE_ARGS=(--all); fi
harness_check "${CHECK_ARGS[@]}" "${BASE_ARGS[@]}"

harness_run git -C "$SNAPSHOT" diff --no-ext-diff --no-textconv --binary --full-index \
  >"$HARNESS_DIR/fixes.patch"
[[ $(git write-tree) == "$TREE" \
  && $(git rev-parse --verify HEAD 2>/dev/null || :) == "$HEAD_BEFORE" \
  && $(git symbolic-ref -q HEAD || :) == "$BRANCH_BEFORE" ]] \
  || harness_fail "HEAD or staged files changed while checking; retry the commit."
if [[ -s $HARNESS_DIR/fixes.patch ]]; then
  # --index deliberately rejects fixes to partially staged files, preserving unstaged edits.
  git apply --check --index "$HARNESS_DIR/fixes.patch" \
    || harness_fail "Cannot safely apply fixes over unstaged edits. Stage or stash those edits and retry. Nothing was changed."
  git apply --index "$HARNESS_DIR/fixes.patch" \
    || harness_fail "Cannot apply formatting fixes."
  echo "[commit] Formatting fixes applied to the worktree and index."
fi
git commit "${ARGS[@]}"
