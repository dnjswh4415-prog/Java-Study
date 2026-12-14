import React from "react";
import {it,expect,vi,afterEach} from "vitest";
import {render,screen,fireEvent,waitFor,cleanup} from "@testing-library/react";
import {CommerceEvolution} from "./CommerceEvolution";
import {api} from "./api";
vi.mock("./api",()=>({api:vi.fn()}));
vi.mock("@uiw/react-codemirror",()=>({default:({value,onChange,editable}:any)=><textarea aria-label="Java 소스 편집기" value={value} disabled={!editable} onChange={e=>onChange(e.target.value)}/>}));
afterEach(()=>{cleanup();vi.resetAllMocks();localStorage.clear();});
it("edits multiple files without automatic grading and requires a prior stage",async()=>{
 const mock=vi.mocked(api);
 mock.mockResolvedValueOnce({enabled:true,revision:"r1",starter:{"A.java":"class A {}","B.java":"class B {}"},history:[]});
 render(<CommerceEvolution/>);
 fireEvent.click(await screen.findByRole("button",{name:"기본 편집기로 전환"}));
 await screen.findByLabelText("Java 소스 편집");
 fireEvent.change(screen.getByLabelText("Java 소스 편집"),{target:{value:"class A {int i;}"}});
 fireEvent.change(screen.getByLabelText("Java 파일 선택"),{target:{value:"B.java"}});
 expect(screen.getByLabelText("Java 소스 편집")).toHaveValue("class B {}");
 fireEvent.change(screen.getByLabelText("Java 파일 선택"),{target:{value:"A.java"}});
 expect(screen.getByLabelText("Java 소스 편집")).toHaveValue("class A {int i;}");
 expect(mock).toHaveBeenCalledTimes(1);
 fireEvent.change(screen.getByLabelText("연속 프로젝트 단계"),{target:{value:"2"}});
 expect(screen.getByRole("button",{name:"전체 계약 제출"})).toBeDisabled();
});
it("only submits explicitly and displays server result",async()=>{
 const mock=vi.mocked(api);
 mock.mockResolvedValueOnce({enabled:true,revision:"r1",starter:{"A.java":"class A {}"},history:[]});
 mock.mockResolvedValueOnce({id:"attempt",sourceHash:"a".repeat(64),result:{status:"FAIL",passed:1,total:5,cases:[{id:"fixture",status:"FAIL"}]}});
 mock.mockResolvedValueOnce([]);
 render(<CommerceEvolution/>);
 await screen.findByRole("button",{name:"전체 계약 제출"});
 fireEvent.click(screen.getByRole("button",{name:"전체 계약 제출"}));
 await screen.findByText("FAIL · 1/5");
 expect(mock).toHaveBeenCalledWith("/commerce-evolution/run","POST",{stage:1,engine:"H2",revision:"r1",baselineId:null,files:{"A.java":"class A {}"}});
 await waitFor(()=>expect(mock).toHaveBeenCalledTimes(3));
});

it("compares a stored snapshot without replacing current edits",async()=>{
 const mock=vi.mocked(api);
 const old={id:"old",stage:1,revision:"r1",engine:"MYSQL",status:"PASS",passed:5,total:5,sourceHash:"a".repeat(64),baselineId:null,createdAt:"2026-12-12"};
 mock.mockResolvedValueOnce({enabled:true,revision:"r1",starter:{"A.java":"class A {int current;}","C.java":"class C {}"},history:[old]});
 mock.mockResolvedValueOnce({files:{"A.java":"class A {int previous;}","B.java":"class B {}"}});
 render(<CommerceEvolution/>);
 fireEvent.change(await screen.findByLabelText("비교 기준 제출"),{target:{value:"old"}});
 fireEvent.click(screen.getByRole("button",{name:"파일 변경 비교"}));
 await screen.findByRole("heading",{name:"이전 · A.java"});
 expect(await screen.findByLabelText("Java 소스 편집기")).toHaveValue("class A {int current;}");
 expect(screen.getByText("class A {int previous;}")).toBeInTheDocument();
 expect(screen.getByRole("button",{name:"B.java"}).parentElement).toHaveTextContent("삭제");
 expect(screen.getByRole("button",{name:"C.java"}).parentElement).toHaveTextContent("추가");
});
it("shows only an explicit rule-based hint after a real failed case",async()=>{
 const mock=vi.mocked(api);
 mock.mockResolvedValueOnce({enabled:true,revision:"r1",starter:{"A.java":"class A {}"},history:[]});
 mock.mockResolvedValueOnce({id:"attempt",sourceHash:"a".repeat(64),result:{status:"FAIL",passed:4,total:5,cases:[{id:"inactiveAndUnknownAreNotFound",status:"FAIL"}]}});
 mock.mockResolvedValueOnce([]);
 render(<CommerceEvolution/>);
 fireEvent.click(await screen.findByRole("button",{name:"전체 계약 제출"}));
 const hint=await screen.findByRole("button",{name:"실패 점검 안내"});
 expect(screen.queryByText(/확정된 오류 원인은 아님/)).not.toBeInTheDocument();
 fireEvent.click(hint);
 expect(screen.getByText(/확정된 오류 원인은 아님/)).toBeInTheDocument();
 expect(screen.getByRole("link",{name:/개념 복습/})).toHaveAttribute("href","#/spring/mvc");
 await waitFor(()=>expect(mock).toHaveBeenCalledTimes(3));
});

it("adds only missing V4 starter files and submits with V4 revision and prior MySQL checkpoint",async()=>{
 const mock=vi.mocked(api);
 const previous={id:"v3",stage:3,revision:"r1",engine:"MYSQL",status:"PASS",passed:18,total:18,sourceHash:"a".repeat(64),baselineId:"v2",createdAt:"2026-12-12"};
 mock.mockResolvedValueOnce({enabled:true,revision:"r1",stage4Revision:"r4",starter:{"A.java":"class A {}","OrderService.java":"class OrderService {}","Inventory.java":"class Inventory {}"},history:[previous]});
 mock.mockResolvedValueOnce({id:"attempt",sourceHash:"b".repeat(64),result:{status:"PASS",passed:26,total:26,cases:[]}});
 mock.mockResolvedValueOnce([previous]);
 render(<CommerceEvolution/>);
 fireEvent.change(await screen.findByLabelText("연속 프로젝트 단계"),{target:{value:"4"}});
 fireEvent.change(screen.getByLabelText("이전 단계 기준 제출"),{target:{value:"v3"}});
 fireEvent.change(screen.getByLabelText("Java 파일 선택"),{target:{value:"OrderService.java"}});
 fireEvent.change(await screen.findByLabelText("Java 소스 편집기"),{target:{value:"class OrderService {int myCode;}"}});
 fireEvent.click(screen.getByRole("button",{name:"누락된 V4 템플릿 추가"}));
 expect(await screen.findByLabelText("Java 소스 편집기")).toHaveValue("class OrderService {int myCode;}");
 fireEvent.click(screen.getByRole("button",{name:"전체 계약 제출"}));
 await screen.findByText("PASS · 26/26");
 expect(mock).toHaveBeenCalledWith("/commerce-evolution/run","POST",expect.objectContaining({stage:4,revision:"r4",baselineId:"v3",files:expect.objectContaining({"OrderService.java":"class OrderService {int myCode;}"})}));
 await waitFor(()=>expect(mock).toHaveBeenCalledTimes(3));
});
it("loads repeated-failure review only on explicit request without grading or AI",async()=>{
 const mock=vi.mocked(api);
 mock.mockResolvedValueOnce({enabled:true,revision:"r1",starter:{"A.java":"class A {}"},history:[]});
 mock.mockResolvedValueOnce([{engine:"MYSQL",caseId:"insufficientSecondItemRollsBackFirstDeduction",distinctFailedSources:2,lastFailure:"2026-12-12T10:00:00"}]);
 render(<CommerceEvolution/>);
 const button=await screen.findByRole("button",{name:"복습 추천 조회"});
 expect(mock).toHaveBeenCalledTimes(1);
 fireEvent.click(button);
 expect(await screen.findByText("MYSQL · 재고 차감 롤백")).toBeInTheDocument();
 expect(screen.getByRole("link",{name:/복습 →/})).toHaveAttribute("href","#/spring/transaction");
 expect(mock).toHaveBeenCalledWith("/commerce-evolution/reviews");
 expect(mock).toHaveBeenCalledTimes(2);
});

it("selects the V4 revision as V5 baseline and submits only on request",async()=>{
 const mock=vi.mocked(api);
 const previous={id:"v4",stage:4,revision:"r4",engine:"MYSQL",status:"PASS",passed:26,total:26,sourceHash:"a".repeat(64),baselineId:"v3",createdAt:"2026-12-12"};
 mock.mockResolvedValueOnce({enabled:true,revision:"r1",stage4Revision:"r4",stage5Revision:"r5",starter:{"A.java":"class A {}"},history:[previous]});
 mock.mockResolvedValueOnce({id:"v5",sourceHash:"b".repeat(64),result:{status:"PASS",passed:34,total:34,cases:[]}});
 mock.mockResolvedValueOnce([previous]);
 render(<CommerceEvolution/>);
 fireEvent.change(await screen.findByLabelText("연속 프로젝트 단계"),{target:{value:"5"}});
 expect(screen.getByRole("button",{name:"전체 계약 제출"})).toBeDisabled();
 fireEvent.change(screen.getByLabelText("이전 단계 기준 제출"),{target:{value:"v4"}});
 expect(mock).toHaveBeenCalledTimes(1);
 fireEvent.click(screen.getByRole("button",{name:"전체 계약 제출"}));
 await screen.findByText("PASS · 34/34");
 expect(mock).toHaveBeenCalledWith("/commerce-evolution/run","POST",expect.objectContaining({stage:5,revision:"r5",baselineId:"v4"}));
 await waitFor(()=>expect(mock).toHaveBeenCalledTimes(3));
});

it("opens a related visual lesson from a failed actual contract without an extra server call",async()=>{
 const mock=vi.mocked(api);
 mock.mockResolvedValueOnce({enabled:true,revision:"r1",starter:{"A.java":"class A {}"},history:[]});
 mock.mockResolvedValueOnce({id:"attempt",sourceHash:"a".repeat(64),result:{status:"FAIL",passed:4,total:5,cases:[{id:"activeProductsAreSortedAndPageIsStable",status:"FAIL"}]}});
 mock.mockResolvedValueOnce([]);
 render(<CommerceEvolution/>);
 fireEvent.click(await screen.findByRole("button",{name:"전체 계약 제출"}));
 fireEvent.click(await screen.findByRole("button",{name:"실패 점검 안내"}));
 fireEvent.click(screen.getByText("관련 개념 시각화 · 조회 · 필터와 정렬, 페이징 순서"));
 expect(screen.getByText(/선택한 실제 계약 상태: FAIL/)).toBeInTheDocument();
 fireEvent.click(screen.getByRole("button",{name:"다음 동작"}));
 expect(screen.getByText("단계 2/3")).toBeInTheDocument();
 expect(await screen.findByLabelText("Java 소스 편집기")).toHaveValue("class A {}");
 await waitFor(()=>expect(mock).toHaveBeenCalledTimes(3));
});
