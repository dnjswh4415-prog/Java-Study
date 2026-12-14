import {expect,it,vi,afterEach} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {RetentionLab} from "./RetentionLab";

afterEach(()=>vi.unstubAllGlobals());
it("identifies manual, automatic and unknown ratings in past exams without sending answers",async()=>{
  const common={title:"의존성",nodeId:"s-ioc",prompt:"질문",rating:"HARD",kind:"RECALL"};
  const items=[
    {...common,cardId:"a",ratingOrigin:"SELF",currentDue:"2026-12-17"},
    {...common,cardId:"b",kind:"TRANSFER",ratingOrigin:"AI_CONSERVATIVE",currentDue:"2026-12-16"},
    {...common,cardId:"c"}
  ];
  const fetcher=vi.fn(async(url:string,init?:RequestInit)=>Response.json(
    url.endsWith("/history")?[{id:"past",status:"DONE",createdAt:"2026-12-10T10:00"}]:
    url.endsWith("/past")?{id:"past",status:"DONE",items}:
    url.endsWith("/status")?{enabled:false}:{cards:[]}));
  vi.stubGlobal("fetch",fetcher);
  render(<RetentionLab/>);
  fireEvent.click(await screen.findByText(/2026-12-10T10:00/));
  expect(await screen.findByText(/개념 · 어려웠음 · 자기평가 · 다음 복습 2026-12-17/)).toBeVisible();
  expect(screen.getByText(/응용 · 어려웠음 · 로컬 AI 자동 등록 · 다음 복습 2026-12-16/)).toBeVisible();
  expect(screen.getByText(/평가 출처 미확인 · 일정 미확인/)).toBeVisible();
  expect(fetcher.mock.calls.every(([,init])=>!init?.method||init.method==="GET")).toBe(true);
});

it("uses server availability and switches modes without starting an empty exam",async()=>{
  const posted:unknown[]=[];
  const cards=["a","b"].map((id,i)=>({id,nodeId:"s-ioc",domain:"SPRING",title:"DI",kind:"RECALL",
    schedule:{due:i?"2030-01-02":"2030-01-03"},eligibleModes:i?[]:["RETRY"]}));
  vi.stubGlobal("fetch",vi.fn(async(url:string,init?:RequestInit)=>{
    if(init?.method==="POST"){
      posted.push(JSON.parse(String(init.body)));
      return Response.json({status:"DONE",items:[]});
    }
    return Response.json(url.endsWith("/history")?[]:url.endsWith("/status")?{enabled:false}:{cards});
  }));
  render(<RetentionLab initialNode="s-ioc"/>);
  const start=await screen.findByText("인출 시험 시작");
  expect(start).toBeDisabled();
  expect(screen.getByText(/다음 복습일은 2030-01-02/)).toBeVisible();
  fireEvent.click(screen.getByText("어려웠던 문항으로 전환"));
  expect(screen.getByText(/이번 시험 1개/)).toBeVisible();
  expect(posted).toHaveLength(0);
  fireEvent.click(start);
  await screen.findByText("시험 완료");
  expect(posted).toEqual([expect.objectContaining({mode:"RETRY",nodeId:"s-ioc"})]);
});
