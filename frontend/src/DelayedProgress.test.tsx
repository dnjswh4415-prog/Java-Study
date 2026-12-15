import {expect,it,vi} from "vitest";
import {fireEvent,render,screen} from "@testing-library/react";
import {DelayedProgress,type Followup} from "./DelayedProgress";

const baseline={passed:6,total:6,assistance:"NO_AI_REPORTED",createdAt:"2026-09-01"};
const row:Followup={id:"one",baselineId:"stock",delayDays:7,dueAt:null,state:"SUBMITTED",baseline,
  firstAttempt:{passed:2,total:5,assistance:"AI_REPORTED",createdAt:"2026-09-09"},question:null};

it("matches only submitted pairs by period without counting missing or future work as failure",()=>{
  render(<DelayedProgress rows={[row,{...row,baselineId:"sum",id:"two",baseline:null,state:"BASELINE_REQUIRED",firstAttempt:null},
    {...row,id:"three",delayDays:30,state:"WAITING",firstAttempt:null,dueAt:"2026-10-01T10:11:12"}]} busy={false} open={vi.fn()}/>);
  expect(screen.getByText("7일 후 공개 · 비교 가능 1/2개")).toBeVisible();
  expect(screen.getByText("첫 시도 전체 통과 · 기초 1개 → 응용 0개")).toBeVisible();
  expect(screen.getByText("아직 비교할 첫 제출 쌍이 없습니다.")).toBeVisible();
  expect(screen.getByText("2026-09-09 · AI 도움 받음")).toBeVisible();
  expect(screen.getByText("2026-09-01 · AI 도움 없음")).toBeVisible();
  expect(screen.getByText("공개 2026-10-01 10:11")).toBeVisible();
  expect(screen.getAllByRole("progressbar")).toHaveLength(2);
});

it("opens only available forms and keeps pending answers private",()=>{
  const open=vi.fn();
  const pending={...row,state:"WAITING",firstAttempt:null,question:{title:"hidden",description:"secret",sampleInput:"",sampleOutput:"",total:5}};
  const active={...pending,id:"active",delayDays:30,state:"AVAILABLE",question:{...pending.question,title:"new"}};
  const rows=[active,pending];
  const {rerender}=render(<DelayedProgress rows={rows} busy open={open}/>);
  expect(screen.getByRole("button")).toBeDisabled();
  expect(screen.queryByText(/hidden|secret/)).toBeNull();
  rerender(<DelayedProgress rows={rows} busy={false} open={open}/>);
  fireEvent.click(screen.getByRole("button"));
  expect(open).toHaveBeenCalledWith("active");
  expect(rows[0]).toBe(active);
});
