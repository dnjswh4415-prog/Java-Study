# Java collections trace (#58)

Base: #57 ca33aa3. #56 and #57 latest CI in progress with no reported failed steps at branching. Main unchanged.

## Actual observations
On OpenJDK 21.0.12.1 the fixed CollectionDemo runs with --add-opens java.base/java.util=ALL-UNNAMED. Reflection reads actual ArrayList.elementData, LinkedList first/prev/next and HashMap table/node fields after marked operations. Key.hashCode and Key.equals append actual callback events. Local source and regenerated fixture Git blob hashes match the committed source and fixture. No JDI stepping within JDK implementations is claimed.
- ArrayList: 8 records, initial capacity 3, observed capacities 3→4→6, middle insertion shifts logical elements and deletion clears the unused slot.
- LinkedList: 8 records, stable normalized node IDs N1…N5, prev/next links and insertion/deletion. Same final list [10,99,30,40] and get(2)=30.
- HashMap: 9 records, initially no table, capacity 4 on first put, same-hash A/B distinct by equals(false), equal A replaces value without size growth, get(B) calls equals on A then B, remove A preserves B, fourth retained entry expands table to 8. Final size=4;old=10;found=20.
- 25 total snapshots. Operation boundary snapshots are AFTER the marked operation, unlike earlier JDI before-line traces. Green indicates completed operation; the view does not imply instruction-level tracing.

## Learning
Existing execution trace route and Java list-filter, deep-equality, deep-collections, advanced-hashmap lessons. Synchronized list views, observed capacity/size, changed slots, normalized linked node IDs and connections, hash buckets and key callbacks. Previous/next, reset, auto replay, three speeds, next-result predictions, explanations and selection criteria. Full instrumented source available. No new API or scores.
ArrayList indexed access O(1), append amortized O(1), indexed insertion/removal O(n); LinkedList indexed access O(n), link changes O(1) when position known. HashMap good hash distribution supports expected constant-time get/put; collisions and resizing cost time. These are algorithmic explanations, not measured operation counts or latency.

## Verification
python scripts/verification/verify_java_execution_trace.py now reproduces source and all snapshots/stdout with JDK 21. Existing dispatch, constructor and control-flow checks remain. React tests verify snapshot parsing, list links, resize, collision, prediction, playback and route. Actual full CI pending at PR creation.

## Limits
Private field observations are OpenJDK implementation details, not Java API guarantees. The reflection flag is only for the fixed local lab; no untrusted source execution, raw memory addresses, GC timing, arbitrary debugger, JDK library instruction trace or performance ranking. No database/schema changes, LLM usage, existing feature removal or Main merge. Actual learning effects remain unmeasured.
