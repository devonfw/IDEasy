echo "Running pip integration test"
# batch and force mode: python may have CVEs without a safe version, then IDEasy asks which version to install and the test cannot answer
ide --batch --force -d install pip

output=$(ide pip --version)
assertThat "$output" contains '^pip [0-9]'

# typical use case of a project: install a package and use it from python
ide pip install six==1.17.0

output=$(ide python -c "import six; print('six=' + six.__version__)")
assertThat "$output" contains "six=1.17.0"

ide pip uninstall -y six

output=$(ide pip list)
assertThat "$output" contains '^pip '
if echo "$output" | grep -q '^six '
then
  doError "Package six is still installed after pip uninstall"
  integration_test_result=1
fi
