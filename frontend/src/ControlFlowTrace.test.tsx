import React from "react";
import {it,expect,afterEach,vi} from "vitest";
import {render,screen,fireEvent,cleanup,act} from "@testing-library/react";
import {ControlFlowTrace,parseFlow} from "./ControlFlowTrace";
import evidence from "./flowTrace.json";
afterEach(()=>{cleanup();vi.useRealTimers();});
it("preserves recorded frame locations, actual exception handler and stdout",()=>{
 for(const mode of ["loop","recursion","exception"] as const){
  for(const step of parseFlow(mode).steps){
   expect(step.frames[0].line).toBe(step.line);
   if(step.mark!=="exceptionThrown")expect(evidence.source[step.line-1]).toContain("// @"+step.mark);
  }
 }
 expect(parseFlow("loop").steps).toHaveLength(15);
 expect(parseFlow("recursion").steps).toHaveLength(10);
 expect(parseFlow("exception").steps).toHaveLength(7);
 expect(parseFlow("loop").output).toEqual(["12"]);
 expect(parseFlow("recursion").output).toEqual(["6"]);
 expect(parseFlow("exception").output).toEqual(["100"]);
 expect(parseFlow("exception").steps[3].detail).toBe("java.lang.ArithmeticException;handler=main@33");
 expect(parseFlow("exception").steps.map(s=>s.mark)).not.toContain("unreachable");
});
it("highlights array indices, changed values and the skipped odd element",()=>{
 const {container}=render(<ControlFlowTrace/>);
 const next=screen.getByRole("button",{name:"다음 제어 흐름"});
 for(let i=0;i<5;i++)fireEvent.click(next);
 expect(container.querySelector(".flow-array-active")?.textContent).toContain("index 0");
 expect(screen.getByText("변경 2 → 4")).toBeInTheDocument();
 for(let i=0;i<3;i++)fireEvent.click(next);
 expect(container.querySelector(".trace-active")?.textContent).toContain("continue;");
 expect(container.querySelectorAll(".trace-skipped")).toHaveLength(2);
 expect(container.querySelector(".flow-array-active")?.textContent).toContain("index 1");
 fireEvent.change(screen.getByLabelText("제어 흐름 다음 위치 예측"),{target:{value:"17"}});
 fireEvent.click(screen.getByRole("button",{name:"제어 흐름 예측 확인"}));
 expect(screen.getByRole("status")).toHaveTextContent("예측 일치");
 for(let i=0;i<7;i++)fireEvent.click(next);
 expect(container.querySelector("pre")?.textContent).toBe("12");
 expect(next).toBeDisabled();
});
it("shows distinct recursive frames and real smaller return values",()=>{
 const {container}=render(<ControlFlowTrace/>);
 fireEvent.change(screen.getByLabelText("제어 흐름 예제"),{target:{value:"recursion"}});
 const next=screen.getByRole("button",{name:"다음 제어 흐름"});
 for(let i=0;i<6;i++)fireEvent.click(next);
 expect(container.querySelectorAll(".trace-stack li")).toHaveLength(4);
 expect(container.querySelector(".trace-active")?.textContent).toContain("return 1");
 fireEvent.click(next);
 expect(container.querySelectorAll(".trace-stack li")).toHaveLength(3);
 expect(screen.getByText("smaller = 1")).toBeInTheDocument();
 fireEvent.click(next);
 expect(screen.getByText("smaller = 2")).toBeInTheDocument();
 fireEvent.click(next);fireEvent.click(next);
 expect(container.querySelector("pre")?.textContent).toBe("6");
});
it("distinguishes actual exception event, stack removal and finally",()=>{
 const {container}=render(<ControlFlowTrace/>);
 fireEvent.change(screen.getByLabelText("제어 흐름 예제"),{target:{value:"exception"}});
 const next=screen.getByRole("button",{name:"다음 제어 흐름"});
 for(let i=0;i<3;i++)fireEvent.click(next);
 expect(container.querySelector(".trace-line.trace-exception")?.textContent).toContain("12 / divisor");
 expect(screen.getByText("JDI 처리 위치: main@33")).toBeInTheDocument();
 expect(container.querySelectorAll(".trace-stack li")).toHaveLength(2);
 fireEvent.click(next);
 expect(container.querySelectorAll(".trace-stack li")).toHaveLength(1);
 expect(container.querySelectorAll(".trace-skipped")).toHaveLength(2);
 expect(screen.getByText("result = -1")).toBeInTheDocument();
 fireEvent.click(next);expect(screen.getByText("result = 99")).toBeInTheDocument();
 fireEvent.click(next);expect(screen.getByText("result = 100")).toBeInTheDocument();
 fireEvent.click(next);expect(container.querySelector("pre")?.textContent).toBe("100");
});
it("stops automatic playback on manual movement and scenario change",()=>{
 vi.useFakeTimers();render(<ControlFlowTrace/>);
 fireEvent.click(screen.getByRole("button",{name:"제어 흐름 자동 재생"}));
 act(()=>{vi.advanceTimersByTime(1500);});
 expect(screen.getByText("기록 2/15 · 16줄")).toBeInTheDocument();
 fireEvent.click(screen.getByRole("button",{name:"다음 제어 흐름"}));
 act(()=>{vi.advanceTimersByTime(3000);});
 expect(screen.getByText("기록 3/15 · 17줄")).toBeInTheDocument();
 fireEvent.change(screen.getByLabelText("제어 흐름 예제"),{target:{value:"exception"}});
 expect(screen.getByText("기록 1/7 · 29줄")).toBeInTheDocument();
});
