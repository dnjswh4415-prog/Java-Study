import bundle from "../../src/main/resources/spring-project/bundle-reservation.json";
import {afterEach,expect,it,vi} from "vitest";
import {fireEvent,render,screen} from "@testing-library/react";
import {SpringProject} from "./SpringProject";
import challenge from "../../src/main/resources/spring-project/seat-cancellation.json";

afterEach(()=>{vi.unstubAllGlobals();localStorage.clear()});
it("refreshes only this task and identifies progressive code before restoration",async()=>{
  const row={id:"attempt",challengeId:challenge.id,revision:challenge.revision,passed:7,total:10,
    engine:"MYSQL",createdAt:"2026-12-12T10:00:02",trainingContext:"PROGRESSIVE"};
  const files=Object.fromEntries(challenge.files.map(f=>[f.name,"previous"]));
  const fetcher=vi.fn(async(url:string)=>{
    if(url.endsWith("/history?challengeId=seat-cancellation"))return Response.json([row]);
    if(url.endsWith("/history/attempt"))return Response.json({...row,files});
    if(url.endsWith("/run"))return Response.json({...row,status:"FAIL",feedback:"확인",cases:[],saved:true});
    if(url.endsWith("/coach/status"))return Response.json({enabled:false});
    return Response.json({enabled:true,challenge,history:[]});
  });
  vi.stubGlobal("fetch",fetcher);
  render(<SpringProject challengeId={challenge.id}/>);
  const editor=await screen.findByRole("textbox",{name:"ReservationController.java 코드"});
  expect(screen.queryByLabelText("좌석 취소 참조 구현 복습")).toBeNull();
  expect(screen.getByText(/quantity.*1~1000/)).toBeVisible();
  fireEvent.click(screen.getByText("전체 계약 제출 (10)"));
  expect(await screen.findByText(/MYSQL · 연속 프로젝트 · 7\/10/)).toBeVisible();
  expect(screen.getByLabelText("좌석 취소 참조 구현 복습")).toBeVisible();
  fireEvent.click(screen.getByText("제출 코드 선택"));
  expect(await screen.findByText(/MYSQL · 연속 프로젝트 제출 코드/)).toBeVisible();
  expect(editor).toHaveValue(challenge.files[0].code);
  fireEvent.change(editor,{target:{value:"edited"}});
  expect(screen.queryByLabelText("좌석 취소 참조 구현 복습")).toBeNull();
});

it("opens the failing source line in an independent exam and removes stale locations on editing",async()=>{
  const location={file:"ReservationService.java",line:3,column:19};
  vi.stubGlobal("fetch",vi.fn(async(url:string)=>Response.json(
    url.endsWith("/run")?{status:"BUILD_ERROR",saved:false,total:0,feedback:"컴파일 실패",location}:
    {enabled:true,challenge,history:[]}
  )));
  render(<SpringProject challengeId={challenge.id}/>);
  fireEvent.click(await screen.findByText(location.file));
  const service=screen.getByLabelText(location.file+" 코드");
  fireEvent.change(service,{target:{value:"package com.example.reservation;\nclass ReservationService {\n    int missing = ;\n}"}});
  fireEvent.click(screen.getByText("ReservationController.java"));
  fireEvent.click(screen.getByText("전체 계약 제출 (10)"));
  fireEvent.click(await screen.findByText("ReservationService.java 3행 19열로 이동"));
  const target=screen.getByLabelText(location.file+" 코드") as HTMLTextAreaElement;
  expect(target).toHaveFocus();
  expect(target.value.slice(target.selectionStart,target.selectionEnd)).toBe("    int missing = ;");
  expect(screen.queryByText(/공개 계약 실행/)).toBeNull();
  expect(screen.queryByLabelText("좌석 취소 참조 구현 복습")).toBeNull();
  fireEvent.change(target,{target:{value:"fixed"}});
  expect(screen.queryByText(/19열로 이동/)).toBeNull();
  fireEvent.click(screen.getByText("전체 계약 제출 (10)"));
  await screen.findByText("컴파일 실패");
  expect(screen.queryByText(/19열로 이동/)).toBeNull();
});

it("submits the two-product task independently and does not show seat-specific results",async()=>{
  const calls:unknown[]=[];
  vi.stubGlobal("fetch",vi.fn(async(url:string,init?:RequestInit)=>{
    if(init?.method==="POST"){
      calls.push(JSON.parse(String(init.body)));
      return Response.json({id:"bundle",status:"FAIL",saved:true,passed:5,total:12,feedback:"제출 확인",cases:[]});
    }
    return Response.json(url.includes("/history?")?[]:{enabled:true,challenge:bundle,history:[]});
  }));
  render(<SpringProject challengeId={bundle.id} initialEngine="MYSQL"/>);
  const submit=await screen.findByText("전체 계약 제출 (12)");
  expect(calls).toHaveLength(0);
  expect(screen.queryByText("단계별 힌트")).toBeNull();
  expect(screen.queryByText(/공개 계약 실행/)).toBeNull();
  fireEvent.click(submit);
  await screen.findByText("제출 확인");
  expect(calls).toEqual([expect.objectContaining({challengeId:bundle.id,revision:bundle.revision,mode:"FULL",engine:"MYSQL"})]);
  expect(screen.queryByLabelText("좌석 취소 참조 구현 복습")).toBeNull();
  expect(screen.queryByText(/저장된 제출 AI 검토/)).toBeNull();
});
