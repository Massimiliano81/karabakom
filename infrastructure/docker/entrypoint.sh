#!/bin/sh
set -eu
umask 077
exec java -cp '/opt/karabakom/lib/*' org.karabakom.mcp.McpApplication "$@"
