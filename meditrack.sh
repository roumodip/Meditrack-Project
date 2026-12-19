#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
if [ -n "${JAVA_HOME:-}" ]; then
  PATH="$JAVA_HOME/bin:$PATH"
  export PATH
fi

build() {
  mkdir -p build/classes
  find src/main/java -name '*.java' | sort > build/sources.txt
  javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d build/classes @build/sources.txt
  jar cfe build/meditrack.jar com.airtribe.meditrack.Main -C build/classes .
  echo "Built build/meditrack.jar"
}

case "${1:-run}" in
  build) build ;;
  test) shift; build; exec java -cp build/meditrack.jar com.airtribe.meditrack.test.TestRunner "$@" ;;
  docs)
    mkdir -p build
    javadoc -quiet -Xdoclint:all,-missing -Werror -encoding UTF-8 -docencoding UTF-8 \
      -notimestamp -d build/api -sourcepath src/main/java -subpackages com.airtribe.meditrack
    echo "Open build/api/index.html"
    ;;
  run)
    if [ "$#" -gt 0 ]; then shift; fi
    build
    exec java -jar build/meditrack.jar "$@"
    ;;
  *) echo 'Usage: ./meditrack.sh build | test [--core | TC_01 ...] | docs | run [--demo | --loadData]' >&2; exit 2 ;;
esac
