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
