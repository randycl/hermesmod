#!/bin/sh
# Hermes Mod — Gradle wrapper.
# Sets up a working PATH so coreutils (mkdir, ls, etc.) are available,
# then invokes the bundled Gradle 8.10.
export PATH="/opt/data/jdk/bin:/opt/data/gradle/gradle-8.10/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
export JAVA_HOME=/opt/data/jdk
exec /opt/data/gradle/gradle-8.10/bin/gradle "$@"
