#!/usr/bin/env bash
# Refuses a release whose tag does not match the version that would be published.
#
# Maven Central never lets you replace or delete a version, so a wrong one is permanent.
# Without this check, tagging v0.1.0 while gradle.properties still says 0.1.0-SNAPSHOT
# would upload a snapshot and look like a successful release.
#
# Usage: check-release.sh <tag> [path/to/gradle.properties]
set -euo pipefail

tag="${1:?usage: check-release.sh <tag> [gradle.properties]}"
properties="${2:-gradle.properties}"

fail() {
  echo "::error::$1"
  exit 1
}

version="$(sed -n 's/^VERSION_NAME=//p' "$properties" | tr -d '[:space:]')"

[[ -n "$version" ]] || fail "VERSION_NAME is missing from $properties."
[[ "$version" != *-SNAPSHOT ]] || fail "VERSION_NAME is $version. Set a release version before tagging."
[[ "$tag" == "v$version" ]] || fail "Tag $tag does not match VERSION_NAME $version. Expected tag v$version."

if grep -q '^[[:space:]]*glint\.golden' "$properties"; then
  fail "glint.golden must not be set in $properties: it would publish the test-only target."
fi

echo "Release check passed: $tag"
