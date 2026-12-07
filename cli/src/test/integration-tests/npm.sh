echo "Running npm integration test"
ide -d install npm

output=$(ide npm --version)
assertThat "$output" contains '^[0-9]\+\.[0-9]\+\.[0-9]\+'

# typical use case of a project: install a dependency and run a package script that uses it
npm_project="${IDE_ROOT}/${TEST_PROJECT_NAME}/workspaces/main/npm-test"
mkdir -p "${npm_project}"
pushd "${npm_project}"

cat > package.json <<'EOF'
{
  "name": "npm-test",
  "version": "1.0.0",
  "private": true,
  "scripts": {
    "start": "node index.js"
  }
}
EOF
echo "console.log('milliseconds=' + require('ms')('1 day'));" > index.js

ide npm install ms@2.1.3
assertThat "${npm_project}/node_modules/ms/package.json" exists

output=$(ide npm start)
assertThat "$output" contains "milliseconds=86400000"

popd
rm -rf "${npm_project}"
