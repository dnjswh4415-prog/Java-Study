# Java control-flow trace (#57)

Base: #56 a65f8bd, fix for unsupported TypeScript Testing Library option. #56 prior React, debugger reproduction, Commerce CI passed; production TypeScript build failed before fix.

## Observed examples
Executed locally on OpenJDK 21.0.12.1 with javac -g, actual JDI FlowProbe and independent normal java execution.
- Loop: 15 marked breakpoint records. Initial array [2,5,4], even values doubled to [4,5,8], odd index 1 skipped via continue, total 12. At the loop-header breakpoint after an iteration, i is the pre-update observed value, not the next index.
- Recursion: 10 marked records. factorial(3), factorial(2), factorial(1), returns smaller=1 and smaller=2 into the respective waiting frames, then main result=6. Each recursive frame has independent locals, even where waiting frames share a source line.
- Exception: 6 marked breakpoints and 1 actual JDI ExceptionEvent. divide(0) throws java.lang.ArithmeticException at line 10; catchLocation reports main@33; next recorded catch body at line 34 after divide frame removal. The normal return and following println are not visited. result remains -1 before catch assignment, then 99 before finally, then 100 before print.
- Independent normal stdout: 12, 6, 100 respectively.

## Learning flow
Existing execution menu plus Java deep-flow, parse-exception, deep-checked, deep-exception-boundaries lessons. Green active breakpoint, blue waiting call line, orange actual exception event, gray skipped path (only known fixed branches); array index highlight, previous/current cell values, all example frame locals, next-record prediction, explanations, manual step, automatic playback and pause. Previous visualizers retained. Output appears after replay completion.

## Verification
python scripts/verification/verify_java_execution_trace.py compiles the fixed Java sources with debug info in temp dirs and verifies all existing dispatch/constructor examples plus all 32 new records and stdout. React tests verify actual bundled evidence, transitions, controls and route. Full CI required before stable.

## Limits
A fixed recorded replay, not arbitrary-source debugger. Breakpoints represent before-line states; exception event represents actual throw. Catch handler location can differ from first marked catch body. Not every instruction or branch is instrumented; skipped lines are authored annotations grounded in these fixed paths, not generic coverage. No score persistence, API, new dependency, schema modification, or LLM call. Actual learning impact unmeasured; Main untouched.
