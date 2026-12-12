import React from "react";
import {it,expect,afterEach} from "vitest";
import {render,screen,fireEvent,cleanup,within} from "@testing-library/react";
import {VisualConcept,CaseVisualConcept,UnitVisualConcepts} from "./VisualConcept";
import {byId,scenes,caseScenes,unitScenes,sceneForCase,scenesForUnit} from "./visualConcepts";
import {caseHints} from "./commerceFeedback";
afterEach(cleanup);
it("all scenes have bounded prediction choices and valid fixed step traces",()=>{
 expect(scenes).toHaveLength(10);
 expect(new Set(scenes.map(s=>s.id)).size).toBe(10);
 for(const s of scenes){
  expect(s.frames.length).toBeGreaterThanOrEqual(2);
  expect(s.correct).toBeGreaterThanOrEqual(0);
  expect(s.correct).toBeLessThan(s.options.length);
  expect(s.frames.every(f=>f.wrong.length&&f.right.length&&f.explain)).toBe(true);
 }
 for(const [id,scene] of Object.entries(caseScenes)){expect(caseHints[id]).toBeDefined();expect(byId(scene)).toBeDefined();}
 for(const ids of Object.values(unitScenes))for(const id of ids)expect(byId(id)).toBeDefined();
 expect(sceneForCase("unknown")).toBeUndefined();
 expect(scenesForUnit("SPRING","unknown")).toEqual([]);
});
it("walks through the rollback state change without mutating any learner data",()=>{
 render(<VisualConcept scene={byId("transaction")!}/>);
 expect(screen.getByRole("button",{name:"이전 동작"})).toBeDisabled();
 const check=screen.getByRole("button",{name:"예측 확인"});
 expect(check).toBeDisabled();
 fireEvent.click(screen.getByRole("radio",{name:"3"}));fireEvent.click(check);
 expect(screen.getByRole("status")).toHaveTextContent("다시 생각해 보세요");
 fireEvent.click(screen.getByRole("radio",{name:"5"}));fireEvent.click(check);
 expect(screen.getByRole("status")).toHaveTextContent("예측 일치");
 const next=screen.getByRole("button",{name:"다음 동작"});fireEvent.click(next);fireEvent.click(next);
 expect(screen.getByText("단계 3/3")).toBeInTheDocument();
 expect(screen.getByText("5 (롤백)")).toBeInTheDocument();
 expect(next).toBeDisabled();
 fireEvent.click(screen.getByRole("button",{name:"실험 초기화"}));
 expect(screen.getByText("단계 1/3")).toBeInTheDocument();
 expect(check).toBeDisabled();
});
it("only exposes a known failing contract and distinguishes observed status from example",()=>{
 const {rerender}=render(<CaseVisualConcept caseId="insufficientSecondItemRollsBackFirstDeduction" status="PASS"/>);
 expect(screen.queryByText(/관련 개념 시각화/)).not.toBeInTheDocument();
 rerender(<CaseVisualConcept caseId="unknown" status="FAIL"/>);
 expect(screen.queryByText(/관련 개념 시각화/)).not.toBeInTheDocument();
 rerender(<CaseVisualConcept caseId="insufficientSecondItemRollsBackFirstDeduction" status="FAIL"/>);
 expect(screen.getByText(/선택한 실제 계약 상태: FAIL/)).toBeInTheDocument();
 expect(screen.getByText(/실패 원인을 확정한 결과가 아닙니다/)).toBeInTheDocument();
});
it("compares isolation levels without calling either universally wrong",()=>{
 render(<VisualConcept scene={byId("isolation")!}/>);
 expect(screen.getByRole("heading",{name:"READ COMMITTED"})).toBeInTheDocument();
 expect(screen.getByRole("heading",{name:"REPEATABLE READ"})).toBeInTheDocument();
 expect(screen.queryByRole("heading",{name:"문제가 생기는 방식"})).not.toBeInTheDocument();
});
it("connects concepts to lessons without showing unrelated units",()=>{
 const {rerender}=render(<UnitVisualConcepts domain="JAVA" unitId="deep-numbers"/>);
 expect(screen.getByText(/금액 계산 · 정수 오버플로 · 단계별 비교 열기/)).toBeInTheDocument();
 rerender(<UnitVisualConcepts domain="JAVA" unitId="unknown"/>);
 expect(screen.queryByText("코드가 왜 필요한지 눈으로 확인하기")).not.toBeInTheDocument();
});
