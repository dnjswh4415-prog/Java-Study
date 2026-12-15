set -eu
export HOME=/tmp MAVEN_CONFIG=/tmp/.m2
export MAVEN_OPTS="-Xmx256m -XX:ActiveProcessorCount=2 -Duser.home=/tmp"
ulimit -f 32768
mkdir /tmp/lab
cd /tmp/lab
cp /opt/lab/pom.xml .
main=src/main/java/com/example/reservation
tests=src/test/java/com/example/reservation
mkdir -p "$main" "$tests"
IFS= read -r mode
case "$mode" in
  JUNIT) suite=LockerTest; model=Locker; learner=LockerTest ;;
  API) suite=LockerApiTest; model=LockerController; learner=LockerController ;;
  *) exit 1 ;;
esac
readFile() {
  IFS= read -r encoded
  printf '%s' "$encoded" | base64 -d > "$1"
}
readFile "$main/$model.java"
readFile "$tests/$suite.java"
readFile /tmp/Inspect.java
rc=0
mvn -o -B -ntp -Dmaven.repo.local=/opt/m2 -Dtest="$suite" test > /tmp/mvn.log 2>&1 || rc=$?
if grep -q 'COMPILATION ERROR' /tmp/mvn.log; then
  line=$(sed -nE "s@^.*reservation/$learner[.]java:\\[([0-9]+),.*@\\1@p" /tmp/mvn.log | head -1)
  printf 'BUILD_ERROR|%s\n' "${line:-0}"
  exit 0
fi
result=$(java /tmp/Inspect.java "$suite" "$learner" 2>/dev/null) || exit 1
if [ "$rc" != 0 ] && ! printf '%s\n' "$result" | grep -Eq '[|](FAIL|ERROR)[|]'; then exit 1; fi
printf '%s\n' "$result"
