#!/usr/bin/env bash
set -euo pipefail

# Gradle's JVM must read Unicode media filenames through the Linux locale.
export LANG=C.UTF-8
export LC_ALL=C.UTF-8

cd "$(dirname "$0")/../minkoi-cmp"

# Vercel's build image may not include Java.
if ! command -v java >/dev/null 2>&1 && [[ -z "${JAVA_HOME:-}" ]]; then
    jdk_dir="$(mktemp -d)"
    trap 'rm -rf "$jdk_dir"' EXIT
    curl --fail --silent --show-error --location --retry 3 \
        https://corretto.aws/downloads/latest/amazon-corretto-17-x64-linux-jdk.tar.gz \
        --output "$jdk_dir/jdk.tar.gz"
    tar -xzf "$jdk_dir/jdk.tar.gz" --strip-components=1 -C "$jdk_dir"
    export JAVA_HOME="$jdk_dir"
fi

bash ./gradlew --no-daemon --max-workers=1 \
    '-Dorg.gradle.jvmargs=-Xmx3g -XX:MaxMetaspaceSize=768m -XX:+UseSerialGC' \
    :composeApp:stageProductionWeb
