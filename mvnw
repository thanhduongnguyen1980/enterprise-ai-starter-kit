#!/usr/bin/env sh
set -eu

export MAVEN_OPTS="${MAVEN_OPTS:--Xmx2g}"

CACHED_MVN="$HOME/.m2/wrapper/dists/apache-maven-3.9.9/apache-maven-3.9.9/bin/mvn"
if [ -x "$CACHED_MVN" ]; then
  exec "$CACHED_MVN" "$@"
fi

if command -v mvn >/dev/null 2>&1; then
  exec mvn "$@"
fi

echo "[ERROR] Maven 3.9.9 not found in $CACHED_MVN or on PATH." >&2
exit 1
