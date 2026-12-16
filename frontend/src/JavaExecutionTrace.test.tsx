import React from "react";
import {it,expect,afterEach,vi} from "vitest";
import {render,screen,fireEvent,cleanup,act} from "@testing-library/react";
import {JavaExecutionTrace,parseScenario} from "./JavaExecutionTrace";
import evidence from "./javaExecutionTrace.json";
afterEach(()=>{cleanup();vi.useRealTimers();});
it("maps every real breakpoint to source and its current JVM frame",()=>{
 for(const mode of ["overload","override","super"] as const){
  const data=parseScenario(mode);
  for(const step of data.steps){
   expect(evidence.source[step.line-1]).toContain("// @"+step.mark);
   expect(step.stack[0].line).toBe(step.line);
  }
 }
 expect(parseScenario("overload").output).toEqual(["Child:Object"]);
 expect(parseScenario("override").output).toEqual(["Parent:Object","Child:Object"]);
 expect(parseScenario("super").output).toEqual(["Parent:String -> Child:String"]);
});
it("follows child to parent and back to the caller; final output only after completion",()=>{
 const {container}=render(<JavaExecutionTrace/>);
 fireEvent.change(screen.getByLabelText("실행 예제"),{target:{value:"super"}});
 const next=screen.getByRole("button",{name:"다음 실행 위치"});
 fireEvent.click(next);fireEvent.click(next);fireEvent.click(next);
 expect(container.querySelector(".trace-active")?.textContent).toContain("super.speak(value)");
 fireEvent.click(next);
 expect(container.querySelector(".trace-active")?.textContent).toContain('return "Parent:String"');
 expect(container.querySelectorAll(".trace-waiting")).toHaveLength(2);
 expect(container.querySelectorAll(".trace-stack li")).toHaveLength(3);
 expect(container.querySelector(".trace-frame-current")?.textContent).toContain("Parent.speak(String)");
 fireEvent.click(next);
 expect(container.querySelector(".trace-active")?.textContent).toContain('return base +');
 expect(container.querySelectorAll(".trace-stack li")).toHaveLength(2);
 expect(screen.getByText("Parent:String",{selector:"dd"})).toBeInTheDocument();
 fireEvent.click(next);
 expect(container.querySelectorAll(".trace-stack li")).toHaveLength(1);
 expect(screen.queryByText("실제 JVM 최종 표준 출력")).not.toBeInTheDocument();
 fireEvent.click(next);
 expect(container.querySelector(".trace-active")).toBeNull();
 expect(screen.getByText("실제 JVM 최종 표준 출력")).toBeInTheDocument();
 expect(screen.getByText("Parent:String -> Child:String",{selector:"pre"})).toBeInTheDocument();
 expect(next).toBeDisabled();
});
it("can predict the next location then reset without writing any score",()=>{
 render(<JavaExecutionTrace/>);
 const next=screen.getByRole("button",{name:"다음 실행 위치"});
 fireEvent.click(next);fireEvent.click(next);
 const select=screen.getByLabelText("다음 실행 위치 예측");
 fireEvent.change(select,{target:{value:"4"}});
 fireEvent.click(screen.getByRole("button",{name:"이동 예측 확인"}));
 expect(screen.getByRole("status")).toHaveTextContent("실제 다음 표시 중단점: 13줄");
 fireEvent.click(next);
 expect(screen.queryByRole("status")).not.toBeInTheDocument();
 fireEvent.click(screen.getByRole("button",{name:"처음부터"}));
 expect(screen.getByText("중단점 1/5 · 22줄")).toBeInTheDocument();
});
it("auto replay pauses and manual steps stop the timer",()=>{
 vi.useFakeTimers();
 render(<JavaExecutionTrace/>);
 fireEvent.click(screen.getByRole("button",{name:"자동 재생"}));
 act(()=>{vi.advanceTimersByTime(1500);});
 expect(screen.getByText("중단점 2/5 · 23줄")).toBeInTheDocument();
 fireEvent.click(screen.getByRole("button",{name:"일시 정지"}));
 act(()=>{vi.advanceTimersByTime(3000);});
 expect(screen.getByText("중단점 2/5 · 23줄")).toBeInTheDocument();
 fireEvent.click(screen.getByRole("button",{name:"자동 재생"}));
 fireEvent.click(screen.getByRole("button",{name:"다음 실행 위치"}));
 act(()=>{vi.advanceTimersByTime(3000);});
 expect(screen.getByText("중단점 3/5 · 25줄")).toBeInTheDocument();
});

it.each([
 ["overload",2,"26","실행 순서"],
 ["override",3,"30","실행 순서"],
 ["override",6,"32","실행 순서"],
 ["overload",2,"17","오버로딩"],
 ["overload",2,"4","오버라이딩"],
 ["super",2,"13","오버로딩"],
 ["super",3,"18","super 호출 · 현재 객체"],
 ["super",4,"35","반환 순서"],
 ["super",5,"7","호출과 반환 · return"]
])("explains the selected wrong target only after checking %s step %i choice %s",(mode,count,answer,reason)=>{
 render(<JavaExecutionTrace/>);
 fireEvent.change(screen.getByLabelText("실행 예제"),{target:{value:mode}});
 for(let i=0;i<Number(count);i++)fireEvent.click(screen.getByText("다음 실행 위치"));
 const select=screen.getByLabelText("다음 실행 위치 예측");
 fireEvent.change(select,{target:{value:answer}});
 expect(screen.queryByRole("status")).toBeNull();
 fireEvent.click(screen.getByText("이동 예측 확인"));
 expect(screen.getByRole("status")).toHaveTextContent(String(reason));
 fireEvent.change(select,{target:{value:""}});
 expect(screen.queryByRole("status")).toBeNull();
});

it("compares a returning caller with its own previous observation and not the callee",()=>{
 const {container}=render(<JavaExecutionTrace/>);
 fireEvent.change(screen.getByLabelText("실행 예제"),{target:{value:"super"}});
 for(let i=0;i<4;i++)fireEvent.click(screen.getByText("다음 실행 위치"));
 expect(screen.getByText(/새 호출 · 이 프레임/)).toBeVisible();
 expect(container.querySelector(".prior-local")).toBeNull();
 fireEvent.click(screen.getByText("다음 실행 위치"));
 expect(screen.getByText(/이전 관찰\(17줄\) → 현재\(18줄\)/)).toBeVisible();
 expect(screen.getByText("base").parentElement).toHaveTextContent("미관찰 →Parent:String");
 fireEvent.click(screen.getByText("다음 실행 위치"));
 expect(screen.getByText(/이전 관찰\(34줄\) → 현재\(35줄\)/)).toBeVisible();
 expect(screen.queryByText("base")).toBeNull();
});
