import React from "react";
import {it,expect,afterEach,vi} from "vitest";
import {render,screen,fireEvent,cleanup,act,within} from "@testing-library/react";
import {ConstructorTrace,constructorSteps} from "./ConstructorTrace";
import evidence from "./constructorTrace.json";
afterEach(()=>{cleanup();vi.useRealTimers();});
it("keeps all constructor breakpoints, active frames and observed references consistent",()=>{
 expect(constructorSteps).toHaveLength(16);
 for(const s of constructorSteps){
  expect(s.frames[0].line).toBe(s.line);
  expect(evidence.source[s.line-1]).toContain("// @"+s.mark);
  for(const f of s.frames)for(const v of f.vars)if(/^O\d+$/.test(v.value))expect(s.objects.some(o=>o.id===v.value)).toBe(true);
 }
 const parent=constructorSteps[3];
 expect(parent.frames).toHaveLength(4);
 expect(parent.frames.slice(0,3).map(f=>f.vars.find(v=>v.name==="this")?.value)).toEqual(["O1","O1","O1"]);
 expect(constructorSteps[4].objects[0].fields).toEqual([{name:"childValue",value:"0"},{name:"parentValue",value:"10"}]);
 expect(constructorSteps[5].objects[0].fields[0].value).toBe("7");
});
it("highlights the parent constructor and returns to child field initialization",()=>{
 const {container}=render(<ConstructorTrace/>);
 const next=screen.getByRole("button",{name:"다음 생성자 동작"});
 for(let i=0;i<3;i++)fireEvent.click(next);
 expect(container.querySelector(".trace-active")?.textContent).toContain("this.parentValue = value");
 expect(container.querySelectorAll(".trace-waiting")).toHaveLength(3);
 expect(container.querySelectorAll(".trace-stack li")).toHaveLength(4);
 expect(container.querySelectorAll(".object-ref.O1")).toHaveLength(3);
 expect(container.querySelectorAll(".memory-object")).toHaveLength(1);
 fireEvent.click(next);
 expect(container.querySelector(".trace-active")?.textContent).toContain("childValue = 7");
 expect(container.querySelector(".trace-field-changed")?.textContent).toContain("0 → 10");
});
it("visualizes alias mutation versus a separate object and displays only actual final stdout",()=>{
 const {container}=render(<ConstructorTrace/>);
 const next=screen.getByRole("button",{name:"다음 생성자 동작"});
 for(let i=0;i<8;i++)fireEvent.click(next);
 expect(container.querySelectorAll(".object-ref.O1")).toHaveLength(2);
 fireEvent.click(screen.getByRole("button",{name:/^20$/}));
 fireEvent.click(screen.getByRole("button",{name:"생성자 예측 확인"}));
 expect(screen.getByRole("status")).toHaveTextContent("예측 일치");
 fireEvent.click(next);
 expect(container.querySelector(".trace-field-changed")?.textContent).toContain("10 → 20");
 for(let i=0;i<5;i++)fireEvent.click(next);
 const o1=container.querySelector(".memory-object.O1") as HTMLElement,o2=container.querySelector(".memory-object.O2") as HTMLElement;
 expect(within(o1).getByText("20",{selector:"dd"})).toBeInTheDocument();
 expect(within(o2).getByText("3",{selector:"dd"})).toBeInTheDocument();
 expect(container.querySelectorAll(".object-ref.O2")).toHaveLength(1);
 expect(screen.queryByText("생성자 예제 실제 표준 출력")).not.toBeInTheDocument();
 fireEvent.click(next);fireEvent.click(next);
 expect(screen.getByText("생성자 예제 실제 표준 출력")).toBeInTheDocument();
 expect(container.querySelector("pre")?.textContent).toBe("20:18\n3:10");
 expect(next).toBeDisabled();
});
it("pauses auto playback, resets prediction and never advances after manual navigation",()=>{
 vi.useFakeTimers();render(<ConstructorTrace/>);
 fireEvent.click(screen.getByRole("button",{name:"생성자 자동 재생"}));
 act(()=>vi.advanceTimersByTime(1500));
 expect(screen.getByText("중단점 2/16 · 11줄")).toBeInTheDocument();
 fireEvent.click(screen.getByRole("button",{name:"같은 O1을 초기화한다"}));
 fireEvent.click(screen.getByRole("button",{name:"생성자 예측 확인"}));
 expect(screen.getByRole("status")).toHaveTextContent("예측 일치");
 act(()=>vi.advanceTimersByTime(3000));
 expect(screen.getByText("중단점 2/16 · 11줄")).toBeInTheDocument();
 fireEvent.click(screen.getByRole("button",{name:"생성자 처음부터"}));
 expect(screen.getByText("중단점 1/16 · 20줄")).toBeInTheDocument();
 expect(screen.queryByRole("status")).not.toBeInTheDocument();
});
it("compares only observed fields by object identity at consecutive breakpoints",()=>{
 render(<ConstructorTrace/>);
 const next=screen.getByRole("button",{name:"다음 생성자 동작"});
 const comparison=screen.getByRole("region",{name:"객체 필드 전후 비교"});
 const row=(name:string)=>within(comparison).getByText(name).closest("li");
 expect(comparison).toHaveTextContent("아직 비교할 필드가 없습니다.");
 fireEvent.click(next);
 expect(row("O1.parentValue")).toHaveTextContent("미관찰 → 0 · 비교 불가");
 fireEvent.click(next);
 expect(row("O1.parentValue")).toHaveTextContent("0 → 0 · 같은 값");
 for(let i=2;i<9;i++)fireEvent.click(next);
 expect(row("O1.parentValue")).toHaveTextContent("10 → 20 · 값 변경");
 fireEvent.click(next);
 expect(row("O1.parentValue")).toHaveTextContent("20 → 20 · 같은 값");
 expect(row("O2.parentValue")).toHaveTextContent("미관찰 → 0 · 비교 불가");
 fireEvent.click(next);fireEvent.click(next);
 expect(row("O2.parentValue")).toHaveTextContent("0 → 3 · 값 변경");
});
it.each([
 [1,"O2를 새로 생성한다","생성자 호출 횟수"],
 [3,"별도로 생성된 Parent 객체","위아래 프레임"],
 [7,"새로운 Parent 객체","선언 타입 Parent"],
 [8,"10","대입 직전의 필드 값"]
] as const)("explains the specific wrong prediction at index %i only after checking",(index,answer,feedback)=>{
 render(<ConstructorTrace/>);
 const next=screen.getByRole("button",{name:"다음 생성자 동작"});
 for(let i=0;i<index;i++)fireEvent.click(next);
 const wrong=screen.getByRole("button",{name:answer});
 fireEvent.click(wrong);
 expect(screen.queryByText(new RegExp(feedback))).toBeNull();
 fireEvent.click(screen.getByRole("button",{name:"생성자 예측 확인"}));
 expect(screen.getByRole("status")).toHaveTextContent(feedback);
 fireEvent.click(next);
 expect(screen.queryByRole("status")).toBeNull();
});
