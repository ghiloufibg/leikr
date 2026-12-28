#!/usr/bin/env bash
# Downloads the pinned test ROMs and CPU test vectors into leikr-tests/roms (gitignored).
set -euo pipefail

target="$(cd "$(dirname "$0")/.." && pwd)/leikr-tests/roms"
sm83_commit=f9c30210245dd691661db39f5ace022c465ecc2f
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

fetch() {
  local url=$1 sha256=$2 file=$3
  curl --fail --silent --show-error --location --retry 3 --output "$file" "$url"
  echo "$sha256  $file" | sha256sum --check --quiet
}

mkdir -p "$target"

if [ ! -d "$target/suite" ]; then
  echo "Downloading the Game Boy test ROM collection..."
  fetch https://github.com/c-sp/game-boy-test-roms/releases/download/v7.0/game-boy-test-roms-v7.0.zip \
    b9a9d7a1075aa35a3d07c07c34974048672d8520dca9e07a50178f5860c3832c "$work/roms.zip"
  unzip -q "$work/roms.zip" -d "$work/suite"
  mv "$work/suite" "$target/suite"
fi

if [ ! -d "$target/sm83" ]; then
  echo "Downloading the SM83 instruction vectors..."
  # Checked by commit and vector count: GitHub does not promise byte-stable source archives.
  curl --fail --silent --show-error --location --retry 3 --output "$work/sm83.tgz" \
    "https://codeload.github.com/SingleStepTests/sm83/tar.gz/$sm83_commit"
  tar -xzf "$work/sm83.tgz" -C "$work"
  [ "$(find "$work/sm83-$sm83_commit/v1" -name '*.json' | wc -l)" -eq 500 ]
  mv "$work/sm83-$sm83_commit/v1" "$target/sm83"
fi

if [ ! -d "$target/homebrew" ]; then
  echo "Downloading homebrew games..."
  mkdir "$work/homebrew"
  fetch https://github.com/pinobatch/libbet/releases/download/v0.08/libbet.gb \
    3607412031c8287cf878299ce96e581e85b852dde703806343b95576fa3ff1a9 "$work/homebrew/libbet.gb"
  fetch https://github.com/pinobatch/240p-test-mini/releases/download/v0.23/gb240p.gb \
    733eb6e7ec0719752ddd5fcda4e715c2f2e20f4ac4bc971c4bd1d49272f9bb04 "$work/homebrew/gb240p.gb"
  mv "$work/homebrew" "$target/homebrew"
fi

echo "Test ROMs are ready in $target"
