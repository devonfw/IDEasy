#!/usr/bin/env bash
# Shared by the commit wrapper and pre-push hook; source this file.

harness_fail() { echo "[harness] $*" >&2; exit 1; }

harness_cleanup() {
  local rc=$?
  rm -rf -- "$HARNESS_DIR"
  exit $rc
}

harness_init() {
  SOURCE=$(git rev-parse --show-toplevel) || harness_fail "Not inside a Git repository."
  cd "$SOURCE" || exit 1
  HARNESS_DIR=$(mktemp -d "${TMPDIR:-/tmp}/ideasy-qa.XXXXXX") || exit 1
  SNAPSHOT="$HARNESS_DIR/repository"
  mkdir "$HARNESS_DIR/no-hooks"
  trap harness_cleanup EXIT
  trap 'exit 130' INT
  trap 'exit 143' TERM
}

# Clear inherited Git state and keep child processes from consuming the pre-push ref list.
harness_run() (
  unset $(git rev-parse --local-env-vars)
  "$@"
) </dev/null

harness_snapshot() {
  local revision=$1
  local tree=${2:-}
  local base
  harness_run git -c core.hooksPath="$HARNESS_DIR/no-hooks" clone \
    --quiet --shared --no-checkout -- "$SOURCE" "$SNAPSHOT" \
    || harness_fail "Cannot create isolated local clone."
  harness_run git -C "$SNAPSHOT" config core.hooksPath "$HARNESS_DIR/no-hooks"
  if [[ -n $revision ]]; then
    harness_run git -C "$SNAPSHOT" checkout --quiet --detach "$revision" \
      || harness_fail "Cannot check out $revision."
  fi
  if [[ -n $tree ]]; then
    harness_run git -C "$SNAPSHOT" read-tree --reset -u "$tree" \
      || harness_fail "Cannot materialize staged files."
  fi
  # A local clone's origin/main refers to the source's local main, not its remote-tracking ref.
  if base=$(git rev-parse --verify refs/remotes/origin/main 2>/dev/null); then
    harness_run git -C "$SNAPSHOT" update-ref refs/remotes/origin/main "$base"
  else
    harness_run git -C "$SNAPSHOT" update-ref -d refs/remotes/origin/main
  fi
}

harness_check() {
  # Use the current harness even when checking an older commit that predates these scripts.
  harness_run bash "$SOURCE/check.sh" --directory "$SNAPSHOT" "$@"
}
