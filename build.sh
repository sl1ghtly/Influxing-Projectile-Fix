#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
base=${1:?Path to extracted Folia 1.21.11 runtime}
out=${2:-dist}
mkdir -p "$out"
cp=$(find "$base/libraries" "$base/versions" -name '*.jar' | paste -sd:)
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
for v in universal 1.21.11 26.1.2 26.2 26.3; do
  mkdir -p "$tmp/$v/classes"
  sed "s/TARGET = \"universal\"/TARGET = \"$v\"/" src/ProjectileFix.java > "$tmp/$v/ProjectileFix.java"
  javac -proc:none --release 21 -cp "$cp" -d "$tmp/$v/classes" "$tmp/$v/ProjectileFix.java"
  jar --create --file "$out/Influxing-Projectile-Fix-V1.1-$v.jar" -C "$tmp/$v/classes" . -C resources .
done
