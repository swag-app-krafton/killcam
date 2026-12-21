#!/bin/bash
# Builds the release KillcamKit.xcframework, puts the dashboard's files at the root of each framework slice, and zips it
# with Killcam.swift as build/dist/KillcamKit-<version>.xcframework.zip. Prints the zip's SHA-256, for the release asset
# an app pins. Run from anywhere; the machine needs Xcode and the Android SDK location in ANDROID_HOME.
set -euo pipefail

root="$(cd "$(dirname "$0")/../.." && pwd)"
version="$(sed -n 's/^KILLCAM_VERSION=//p' "$root/gradle.properties")"
out="$root/killcam-ios/build/dist"
xcf="$root/killcam-ios/build/XCFrameworks/release/KillcamKit.xcframework"

(cd "$root" && ./gradlew -q :killcam-ios:assembleKillcamKitReleaseXCFramework)

# The agent reads killcam-web/ and killcam-replay/ from its own bundle (IosDashboardAssets.kt).
resources="$root/killcam-core/src/commonMain/resources"
for slice in "$xcf"/*/KillcamKit.framework; do
  rm -rf "$slice/killcam-web" "$slice/killcam-replay"
  cp -R "$resources/killcam-web" "$slice/killcam-web"
  cp -R "$resources/killcam-replay" "$slice/killcam-replay"
done

stage="$(mktemp -d)"
trap 'rm -rf "$stage"' EXIT
cp -R "$xcf" "$stage/KillcamKit.xcframework"
cp "$root/killcam-ios/swift/Killcam.swift" "$stage/Killcam.swift"

mkdir -p "$out"
zip="$out/KillcamKit-$version.xcframework.zip"
rm -f "$zip"
(cd "$stage" && ditto -c -k --norsrc --keepParent KillcamKit.xcframework "$zip.part" && zip -q -j "$zip.part" Killcam.swift && mv "$zip.part" "$zip")
shasum -a 256 "$zip"
