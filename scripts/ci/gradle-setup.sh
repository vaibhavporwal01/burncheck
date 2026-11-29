#!/usr/bin/env bash
# CI only. Prints the runner's CPU, memory and disk, sets the Gradle daemon heap for CI, starts the
# daemon and prints the heap it actually got. Used by the CI and Deploy dev workflows, so a hang or
# an out-of-memory can be read from the log (docs/NOTES.md, Deploy dev run 46280683265).
#
# The heap goes in $GRADLE_USER_HOME/gradle.properties, which takes precedence over the project's
# gradle.properties (-Xmx2g for local machines). GitHub's ubuntu-latest runner has 4 CPUs and 16 GB.
set -euo pipefail

GRADLE_CI_JVMARGS="${GRADLE_CI_JVMARGS:--Xmx4g -XX:MaxMetaspaceSize=1g -XX:+HeapDumpOnOutOfMemoryError -Dfile.encoding=UTF-8}"

echo "== Runner"
echo "cpus: $(nproc)"
free -m
df -h . | tail -1

user_home="${GRADLE_USER_HOME:-$HOME/.gradle}"
mkdir -p "$user_home"
props="$user_home/gradle.properties"
touch "$props"
grep -v '^org\.gradle\.jvmargs=' "$props" > "$props.tmp" || true
echo "org.gradle.jvmargs=$GRADLE_CI_JVMARGS" >> "$props.tmp"
mv "$props.tmp" "$props"
echo "== Gradle daemon JVM args (from $props)"
grep '^org\.gradle\.jvmargs=' "$props"

# Start the daemon now so its real heap can be printed before the build uses it.
./gradlew --console=plain --quiet help > /dev/null
echo "== Gradle daemon heap"
found=false
for pid in $(pgrep -f 'org.gradle.launcher.daemon.bootstrap.GradleDaemon' || true); do
  found=true
  jcmd "$pid" VM.flags 2>/dev/null | tr ' ' '\n' | grep -E '^-XX:(MaxHeapSize|InitialHeapSize|MaxMetaspaceSize)=' \
    | sed "s/^/pid $pid: /" || echo "pid $pid: jcmd could not read flags"
done
$found || echo "no Gradle daemon running"
