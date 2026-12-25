#!/bin/sh
set -eu
umask 077

invalid() {
    echo "Invalid application log configuration: $1" >&2
    exit 1
}

case ${KARABAKOM_LOG_LEVEL-INFO} in DEBUG|INFO|WARN|ERROR) ;; *) invalid level ;; esac
if [ "${KARABAKOM_LOG_DIR+x}" = x ]; then
    dir=$KARABAKOM_LOG_DIR
    [ -d "$dir" ] && [ -w "$dir" ] && [ -x "$dir" ] || invalid directory
    name=${KARABAKOM_LOG_NAME-application}
    case "$name" in ''|[.-]*|*[!a-zA-Z0-9_-]*) invalid name ;; esac
    [ "${#name}" -le 64 ] || invalid name
    size=${KARABAKOM_LOG_SIZE_MB-10}
    cap=${KARABAKOM_LOG_CAP_MB-200}
    for number in "$size" "$cap" "${KARABAKOM_LOG_DAYS-14}"; do
        case "$number" in ''|0*|*[!0-9]*|??????*) invalid limits ;; esac
    done
    [ "$cap" -ge "$size" ] || invalid archive-cap
    file=$dir/$name.log
    [ ! -L "$file" ] || invalid file
    [ ! -e "$file" ] || [ -f "$file" ] || invalid file
    : >> "$file"
fi
exec java -cp '/opt/karabakom/lib/*' org.karabakom.mcp.McpApplication "$@"
