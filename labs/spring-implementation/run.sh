#!/bin/bash
set -eu
export HOME=/tmp
export MAVEN_CONFIG=/tmp/.m2
export MAVEN_OPTS="-Xmx256m -XX:ActiveProcessorCount=2 -Duser.home=/tmp"
mode="${1:-}"
challenge="${2:-reservation-api}"
case "$challenge" in
 reservation-api) public=PublicContractTest; full=FullContractTest; all=10;;
 coupon-claim) public=CouponPublicTest; full=CouponFullTest; all=8;;
 seat-cancellation) public=CancelPublicTest; full=CancelFullTest; all=10;;
 bundle-reservation) [ "$mode" = FULL ] || exit 125; public=; full=BundleFullTest; all=12;;
 *) exit 125;;
esac
case "$mode" in PUBLIC) suite="$public"; expected=4;; FULL) suite="${public:+$public,}$full"; expected=$all;; *) exit 125;; esac
mkdir -p /tmp/lab
cp /opt/lab/pom.xml /tmp/lab/
if [ "$challenge" = bundle-reservation ]; then
 # Maven compiles all discovered tests. The single-item tests use a different Java API.
 tests=src/test/java/com/example/reservation
 mkdir -p "/tmp/lab/$tests"
 cp -r /opt/lab/src/main /tmp/lab/src/
 cp "/opt/lab/$tests/EngineVerification.java" /opt/BundleFullTest.java "/tmp/lab/$tests/"
else
 cp -r /opt/lab/src /tmp/lab/
fi
cd /tmp/lab
for file in ReservationController.java ReservationService.java ProductRepository.java; do
 IFS= read -r line || exit 125
 printf '%s' "$line" | base64 -d > "src/main/java/com/example/reservation/$file" || exit 125
done
# No network downloads, host mounts, secrets, or learner-supplied build/test files.
ulimit -f 32768
rc=0
mvn -o -B -ntp -Dmaven.repo.local=/opt/m2 -Dtest="$suite" test > /tmp/mvn.log 2>&1 || rc=$?
total=0; failed=0; skipped=0
attr(){ printf '%s\n' "$1" | sed -n "s/.* $2=\"\([0-9][0-9]*\)\".*/\1/p"; }
for name in $(printf '%s' "$suite" | tr ',' ' '); do
 report="target/surefire-reports/TEST-com.example.reservation.$name.xml"
 if [ ! -f "$report" ]; then
  if grep -q 'COMPILATION ERROR' /tmp/mvn.log; then
   printf 'RESULT|BUILD_ERROR|0|0\n'
   # bounded compiler diagnostics only; never expose private test inputs
   if [ "$mode" = FULL ]; then sed -nE -f /opt/compiler-location.sed /tmp/mvn.log; fi
   if [ "$mode" = PUBLIC ]; then grep -E '^\[ERROR\]' /tmp/mvn.log | head -c 1800 || true; fi
   exit 0
  fi
  printf 'RESULT|EXECUTION_ERROR|0|0\n'; exit 0
 fi
 header=$(grep -m1 '<testsuite ' "$report" || true)
 n=$(attr "$header" tests); f=$(attr "$header" failures); e=$(attr "$header" errors); s=$(attr "$header" skipped)
 if [ -z "$n" ] || [ -z "$f" ] || [ -z "$e" ] || [ -z "$s" ]; then printf 'RESULT|EXECUTION_ERROR|0|0\n'; exit 0; fi
 total=$((total+n)); failed=$((failed+f+e)); skipped=$((skipped+s))
done
if [ "$total" -ne "$expected" ] || [ "$skipped" -ne 0 ] || [ "$failed" -gt "$total" ]; then printf 'RESULT|EXECUTION_ERROR|0|0\n'; exit 0; fi
passed=$((total-failed))
if [ "$rc" -eq 0 ] && [ "$failed" -eq 0 ]; then printf 'RESULT|PASS|%s|%s\n' "$passed" "$total"
elif [ "$rc" -ne 0 ] && [ "$failed" -gt 0 ]; then printf 'RESULT|FAIL|%s|%s\n' "$passed" "$total"
else printf 'RESULT|EXECUTION_ERROR|0|0\n'; exit 0; fi
java -Xmx64m -cp /opt CaseReport "$suite"
