#!/usr/bin/env bash
set -euo pipefail

PROJECT=$(cd "$(dirname "$0")/.." && pwd)
TEST_DIR=$(mktemp -d "${TMPDIR:-/tmp}/ideasy-harness-test.XXXXXX")
cleanup() {
  local status=$?
  if ((status != 0)); then
    for log in "$TEST_DIR"/*.log; do
      echo "=== $log ===" >&2
      cat "$log" >&2
    done
  fi
  rm -rf -- "$TEST_DIR"
  exit "$status"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
export GIT_CONFIG_NOSYSTEM=1 GIT_CONFIG_GLOBAL=/dev/null
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE
unset IDE_ROOT IDE_HOME

fail() { echo "FAIL: $*" >&2; exit 1; }
expect_failure() {
  if "$@" >"$TEST_DIR/failure.log" 2>&1; then
    fail "Unexpected success: $*"
  fi
}

mkdir "$TEST_DIR/bin"
cat >"$TEST_DIR/bin/mvn" <<'EOF'
#!/usr/bin/env bash
set -euo pipefail
if [[ ${QA_DRAIN_STDIN:-0} == 1 ]]; then cat >/dev/null; fi
printf '%s | %s\n' "$PWD" "$*" >>"$QA_LOG"
cat cli/src/main/java/example/*.java >>"$QA_LOG"
mkdir -p cli/target
echo generated >cli/target/build-output
if [[ -n ${QA_FAIL_GOAL:-} && " $* " == *" $QA_FAIL_GOAL "* ]]; then
  echo "Simulated Maven failure: $QA_FAIL_GOAL" >&2
  exit 1
fi
case " $* " in
  *" spotless:apply "*)
    sed -i 's/BAD_FORMAT/FORMATTED/g' cli/src/main/java/example/*.java
    if [[ -n ${QA_CONCURRENT_SOURCE:-} ]]; then
      echo concurrent >"$QA_CONCURRENT_SOURCE/notes.txt"
      git -C "$QA_CONCURRENT_SOURCE" add notes.txt
    fi ;;
  *" spotless:check "*)
    if grep -q BAD_FORMAT cli/src/main/java/example/*.java; then
      echo "Formatting violations" >&2
      exit 1
    fi ;;
esac
EOF
chmod +x "$TEST_DIR/bin/mvn"
export PATH="$TEST_DIR/bin:$PATH"
export QA_LOG="$TEST_DIR/maven.log"
mkdir "$TEST_DIR/snapshots"
export TMPDIR="$TEST_DIR/snapshots"
: >"$QA_LOG"

REPO="$TEST_DIR/source repo"
git init -q -b main "$REPO"
cd "$REPO"
git config user.name "Harness Test"
git config user.email "harness@example.invalid"
git config core.autocrlf false
cp -R "$PROJECT/git-hooks" .
cp "$PROJECT/install-hooks.sh" .
for script in check.sh commit.sh; do
  if [[ -f $PROJECT/$script ]]; then cp "$PROJECT/$script" .; fi
done
mkdir -p cli/src/main/java/example
echo baseline >cli/src/main/java/example/Example.java
echo untouched >cli/src/main/java/example/Other.java
echo '<project/>' >pom.xml
git add .
git commit -qm baseline
BASE=$(git rev-parse HEAD)
git update-ref refs/remotes/origin/main "$BASE"
bash install-hooks.sh >"$TEST_DIR/install.log"

expect_failure bash commit.sh -m nothing-staged
grep -qi 'nothing staged' "$TEST_DIR/failure.log" || fail "No staged changes were not reported."
[[ ! -s $QA_LOG ]] || fail "The wrapper ran QA with nothing staged."
if compgen -G "$TMPDIR/ideasy-qa.*" >/dev/null; then fail "A snapshot was left behind."; fi
echo "unstaged" >>cli/src/main/java/example/Example.java
expect_failure bash commit.sh --quick -m unstaged-only
grep -qi 'nothing staged' "$TEST_DIR/failure.log" || fail "Unstaged-only changes were not reported."
[[ ! -s $QA_LOG ]] || fail "The wrapper ran QA for unstaged-only changes."
git restore -- cli/src/main/java/example/Example.java

bash commit.sh --quick --amend --no-edit >"$TEST_DIR/empty-amend.log" 2>&1 \
  || fail "An amendment without staged changes was rejected."
bash commit.sh --quick --allow-empty -m empty >"$TEST_DIR/empty-commit.log" 2>&1 \
  || fail "An explicitly empty commit was rejected."
MERGE_PARENT=$(git rev-parse HEAD)
MERGE_OTHER=$(printf 'other branch\n' | git commit-tree "$MERGE_PARENT^{tree}" -p "$MERGE_PARENT")
git update-ref refs/heads/empty-merge-test "$MERGE_OTHER"
git merge --no-ff --no-commit empty-merge-test >"$TEST_DIR/merge.log" 2>&1
bash commit.sh --quick -m merge >>"$TEST_DIR/merge.log" 2>&1 \
  || fail "A merge without staged tree changes was rejected."
[[ $(git rev-parse HEAD^2) == "$MERGE_OTHER" ]] || fail "The merge did not create both parents."
BASE=$(git rev-parse HEAD)
git update-ref refs/remotes/origin/main "$BASE"
: >"$QA_LOG"
echo "PASS: empty index fails fast, while amend, allow-empty and merge remain supported"

EMPTY_REPO="$TEST_DIR/empty repo"
git init -q -b main "$EMPTY_REPO"
(
  cd "$EMPTY_REPO"
  expect_failure bash "$PROJECT/commit.sh" -m empty-initial
  grep -qi 'nothing staged' "$TEST_DIR/failure.log" || fail "Empty initial commit was not reported."
  [[ ! -s $QA_LOG ]] || fail "The wrapper ran QA for an empty initial commit."
)
echo "PASS: an empty initial commit fails before QA"

echo identity-test >notes.txt
git add notes.txt
expect_failure git -c user.name=Copilot commit -qm rejected-identity
grep -q 'AI authorship detected' "$TEST_DIR/failure.log" || fail "AI identity was not reported."
expect_failure git commit --author='Gemini <gemini@example.invalid>' -qm rejected-author
grep -q 'AI authorship detected' "$TEST_DIR/failure.log" || fail "Explicit AI author was not reported."
expect_failure git -c user.email=noreply@github.com commit -qm rejected-email
grep -q 'Invalid username' "$TEST_DIR/failure.log" || fail "Prohibited author email was not reported."
expect_failure git commit -qm 'Rejected message' -m 'Co-authored-by: Copilot <copilot@example.invalid>'
grep -q 'AI authorship detected' "$TEST_DIR/failure.log" || fail "AI message trailer was not reported."
[[ $(git rev-parse HEAD) == "$BASE" ]] || fail "A rejected commit changed HEAD."
printf 'Human message\n# ------------------------ >8 ------------------------\nCo-authored-by: Copilot\n' \
  >"$TEST_DIR/message.txt"
bash git-hooks/check-ai-author.sh "$TEST_DIR/message.txt" \
  || fail "The check did not ignore the verbose diff below the scissors line."
expect_failure bash git-hooks/check-ai-author.sh "$TEST_DIR/missing-message.txt"
echo "PASS: local hooks reject AI identities and commit message trailers"

echo intermediate >notes.txt
git add notes.txt
QA_FAIL_GOAL=verify git commit -qm intermediate >"$TEST_DIR/commit.log" 2>&1 \
  || fail "An ordinary commit must not invoke QA."
[[ ! -s $QA_LOG ]] || fail "An ordinary commit ran Maven."
echo "PASS: ordinary commits do not run Maven"

git commit --amend --no-edit --no-verify --author='Copilot <copilot@example.invalid>' \
  >"$TEST_DIR/amend.log" 2>&1
expect_failure git commit --amend --no-edit
grep -q 'AI authorship detected' "$TEST_DIR/failure.log" || fail "Amended AI author was not reported."
git commit --amend --no-edit --author='Harness Test <harness@example.invalid>' \
  >>"$TEST_DIR/amend.log" 2>&1
echo "PASS: amend checks the preserved author and accepts an explicit human replacement"

echo BAD_FORMAT >cli/src/main/java/example/Example.java
git add cli/src/main/java/example/Example.java
echo UNSTAGED >>cli/src/main/java/example/Other.java
echo UNTRACKED >cli/src/main/java/example/Untracked.java
mkdir -p cli/target
echo original >cli/target/build-output
bash commit.sh -m formatted >"$TEST_DIR/wrapper.log" 2>&1
[[ $(git show HEAD:cli/src/main/java/example/Example.java) == FORMATTED ]] \
  || fail "The wrapper did not commit formatting fixes."
grep -q UNSTAGED cli/src/main/java/example/Other.java || fail "Lost unstaged edits."
[[ -f cli/src/main/java/example/Untracked.java ]] || fail "Lost an untracked file."
if grep -Eq 'UNSTAGED|UNTRACKED' "$QA_LOG"; then fail "QA included uncommitted files."; fi
[[ $(cat cli/target/build-output) == original ]] || fail "QA changed source build output."
grep -q ' verify ' "$QA_LOG" || fail "The default wrapper did not run the full build."
echo "PASS: default wrapper runs full QA on the staged snapshot in isolation"

: >"$QA_LOG"
echo quick >cli/src/main/java/example/Example.java
git add cli/src/main/java/example/Example.java
QA_FAIL_GOAL=verify bash commit.sh -m --quick --quick >"$TEST_DIR/quick.log" 2>&1
[[ $(git log -1 --format=%s) == --quick ]] || fail "The message option value was not preserved."
grep -q ' spotless:apply ' "$QA_LOG" || fail "The quick wrapper did not apply formatting."
grep -q ' checkstyle:check ' "$QA_LOG" || fail "The quick wrapper did not run lint."
if grep -q ' verify ' "$QA_LOG"; then fail "The quick wrapper ran the full build."; fi
echo "PASS: --quick skips the build and is not forwarded to git commit"

echo BAD_FORMAT >cli/src/main/java/example/Example.java
git add cli/src/main/java/example/Example.java
echo PARTIAL >>cli/src/main/java/example/Example.java
BEFORE_INDEX=$(git write-tree)
BEFORE_HEAD=$(git rev-parse HEAD)
BEFORE_FILE=$(cat cli/src/main/java/example/Example.java)
expect_failure bash commit.sh -m conflict
[[ $(git write-tree) == "$BEFORE_INDEX" ]] || fail "A conflict changed the index."
[[ $(git rev-parse HEAD) == "$BEFORE_HEAD" ]] || fail "A conflict created a commit."
[[ $(cat cli/src/main/java/example/Example.java) == "$BEFORE_FILE" ]] \
  || fail "A conflict changed the worktree."
echo "PASS: overlapping unstaged edits are preserved on failure"

git restore -- cli/src/main/java/example/Example.java
BEFORE_INDEX=$(git write-tree)
expect_failure env QA_FAIL_GOAL=checkstyle:check bash commit.sh -m lint-failure
[[ $(git write-tree) == "$BEFORE_INDEX" ]] || fail "Failed QA changed the index."
[[ $(cat cli/src/main/java/example/Example.java) == BAD_FORMAT ]] \
  || fail "Failed QA copied back fixes."
expect_failure env QA_FAIL_GOAL=verify bash commit.sh -m build-failure
grep -q 'Simulated Maven failure: verify' "$TEST_DIR/failure.log" || fail "Build did not run."
[[ $(git write-tree) == "$BEFORE_INDEX" && $(git rev-parse HEAD) == "$BEFORE_HEAD" ]] \
  || fail "A failed build changed the index or created a commit."
[[ $(cat cli/src/main/java/example/Example.java) == BAD_FORMAT ]] \
  || fail "A failed build copied back formatting fixes."
expect_failure bash commit.sh -am unsafe
echo "PASS: failed QA and staging-changing commit options cannot alter a commit"

expect_failure env QA_CONCURRENT_SOURCE="$REPO" bash commit.sh -m concurrent
[[ $(git rev-parse HEAD) == "$BEFORE_HEAD" ]] || fail "Concurrent staging created a commit."
[[ $(cat cli/src/main/java/example/Example.java) == BAD_FORMAT ]] \
  || fail "Concurrent staging copied back formatting fixes."
[[ $(git show :notes.txt) == concurrent ]] || fail "Concurrent staged edits were overwritten."
git restore --source=HEAD --staged --worktree notes.txt
echo "PASS: concurrent staged edits stop the wrapper without being overwritten"

git restore --source=HEAD --staged --worktree cli/src/main/java/example/Example.java
printf 'staged-change\n' >cli/src/main/java/example/Example.java
git add cli/src/main/java/example/Example.java
echo PARTIAL >>cli/src/main/java/example/Example.java
bash commit.sh -m partial >"$TEST_DIR/partial.log" 2>&1
[[ $(git show HEAD:cli/src/main/java/example/Example.java) == staged-change ]] \
  || fail "A partial commit included unstaged edits."
grep -q PARTIAL cli/src/main/java/example/Example.java || fail "Lost partially staged edits."
git restore -- cli/src/main/java/example/Example.java
echo "PASS: partial staging without formatting fixes remains supported"

echo intermediate-two >notes.txt
git add notes.txt
git commit -qm intermediate-two
TIP=$(git rev-parse HEAD)
git tag -a qa-tip "$TIP" -m "Annotated tag"
TAG=$(git rev-parse qa-tip)

git update-ref refs/remotes/upstream/main "$TIP"
: >"$QA_LOG"
printf 'refs/heads/main %s refs/heads/main %s\n' "$TIP" "$BASE" \
  | QA_FAIL_GOAL=verify bash git-hooks/pre-push origin unused >"$TEST_DIR/upstream.log"
[[ ! -s $QA_LOG ]] || fail "An upstream main tip ran QA."
grep -q 'upstream/main' "$TEST_DIR/upstream.log" || fail "The upstream skip was not reported."
printf 'refs/heads/main %s refs/heads/main %s\n' "$BASE" "$BASE" \
  | QA_FAIL_GOAL=verify bash git-hooks/pre-push origin unused >>"$TEST_DIR/upstream.log"
[[ ! -s $QA_LOG ]] || fail "An ancestor of upstream/main ran QA."
echo "PASS: upstream main revisions skip QA"

git init -q --bare "$TEST_DIR/sync-remote.git"
git remote add sync "$TEST_DIR/sync-remote.git"
QA_FAIL_GOAL=verify git push sync "$TIP:refs/heads/main" >"$TEST_DIR/sync.log" 2>&1 \
  || fail "Git failed to push an upstream revision to main without QA."
[[ $(git --git-dir="$TEST_DIR/sync-remote.git" rev-parse refs/heads/main) == "$TIP" ]] \
  || fail "The upstream revision was not published."
[[ ! -s $QA_LOG ]] || fail "An actual upstream sync ran QA."
echo "PASS: Git publishes an upstream main revision without QA"

: >"$QA_LOG"
printf 'refs/heads/main %s refs/heads/main %s\nrefs/heads/copy %s refs/heads/copy %s\n' \
  "$TIP" "$BASE" "$TIP" "$BASE" | bash git-hooks/pre-push origin unused
[[ $(grep -c ' verify ' "$QA_LOG") == 1 ]] \
  || fail "Skipping main also skipped the same revision pushed to another branch."
echo "PASS: upstream main skip does not skip other pushed refs"

MERGE=$(printf 'local merge\n' | git commit-tree "$TIP^{tree}" -p "$TIP" -p "$BASE")
expect_failure bash -c 'printf "refs/heads/main %s refs/heads/main %s\n" "$1" "$2" |
  QA_FAIL_GOAL=verify bash git-hooks/pre-push origin unused' _ "$MERGE" "$BASE"
grep -q 'Simulated Maven failure' "$TEST_DIR/failure.log" || fail "Local merge did not run QA."
git update-ref -d refs/remotes/upstream/main
expect_failure bash -c 'printf "refs/heads/main %s refs/heads/main %s\n" "$1" "$2" |
  QA_FAIL_GOAL=verify bash git-hooks/pre-push origin unused' _ "$TIP" "$BASE"
grep -q 'Simulated Maven failure' "$TEST_DIR/failure.log" || fail "Missing upstream ref skipped QA."
echo "PASS: local merges and missing upstream refs still run QA"

: >"$QA_LOG"
printf 'refs/heads/main %s refs/heads/main %s\nrefs/heads/copy %s refs/heads/copy %s\nrefs/tags/qa-tip %s refs/tags/qa-tip %s\n' \
  "$TIP" "$BASE" "$TIP" "$BASE" "$TAG" "$BASE" \
  | GIT_DIR="$REPO/.git" GIT_WORK_TREE="$REPO" bash git-hooks/pre-push origin unused
[[ $(grep -c ' verify ' "$QA_LOG") == 1 ]] || fail "Push QA did not deduplicate revisions."
if grep -Eq 'UNSTAGED|UNTRACKED' "$QA_LOG"; then fail "Push QA included local edits."; fi
[[ $(cat cli/target/build-output) == original ]] || fail "Push QA changed build output."
echo "PASS: push checks each committed tip once, ignoring the working tree"

: >"$QA_LOG"
printf 'refs/heads/older %s refs/heads/older %s\nrefs/heads/main %s refs/heads/main %s\n' \
  "$BASE" "$BASE" "$TIP" "$BASE" | QA_DRAIN_STDIN=1 bash git-hooks/pre-push origin unused
[[ $(grep -c ' verify ' "$QA_LOG") == 2 ]] || fail "A pushed revision was not checked."
grep -q baseline "$QA_LOG" || fail "Pushing another branch checked the current branch instead."
[[ $(grep ' verify ' "$QA_LOG" | cut -d '|' -f 1 | sort -u | wc -l) == 2 ]] \
  || fail "Different pushed tips shared build directories."
echo "PASS: non-current branches and distinct tips get independent snapshots"

: >"$QA_LOG"
ZERO=0000000000000000000000000000000000000000
printf 'refs/heads/old %s refs/heads/old %s\n' "$ZERO" "$BASE" \
  | bash git-hooks/pre-push origin unused
[[ ! -s $QA_LOG ]] || fail "Deleting a remote branch ran QA."
BLOB=$(printf non-commit | git hash-object -w --stdin)
printf 'refs/tags/blob %s refs/tags/blob %s\n' "$BLOB" "$ZERO" \
  | bash git-hooks/pre-push origin unused
[[ ! -s $QA_LOG ]] || fail "A non-commit tag ran QA."
expect_failure bash -c 'printf "refs/heads/main %s refs/heads/main %s\n" "$1" "$2" |
  QA_FAIL_GOAL=verify bash git-hooks/pre-push origin unused' _ "$TIP" "$BASE"
echo "PASS: deletion-only pushes skip QA and build failures reject a push"

echo BAD_FORMAT >cli/src/main/java/example/Example.java
git add cli/src/main/java/example/Example.java
git commit -qm unformatted
BAD_TIP=$(git rev-parse HEAD)
expect_failure bash -c 'printf "refs/heads/main %s refs/heads/main %s\n" "$1" "$2" |
  bash git-hooks/pre-push origin unused' _ "$BAD_TIP" "$TIP"
[[ $(git rev-parse HEAD) == "$BAD_TIP" ]] || fail "Push QA rewrote HEAD."
[[ $(cat cli/src/main/java/example/Example.java) == BAD_FORMAT ]] \
  || fail "Push QA modified the worktree."
echo "PASS: push rejects unformatted commits without silently fixing them"

: >"$QA_LOG"
git init -q --bare "$TEST_DIR/remote.git"
git remote add publish "$TEST_DIR/remote.git"
expect_failure git push publish HEAD:refs/heads/main
[[ -z $(git --git-dir="$TEST_DIR/remote.git" for-each-ref) ]] \
  || fail "The failing pre-push hook published a ref."
echo "PASS: Git invokes the pre-push hook and blocks publication"

UNBORN="$TEST_DIR/initial repo"
git init -q -b main "$UNBORN"
(
  cd "$UNBORN"
  git config user.name "Harness Test"
  git config user.email "harness@example.invalid"
  cp -R "$REPO/git-hooks" .
  cp "$REPO/check.sh" "$REPO/commit.sh" .
  mkdir -p cli/src/main/java/example
  echo BAD_FORMAT >cli/src/main/java/example/Example.java
  git add .
  bash commit.sh -m initial
  [[ $(git show HEAD:cli/src/main/java/example/Example.java) == FORMATTED ]]
) >"$TEST_DIR/unborn.log" 2>&1
echo "PASS: the wrapper supports the initial commit"

ARCHIVE="$TEST_DIR/source archive"
mkdir "$ARCHIVE"
cp check.sh pom.xml "$ARCHIVE"
mkdir -p "$ARCHIVE/cli/src/main/java/example"
echo BAD_FORMAT >"$ARCHIVE/cli/src/main/java/example/Example.java"
(
  cd "$ARCHIVE"
  bash check.sh --all --fix
) >"$TEST_DIR/standalone.log" 2>&1
[[ $(cat "$ARCHIVE/cli/src/main/java/example/Example.java") == FORMATTED ]] \
  || fail "Standalone QA did not apply fixes outside Git."
echo "PASS: standalone QA works without Git metadata"

if compgen -G "$TMPDIR/ideasy-qa.*" >/dev/null; then fail "Temporary QA clones were not removed."; fi
echo "All harness tests passed."
