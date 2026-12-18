# AGENTS.md

Shared instructions for AI coding agents (GitHub Copilot, Claude Code, and others).
This is the single source of truth — Copilot reads `AGENTS.md` natively, and Claude Code
reads it via the `@AGENTS.md` import in `CLAUDE.md`.

## Project Overview

This project is a software orchestration and setup tool called IDEasy, which enables automated
provisioning and configuration of software packages on local hardware.
To keep multiple configurations in sync, a settings folder can be distributed via git.
The standard configuration of IDEasy is maintained in the repository
https://github.com/devonfw/ide-settings.

## Folder Structure

- `/cli`: Source code for the IDEasy CLI
- `/documentation`: Source code for the AsciiDoc documentation
- `/gui`: Source code for the UI of IDEasy
- `/url-updater`: Source code of the URL updater that refreshes all files in
  https://github.com/devonfw/ide-urls with fresh URLs crawled from the web for all supported
  software packages
- `/windows-installer`: Source code to compile an MSI installer for IDEasy

## Development Method

- TDD is the standard for features and bug fixes: write a failing test first, make it pass, refactor.
  For a bug, step one is a test that reproduces it and fails.

## Test Execution

- All tests can be executed with `mvn clean test`.
- Run `mvn test` in the root folder RARELY — it triggers unnecessary long-running documentation
  generation (the `ide-doc` module).
- Execute specific test classes from your IDE or via `mvn -Dtest=ClassName test` in the module
  folder of interest (e.g. the `cli` folder, i.e. the `ide-cli` Maven module).
- All integration tests can be executed via the script `cli/src/test/all-tests.sh`.

## Development Harness (cheap → expensive)

Run the tiers covering your change proactively — cheap ones constantly, expensive ones before push
and review — and fix what they report.

1. Conventions (free): follow `documentation/contributing/coding-conventions.adoc` + `.editorconfig`.
2. Compile: `mvn -q -o compile` in the changed module.
3. Tests: `mvn -Dtest=ClassName test` or `mvn -q test` in the module folder (never repo root).
4. Format: `mvn spotless:apply` (auto-fix; ratcheted to origin/main — only files you changed).
5. Lint: `mvn checkstyle:check` in the module folder — must pass for every file you change.
6. Build + tests: `mvn -q verify -pl '!documentation'` from repo root.

Enforcement is by CHANGED code (ratchet), not the whole legacy tree. Run `./install-hooks.sh` once
per clone to install the hooks. The pre-push hook runs formatting checks, lint, and build/tests once per
distinct pushed revision in disposable local clones, except main tips already in the locally fetched
trusted `upstream/main`. It ignores unstaged/untracked work and keeps Maven output out of the original
working directory. Commit hooks check the author identity and
commit message without running Maven, so ordinary `git commit` is suitable for intermediate
checkpoints and resolved merges.

Optional: `bash commit.sh -m "message"` formats, lints, builds and tests an isolated staged snapshot
before committing; add `--quick` to skip the build and tests. Fixes are copied back to the index and
working tree only after QA succeeds, and only if affected files have no unstaged edits. Otherwise it
stops without changes.
Run `bash check.sh` for standalone QA of the working directory, `bash check.sh --fix` to apply
formatting fixes first, or add `--quick` for format/lint only. `--base REF` overrides `origin/main`;
`--all` checks all Java files and works without Git metadata. Standalone QA deliberately uses the
working directory and its build outputs, unlike the isolated commit/push checks.
See `git-hooks/README.adoc` for details. Bypass a push intentionally with `git push --no-verify`.

## Coding Conventions

- ALWAYS review and refactor your code after implementation to comply with the coding standards:
  `documentation/contributing/coding-conventions.adoc`.

## Definition of Done

- ENSURE the Definition of Done is met before requesting review:
  `documentation/contributing/DoD.adoc`.

## Commit Messages

- Always commit your changes in small logical units associated with an issue, using the format:
  `#«issue-id»: «describe your change»` — GitHub then auto-links the commit to the issue.
- For changes driven by an issue in a different repository (e.g. a change in `ide-settings` due to
  an issue in `IDEasy`), use: `«organization»/«repository»#«issue-id»: «describe your change»`.
- Keep the title short and informative; use the description body to elaborate when needed.
- See `documentation/contributing/commit.adoc` for full details.

## DO NOT: AI attribution in commits and PRs

These are strict prohibitions. Contributions carrying AI authorship/attribution cannot be accepted
(CLA assistant cannot resolve AI-authored commits).

- When adding AI advertising or "generated with"/"co-authored with" remarks to commit messages,
  commit descriptions, PR titles, PR descriptions, or PR/issue comments, make sure the author of the commit message is human.
- DO NOT set commit author or committer identity to an AI tool or bot. Commit under the human
  contributor's git identity.
- Commit messages must contain only the issue reference and a description of the change — nothing
  about the tooling used to produce it.

The local `pre-commit` and `commit-msg` hooks use `git-hooks/check-ai-author.sh` to check the author
identity and final message respectively. "Check commit messages" CI also uses this script.

## Pull Request Guidelines

- ALWAYS add the checklist from `.github/PULL_REQUEST_TEMPLATE.md` as acceptance criteria for all
  pull requests, and mark items already done.

## Testing Guidelines

- Always use AssertJ for assertions in all Java tests.
- Extend your test classes from `org.assertj.core.api.Assertions` to avoid static imports.
- Do not use JUnit static imports for assertions.
- When implementing tests that create symbolic links (via `FileAccess.symlink` or
  `Files.createSymbolicLink`), always call `WindowsSymlinkTestHelper.assumeSymlinksSupported()` at
  the beginning of the test method. This gracefully skips the test on Windows systems without
  symlink permissions (admin or Developer Mode), giving new contributors a better experience.
