import {it,expect,vi} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import type {Task,Result} from "./api";
import {changedBlock,recordSample,SampleRepair} from "./SampleRepair";

const sample={input:"a",fixture:"",expected:"a"};
const task:Task={id:1,language:"JAVA",revision:"v1",samples:[sample,sample],lessonId:"a",title:"A",description:"",starter:"",hints:[],totalTests:8};
const pass:Result={taskId:1,id:null,saved:false,totalTests:2,passedTests:2,correct:true,sampleOutputs:["a","a"],feedback:"private",coachEvidence:"secret"};
const fail={...pass,passedTests:0,correct:false,sampleOutputs:["b"],
 sampleDifference:{sample:1,line:1,column:1,expectedCodePoint:97,actualCodePoint:98}};
it("does not infer a repair on a previously unexecuted example",()=>{
 const first=recordSample(null,task,"before",fail);
 const second=recordSample(first,task,"after",pass);
 const clear=vi.fn();
 const view=render(<SampleRepair history={second} clear={clear}/>);
 expect(screen.getByText("수정 후 통과")).toBeVisible();
 expect(screen.getByText("이번에 처음 확인")).toBeVisible();
 expect(screen.getByText("예제 1의 출력 변화")).toBeVisible();
 expect(JSON.stringify(second)).not.toMatch(/private|secret/);
 fireEvent.click(screen.getByText("비교 기록 지우기"));
 expect(clear).toHaveBeenCalledOnce();
 const third=recordSample(second,task,"error",{...fail,sampleDifference:null,sampleOutputs:[],sampleDiagnostic:"Main.java:1: error: incompatible types"});
 view.rerender(<SampleRepair history={third} clear={clear}/>);
 expect(screen.getByText("컴파일 오류 추정")).toBeVisible();
 expect(screen.getByText("다시 실패")).toBeVisible();
 expect(screen.getByText("이번 결과 미확인")).toBeVisible();
 expect(JSON.stringify(third)).not.toContain("before");
});
it("discards submissions, unverified output and other tasks",()=>{
 const history=recordSample(null,task,"a",pass);
 for(const r of [{...pass,saved:true},{...pass,taskId:2},{...fail,sampleDifference:null},{...fail,passedTests:1},{...pass,sampleOutputs:[]}]){
  expect(recordSample(history,task,"b",r)).toBeNull();
 }
 expect(recordSample(history,{...task,language:"H2"},"b",pass)).toBeNull();
 expect(recordSample(history,{...task,revision:"v2"},"b",pass)?.previous).toBeUndefined();
});
it("isolates insertions and removals and does not invent changes for CRLF",()=>{
 expect(changedBlock("a\r\nb","a\nb")).toBeNull();
 expect(changedBlock("a\nb","a\nx\nb")).toEqual({before:"",after:"2  x"});
 expect(changedBlock("a\nx\nb","a\nb")).toEqual({before:"2  x",after:""});
});

it("does not credit a code change on an identical rerun",()=>{
 const initial=recordSample(null,task,"same",fail);
 render(<SampleRepair history={recordSample(initial,task,"same",pass)} clear={vi.fn()}/>);
 expect(screen.getByText("재실행 통과")).toBeVisible();
 expect(screen.queryByText("수정 후 통과")).toBeNull();
});
