#!/bin/sh
# SPDX-License-Identifier: Apache-2.0
set -eu

case "${1-}" in
    --with-studio) studio=--studio; shift ;;
    *) studio= ;;
esac
tag=${1-karabakom:local}
if [ "$#" -gt 1 ] || [ -z "$tag" ] || [ "${tag#-}" != "$tag" ]; then
    echo "Usage: sh infrastructure/docker/build.sh [--with-studio] [image:tag]" >&2
    exit 2
fi
: "${JAVA_HOME:?Set JAVA_HOME to a Java 27 JDK}"
cd "$(dirname "$0")/../.."
for tool in mvn python3 docker ${studio:+flutter}; do
    command -v "$tool" >/dev/null || { echo "Missing $tool" >&2; exit 1; }
done

mvn -B -DskipTests clean package
if [ -n "$studio" ]; then
    (
        cd frontend
        flutter pub get --enforce-lockfile
        flutter build web --release --no-pub --base-href /studio/ --no-web-resources-cdn
    )
fi

# Only the image recipe, launcher and verified payload enter the build context.
context=$(mktemp -d)
trap 'rm -rf "$context"' EXIT
trap 'exit 1' HUP INT TERM
target=$context/infrastructure/docker
mkdir -p "$target"
cp infrastructure/docker/Dockerfile infrastructure/docker/entrypoint.sh "$target/"
python3 tests/packaging/licenses.py --stage "$target/payload" ${studio:+"$studio"}
docker build -f "$target/Dockerfile" -t "$tag" "$context"
