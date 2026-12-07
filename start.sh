#!/bin/bash
set -e
cd "$(dirname "$0")"
JAR=target/MultiCLIA-jar-with-dependencies.jar
if [ ! -f "$JAR" ]; then
  mvn -q package -DskipTests
fi
java -jar "$JAR"
