echo "Running install pnpm integration test"
ide --batch install pnpm || return 1

# pnpm is a standalone executable installed into the software repository, so no separate Node.js installation is required.
# The per-project link is created under software/pnpm.
assertThat "${IDE_ROOT}/${TEST_PROJECT_NAME}/software/pnpm" exists

# Verify that the tool actually runs (e.g. "ide pnpm --version" prints the installed pnpm version).
ide --batch pnpm --version || return 1