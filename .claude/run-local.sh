#!/bin/sh
# Lancement en profil local sous macOS : base PostgreSQL locale ACHAT_APPROV_LOCAL
# (restaurée par AFG-approv-achat/.claude/restaurer-base-locale.sh), port 8083.
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
cd "$(dirname "$0")/.." || exit 1
exec ./mvnw spring-boot:run -Dspring-boot.run.profiles=local -Dspring-boot.run.arguments="--server.port=8083"
