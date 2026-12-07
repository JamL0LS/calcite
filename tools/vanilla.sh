#!/usr/bin/env bash
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
config="$root/vanilla.toml"
cache="$root/.vanilla"

config_value() {
  local key
  key="$1"
  local value
  value=$(sed -n "s/^$key = \"\(.*\)\"\$/\1/p" "$config")
  if [[ -z "$value" ]]; then
    echo "vanilla.toml: missing $key" >&2
    exit 1
  fi
  printf '%s\n' "$value"
}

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
  echo "Downloading $url"
  curl -fsSL "$url" -o "$dest.part"
  echo "$expected  $dest.part" | "${algorithm}sum" --check --quiet
  mv "$dest.part" "$dest"
}

version=$(config_value version)
vineflower_version=$(config_value vineflower_version)
vineflower_sha256=$(config_value vineflower_sha256)

out="$cache/$version"
mkdir -p "$out"

manifest=$(curl -fsSL https://piston-meta.mojang.com/mc/game/version_manifest_v2.json)
version_url=$(jq -er --arg v "$version" '.versions[] | select(.id == $v) | .url' <<<"$manifest")
version_json=$(curl -fsSL "$version_url")
server_url=$(jq -er '.downloads.server.url' <<<"$version_json")
server_sha1=$(jq -er '.downloads.server.sha1' <<<"$version_json")
java_major=$(jq -er '.javaVersion.majorVersion' <<<"$version_json")
pinned_sha1=$(config_value server_sha1)
if [[ "$server_sha1" != "$pinned_sha1" ]]; then
  echo "vanilla.toml: server_sha1 is $pinned_sha1 but Mojang lists $server_sha1 for $version" >&2
  exit 1
fi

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
java="$jdk/bin/java"

vineflower="$cache/vineflower-$vineflower_version.jar"
download "https://repo1.maven.org/maven2/org/vineflower/vineflower/$vineflower_version/vineflower-$vineflower_version.jar" "$vineflower" sha256 "$vineflower_sha256"

bundle="$out/bundle"
if [[ ! -d "$bundle" ]]; then
  rm -rf "$bundle.part"
  unzip -q "$out/server.jar" 'META-INF/versions/*' 'META-INF/libraries/*' -d "$bundle.part"
  mv "$bundle.part" "$bundle"
fi
server_jar="$bundle/META-INF/versions/$version/server-$version.jar"
mapfile -t libraries < <(find "$bundle/META-INF/libraries" -name '*.jar' | sort)

if [[ ! -d "$out/generated" ]]; then
  echo "Running the vanilla data generator"
  rm -rf "$out/generated.part" "$out/datagen"
  mkdir -p "$out/datagen"
  classpath=$(IFS=:; echo "$server_jar:${libraries[*]}")
  (cd "$out/datagen" && "$java" -cp "$classpath" net.minecraft.data.Main --all --output "$out/generated.part")
  mv "$out/generated.part" "$out/generated"
  rm -rf "$out/datagen"
fi

externals=()
for library in "${libraries[@]}"; do
  externals+=("--add-external=$library")
done

if [[ ! -d "$out/src" ]]; then
  echo "Decompiling server-$version.jar"
  rm -rf "$out/src.part"
  "$java" -Xmx6g -jar "$vineflower" --log-level=warn --thread-count="$(nproc)" "${externals[@]}" "$server_jar" "$out/src.part"
  mv "$out/src.part" "$out/src"
fi

for path in com/mojang/authlib com/mojang/brigadier com/mojang/datafixerupper com/mojang/logging org/apache/logging/log4j/log4j-core; do
  name=${path##*/}
  if [[ ! -d "$out/libs/$name" ]]; then
    echo "Decompiling $name"
    library=$(find "$bundle/META-INF/libraries/$path" -name '*.jar' | head -1)
    rm -rf "$out/libs/$name.part"
    mkdir -p "$out/libs/$name.part"
    "$java" -Xmx2g -jar "$vineflower" --log-level=warn "${externals[@]}" "$library" "$out/libs/$name.part"
    mv "$out/libs/$name.part" "$out/libs/$name"
  fi
done

echo "Vanilla $version ready in $out"
