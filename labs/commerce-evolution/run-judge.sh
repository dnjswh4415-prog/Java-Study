#!/bin/bash
set -eu
export HOME=/tmp MAVEN_CONFIG=/tmp/.m2
export MAVEN_OPTS="-Xmx256m -XX:ActiveProcessorCount=2 -Duser.home=/tmp"
case "${1:-}" in
 1) suite=ProductV1ContractTest; expected=5;;
 2) suite=ProductV1ContractTest,MemberV2ContractTest; expected=11;;
 3) suite=ProductV1ContractTest,MemberV2ContractTest,AuthV3ContractTest; expected=18;;
 4) suite=ProductV1ContractTest,MemberV2ContractTest,AuthV3ContractTest,OrderV4ContractTest; expected=26;;
 5) suite=ProductV1ContractTest,MemberV2ContractTest,AuthV3ContractTest,OrderV4ContractTest,ConcurrencyV5ContractTest; expected=34;;
 *) exit 125;;
esac
mkdir -p /tmp/lab
cp /opt/lab/pom.xml /tmp/lab/
cp -r /opt/lab/src /tmp/lab/
cd /tmp/lab
dir=src/main/java/com/example/evolution
mkdir -p "$dir"
count=0
while IFS=' ' read -r name encoded; do
 [[ "$name" =~ ^[A-Za-z][A-Za-z0-9]{0,63}\.java$ ]] || exit 125
 [[ ! -e "$dir/$name" ]] || exit 125
 count=$((count+1))
 [[ "$count" -le 30 ]] || exit 125
 printf '%s' "$encoded" | base64 -d > "$dir/$name" || exit 125
done
[[ "$count" -gt 0 ]] || exit 125
ulimit -f 32768
rc=0
mvn -o -B -ntp -Dmaven.repo.local=/opt/m2 -Dtest="$suite" test >/tmp/mvn.log 2>&1 || rc=$?
if grep -q 'COMPILATION ERROR' /tmp/mvn.log; then
 printf 'RESULT|BUILD_ERROR|0|0\n'
 exit 0
fi
java -Xmx64m -cp /opt JudgeReport "$suite" "$expected" "$rc"
