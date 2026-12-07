#!/usr/bin/env bash
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
cache="$root/.vanilla"
version="$1"
out="$cache/old/$version"
mkdir -p "$out"

download() {
  local url
  url="$1"
  local dest
  dest="$2"
  local algorithm
  algorithm="$3"
  local expected
  expected="$4"
  if [[ -f "$dest" ]]; then
    return
  fi
  echo "Downloading $url" >&2
  curl -fsSL "$url" -o "$dest.part"
  echo "$expected  $dest.part" | "${algorithm}sum" --check --quiet
  mv "$dest.part" "$dest"
}

if [[ ! -f "$out/version.json" ]]; then
  manifest=$(curl -fsSL https://piston-meta.mojang.com/mc/game/version_manifest_v2.json)
  version_url=$(jq -er --arg v "$version" '.versions[] | select(.id == $v) | .url' <<<"$manifest")
  curl -fsSL "$version_url" -o "$out/version.json.part"
  mv "$out/version.json.part" "$out/version.json"
fi
server_url=$(jq -er '.downloads.server.url' "$out/version.json")
server_sha1=$(jq -er '.downloads.server.sha1' "$out/version.json")
java_major=$(jq -r '.javaVersion.majorVersion // 8' "$out/version.json")
download "$server_url" "$out/server.jar" sha1 "$server_sha1"

jdk="$cache/jdk-$java_major"
if [[ ! -x "$jdk/bin/java" ]]; then
  jdk_assets=$(curl -fsSL "https://api.adoptium.net/v3/assets/latest/$java_major/hotspot?architecture=x64&image_type=jdk&os=linux&vendor=eclipse")
  jdk_url=$(jq -er '.[0].binary.package.link' <<<"$jdk_assets")
  jdk_sha256=$(jq -er '.[0].binary.package.checksum' <<<"$jdk_assets")
  download "$jdk_url" "$jdk.tar.gz" sha256 "$jdk_sha256"
  rm -rf "$jdk.part"
  mkdir -p "$jdk.part"
  tar -xzf "$jdk.tar.gz" -C "$jdk.part" --strip-components=1
  mv "$jdk.part" "$jdk"
  rm "$jdk.tar.gz"
fi

echo "$jdk/bin/java"
echo "$out/server.jar"
