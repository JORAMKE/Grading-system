#!/usr/bin/env bash
# ./run.sh web | registry | server | lecturer <args> | student <args> | benchmark [seconds]
set -euo pipefail
cd "$(dirname "$0")"
if [[ "${1:-}" == "web" ]]; then
  shift
  exec mvn spring-boot:run "$@"
fi
mvn -q -DskipTests package
CP=target/classes
case "${1:-}" in
  registry) shift; exec java -cp "$CP" ke.ac.kyu.grade.server.RegistryMain "$@" ;;
  server)   shift; exec mvn -q -Dexec.mainClass=ke.ac.kyu.grade.server.ServerMain exec:java ;;
  lecturer) shift; exec java -cp "$CP" ke.ac.kyu.grade.client.LecturerClient "$@" ;;
  student)  shift; exec java -cp "$CP" ke.ac.kyu.grade.client.StudentClient "$@" ;;
  benchmark) shift
             exec taskset -c 0 java -cp "target/classes:target/test-classes" ke.ac.kyu.grade.bench.Benchmark "$@" ;;
  *) echo "usage: $0 registry|server|lecturer|student|benchmark [args]"; exit 1 ;;
esac
