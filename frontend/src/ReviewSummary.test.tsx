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
