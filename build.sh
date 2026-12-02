#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p build dist
javac --release 17 -d build src/main/java/*.java
jar --create --file dist/app.jar --main-class Main -C build . -C src/main/resources .
