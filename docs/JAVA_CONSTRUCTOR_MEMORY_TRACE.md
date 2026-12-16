# Constructor and object-reference trace (#56)

Base: #55 import fix e0fee74. Prior #55 Commerce CI passed; React and JDI revalidation passed on the fix commit, other regression steps pending when branching.

## Actual observations
OpenJDK 21.0.12.1 local run, javac -g and JDI ConstructorProbe. 16 marked breakpoints, final normal stdout 20:18 and 3:10. At the first Parent constructor body all three constructor receiver frames refer to the same JDI uniqueID, normalized to O1. Before the child field initializer the parent field is 10 and child field 0; before the child constructor body the child field is 7. After both child constructors first has fields 10,18. Reference assignment alias=first does not allocate another object; the mutation through alias gives O1 parentValue 20. A later new Child(3) gives distinct O2 with fields 3,10.

## Learning screen
Existing code execution route plus Java deep-dispatch, deep-references and advanced-jvm lessons. Green active line (pre-execution breakpoint), blue suspended callers, call frames with this/locals, O1/O2 matching reference labels and colors, observed instance field values including inherited fields, changed values since previous recorded breakpoint, manual forward/back, reset, three replay speeds, prediction and explanation. Final stdout only at completion. Existing dispatch playback stays intact.

## Reproduction
Run python scripts/verification/verify_java_execution_trace.py with JDK 21. This verifies prior dispatch examples and the new full constructor trace and normal stdout against bundled fixtures. CI includes the same step. The fixed probe examines only objects referenced by visible variables and receiver in example frames. O1/O2 are normalized object identities, not addresses or allocation counters. This is a conceptual Stack/Heap view, not physical layout, whole-heap enumeration, GC, or arbitrary-source debugger. Object constructor internal execution is omitted; breakpoint states are before the marked line. No new API, data persistence, schema change, model calls or Main merge. Tests and full CI must pass before declaring stable.

## 이전 관찰과 비교하기

`ConstructorTrace.tsx`는 연속한 중단점의 객체 식별자와 필드명을 함께 비교한다. O1의 parentValue가 10에서 20으로 변한 뒤 O2에 처음 보인 0은 다른 객체의 관찰이다. 양쪽 모두 보인 값에서만 변경과 유지를 구분한다. 화면에서 사라져도 객체 소멸을 뜻하지 않는다.

`ConstructorTrace.test.tsx`는 첫 관찰, 유지, 변경, 새 객체를 검사한다. 또한 생성자 위임, 부모 생성자의 this, 참조 대입, 별칭을 통한 변경을 예측하는 네 지점에서 오답을 확인한 뒤에만 해당 오해를 설명하는지 확인한다.
