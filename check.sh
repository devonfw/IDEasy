#!/usr/bin/env bash
set -eo pipefail

usage() {
  echo "Usage: bash check.sh [--fix] [--quick] [--base REF | --all] [--directory DIR]"
  echo "  --fix       Apply formatting fixes instead of rejecting them."
  echo "  --quick     Run formatting and lint only (no build/tests)."
  echo "  --base REF  Check Java files changed against REF (default: origin/main)."
  echo "  --all       Check all Java files; no Git metadata required."
  echo "  --directory DIR  Check this source directory instead of the script's directory."
}
fail() { echo "[check] $*" >&2; exit 1; }

FIX=false
QUICK=false
BASE=origin/main
CHECK_DIR=$(cd "$(dirname "$0")" && pwd)
while (($#)); do
  case "$1" in
    --fix) FIX=true ;;
    --quick) QUICK=true ;;
    --base)
      [[ $# -ge 2 && -n $2 && $2 != -* ]] || fail "--base requires a Git ref."
      BASE=$2
      shift ;;
    --all) BASE= ;;
    --directory)
      [[ $# -ge 2 && -n $2 ]] || fail "--directory requires a directory."
      CHECK_DIR=$2
      shift ;;
    -h|--help) usage; exit 0 ;;
    *) usage >&2; fail "Unknown argument: $1" ;;
  esac
  shift
done

CHECK_DIR=$(cd "$CHECK_DIR" && pwd) || fail "Cannot access source directory."
cd "$(dirname "$0")"
if [[ -z ${IDE_HOME:-} && -n ${IDE_ROOT:-} ]]; then
  source "$IDE_ROOT/_ide/installation/functions"
fi
cd "$CHECK_DIR"
command -v mvn >/dev/null 2>&1 || fail "Maven is required."

INCLUDES='**/*.java'
if [[ -n $BASE ]]; then
  git rev-parse --verify "$BASE^{commit}" >/dev/null \
    || fail "Cannot resolve '$BASE'. Fetch it, use --base REF, or use --all."
  MERGE_BASE=$(git merge-base "$BASE" HEAD) \
    || fail "Cannot find a merge base for '$BASE'. Fetch the missing history, or use --all."
  CHANGED=$(git -c core.quotePath=false diff --name-only --diff-filter=ACMRT "$MERGE_BASE" -- '*.java') \
    || fail "Cannot determine changed Java files."
  INCLUDES=
  while IFS= read -r file; do
    case "$file" in
      */src/main/java/*.java|*/src/test/java/*.java)
        INCLUDES+="${INCLUDES:+,}${file#*/src/*/java/}" ;;
    esac
  done <<<"$CHANGED"
fi

GOAL=spotless:check
if $FIX; then GOAL=spotless:apply; fi
echo "[check] Formatting: $GOAL"
mvn -q -ntp "$GOAL" "-Dspotless.ratchetFrom=$BASE" -pl '!documentation' \
  || fail "Formatting failed. Apply fixes with: bash check.sh --fix"

if [[ -n $INCLUDES ]]; then
  echo "[check] Checkstyle: $INCLUDES"
  mvn -q -ntp checkstyle:check "-Dcheckstyle.includes=$INCLUDES" \
    -pl '!documentation,!com.devonfw.tools.IDEasy.dev:ide' \
    || fail "Checkstyle failed."
fi

if ! $QUICK; then
  echo "[check] Build + tests (excluding documentation)"
  mvn -ntp verify -pl '!documentation' || fail "Build/tests failed."
fi
echo "[check] OK."
