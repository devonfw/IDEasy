#!/usr/bin/env bash

set -euo pipefail

# The ProductVersion of the MSI is passed to "wix build" via "-d ProductVersion=..." (Package.wxs
# does not define a fallback, so an MSI can no longer silently carry a stale version like the
# previously hardcoded 1.0.0). Wix requires a plain numeric version (X.Y.Z, each part between 0
# and 65535), so the SNAPSHOT marker and the nightly date suffix (e.g. 2026.12.001-12_01_10-SNAPSHOT)
# must be stripped. RELEASE_VERSION is provided as env by the "Build MSI with WixToolSet" steps in
# release.yml (release version) and nightly-build.yml (build version); locally it falls back to the
# revision in .mvn/maven.config.
if [ -n "${RELEASE_VERSION:-}" ]; then
  product_version="${RELEASE_VERSION}"
else
  maven_config="$(cat .mvn/maven.config)"
  product_version="${maven_config/#*-Drevision=}"
  product_version="${product_version/ */}"
fi
# Strip everything from the first "-" onwards (the -SNAPSHOT / -MM_dd_HH-SNAPSHOT suffixes).
product_version="${product_version%%-*}"
if ! [[ "${product_version}" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "ERROR: cannot derive a numeric X.Y.Z MSI version from '${product_version}'." >&2
  exit 1
fi
echo "Building MSI with ProductVersion ${product_version}"

mvn -B -ntp -f documentation/pom.xml clean install

mkdir -p windows-installer/msi-files
mkdir -p windows-installer/msi-files/scripts
cp windows-installer/scripts/*.cmd windows-installer/msi-files/scripts
cp documentation/target/generated-docs/IDEasy.pdf windows-installer/msi-files
cp -r cli/target/package/* windows-installer/msi-files
rm -rf windows-installer/msi-files/system/mac
rm -rf windows-installer/msi-files/system/linux
cp cli/target/ideasy.exe windows-installer/msi-files/bin

cd windows-installer

if ! command -v wix > /dev/null 2>&1; then
  dotnet tool install --global wix --version 5.0.2
fi
wix extension add WixToolset.UI.wixext/5.0.2
wix extension add WixToolset.Util.wixext/5.0.2

wix build \
  Package.wxs \
  WixUI_IDEasySetup.wxs \
  WixUI_FirstStepsDlg.wxs \
  -loc Package.en-us.wxl \
  -ext WixToolset.UI.wixext \
  -ext WixToolset.Util.wixext \
  -d "ProductVersion=${product_version}" \
  -o ideasy.msi
