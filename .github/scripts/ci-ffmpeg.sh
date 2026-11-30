#!/usr/bin/env bash
# Installs ffmpeg 9.0.2 with libx264 and adds it to the PATH of the steps that follow.
#
# The rendered tests need ffmpeg 8.0 or newer with libx264, and Ubuntu's is 6.1. This is BtbN's
# x86_64 GPL build of the version the goldens were made with, checked by hash. It is a month-end
# release, which BtbN keeps. ci.yml caches the download directory under this file's hash, so a new
# build here is a new cache.
set -euo pipefail

readonly BUILD=ffmpeg-n9.0.2-39-g7adfbe40dc-linux64-gpl-9.0
readonly RELEASE=autobuild-2026-10-31-12-59
readonly SHA256=73e29a56974ae5a651133a04584c7483b21afe941e17dc91d79814a758b608d3

temp=${RUNNER_TEMP:?}
download="$temp/ffmpeg-download"
archive="$download/$BUILD.tar.xz"

mkdir -p "$download"
if [ ! -f "$archive" ]; then
  curl -fsSL --retry 3 -o "$archive.part" \
    "https://github.com/FFmpeg-Builds/FFmpeg-Builds/releases/download/$RELEASE/$BUILD.tar.xz"
  mv "$archive.part" "$archive"
fi
if ! echo "$SHA256  $archive" | sha256sum -c -; then
  rm -f "$archive"
  echo "::error::The ffmpeg download does not match its hash"
  exit 1
fi
tar -xJf "$archive" -C "$temp"

bin="$temp/$BUILD/bin"
version=$("$bin/ffmpeg" -hide_banner -version)
echo "${version%%$'\n'*}"
encoders=$("$bin/ffmpeg" -hide_banner -encoders)
if ! grep libx264 <<< "$encoders"; then
  echo "::error::This ffmpeg has no libx264 encoder"
  exit 1
fi
echo "$bin" >> "${GITHUB_PATH:?}"
