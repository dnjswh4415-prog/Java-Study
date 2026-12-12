# Java execution trace learning (#55)

## Goal
Read source in execution order, not only definitions: declared type vs runtime type, overload resolution, virtual dispatch, explicit super invocation, call frames and return.

## How to use
- Open **코드 실행 흐름** in the main learning navigation, or the deep-dispatch Java lesson.
- Choose overload, override, or super. Step forward/back, reset, or play/pause at one of three speeds.
- Green + current marker = actual recorded breakpoint before executing its statement. Blue + waiting marker = suspended caller at a call expression. Stack is top-first. Current-frame visible locals come from JDI (object references show class, strings show contents); caller locals and library frames are not displayed.
- Predict the next marked location, check it, and expand the explanation. Replay results are not scores.
- Final stdout is shown only after recorded normal process exit.

## Reproducible evidence
The fixed DispatchDemo.java uses separate source lines for call, return and next caller statement. TraceProbe launches this fixed class using Java Debug Interface, installs breakpoints at marked executable lines, records actual frame/method/line and local data, then collects actual stdout. No user-supplied source/arguments are exposed to a new server endpoint.
Run from repo root with JDK 21 and Python 3:
```
python scripts/verification/verify_java_execution_trace.py
```
The script compiles with debug info in a temporary directory, compares full snapshots and source against the bundled JSON, and separately checks non-debug normal execution. Java CI includes this step. The browser replays the recorded data locally and never invokes a debugger, Docker, a model, or the network.

## Boundaries
This is not a general-purpose step debugger: breakpoints cover marked statements, not every instruction. Constructor internals, conditions, framework calls and JVM/library frames are not represented. A suspended call line is not necessarily re-executed on return. Current variables are before that line's execution; the newly assigned value appears at the next relevant breakpoint. Explanations are authored learning material; trace positions/stacks/values/stdout are observed for these fixed examples.
No Main changes, learner DB/schema changes or AI usage. Existing learning functions retained. Future work: more curated scenarios (constructors, this, static dispatch, recursion, exceptions, Java collections, Spring proxies), and separately sandboxed actual learner-source debugging with strict bounds. Do not claim general debugging or measured learning gains from this feature.
