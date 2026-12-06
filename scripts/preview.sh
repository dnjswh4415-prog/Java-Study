#!/usr/bin/env bash
set -euo pipefail

# Only the sandbox preview exposes an HTTP listener. The normal Maven run stays loopback-only.
cache=${XDG_CACHE_HOME:-$HOME/.cache}/java-study-preview
jdk=zulu21.44.17-ca-jdk21.0.8-linux_x64
maven=apache-maven-3.9.12

unpack() (
    if [[ $(uname -s)-$(uname -m) != Linux-x86_64 ]]; then
        echo 'Install Java 21 and Maven before running the preview on this platform.' >&2
        exit 1
    fi
    mkdir -p "$cache"
    archive=$(mktemp "$cache/download.XXXXXX")
    trap 'rm -f "$archive"' EXIT
    curl -fLsS --retry 2 --max-time 120 "$1" -o "$archive"
    echo "$2  $archive" | sha256sum -c --status
    tar -xzf "$archive" -C "$cache"
)

java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}java
if ! "$java_bin" -version 2>&1 | grep -E 'version "(2[1-9]|[3-9][0-9])([."]|$)' >/dev/null; then
    if [[ ! -x $cache/$jdk/bin/javac ]]; then
        unpack "https://cdn.azul.com/zulu/bin/${jdk}.tar.gz" \
            63f56bbb46958cf57352fba08f2755e0953799195e5545acc0c8a92920beff1e
    fi
    export JAVA_HOME=$cache/$jdk
    export PATH=$JAVA_HOME/bin:$PATH
fi
if ! command -v mvn >/dev/null; then
    if [[ ! -x $cache/$maven/bin/mvn ]]; then
        unpack "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.12/${maven}-bin.tar.gz" \
            fa2c9948729296c23afd18fd01a90f62cdda09a46191b54a8bc3764c2eee812e
    fi
    export PATH=$cache/$maven/bin:$PATH
fi

export SERVER_ADDRESS=127.0.0.1 SERVER_PORT=5173
# A sandbox host may explicitly provide an isolated preview network; never use this for public deployment.
if [[ ${ISOLATED_PREVIEW_NETWORK:-false} == true ]]; then export SERVER_ADDRESS=0.0.0.0; fi
export SPRING_DATASOURCE_URL='jdbc:h2:mem:preview-study;DB_CLOSE_DELAY=-1'
export LOCAL_AI_ENABLED=false GRADER_ENABLED=false OPENAI_API_KEY= ANTHROPIC_API_KEY= RAG_EMBED_ENABLED=false MYSQL_COURSE_ENABLED=false MYSQL_PLAYGROUND_ENABLED=false AI_LOCAL_DAILY_LIMIT=0 AI_CLOUD_DAILY_LIMIT=0 AI_EMBED_DAILY_LIMIT=0
exec mvn -B -Dspring-boot.run.addResources=true spring-boot:run
