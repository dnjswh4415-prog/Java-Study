import {it,expect} from "vitest";
import {render,screen,fireEvent,within} from "@testing-library/react";
import {JavaDepth} from "./JavaDepth";

it("compares a stale write with atomic increment without exposing future output",()=>{
  render(<JavaDepth lessonId="advanced-concurrency" sourceUrl="#"/>);
  const next=()=>fireEvent.click(screen.getByText("다음 동시성 기록"));
  const split=within(screen.getByLabelText("split"));
  const atomic=within(screen.getByLabelText("atomic"));
  expect(split.getByText(/B의 old 읽기 전/)).toBeVisible();
  next(); next();
  expect(atomic.queryByText("공유 값 2")).toBeNull();
  fireEvent.click(screen.getByText("2, 2"));
  expect(screen.getByRole("status")).toHaveTextContent("다시");
  fireEvent.click(screen.getByText("1, 2"));
  expect(screen.getByRole("status")).toHaveTextContent("일치");
  next();
  expect(split.getByText("공유 값 1")).toBeVisible();
  expect(atomic.getByText("공유 값 2")).toBeVisible();
  next();
  expect(screen.getByText("다음 동시성 기록")).toBeDisabled();
  fireEvent.click(screen.getByText("동시성 초기화"));
  expect(screen.queryByRole("status")).toBeNull();
  expect(screen.getByText("이전 동시성 기록")).toBeDisabled();
});
