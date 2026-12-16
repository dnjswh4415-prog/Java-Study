import {act, fireEvent, render, screen, within} from "@testing-library/react";
import {afterEach, expect, it, vi} from "vitest";
import {TraceLibrary} from "./TraceLibrary";
import {TraceSession} from "./TraceSession";

afterEach(()=>vi.useRealTimers());

it("keeps the scenario and prediction in this app only, without resuming timers",()=>{
  vi.useFakeTimers();
  const library=()=><TraceSession.Provider value={new Map()}><TraceLibrary/></TraceSession.Provider>;
  const first=render(library());
  fireEvent.change(screen.getByLabelText("실행 예제"),{target:{value:"super"}});
  for(let i=0;i<3;i++)fireEvent.click(screen.getByText("다음 실행 위치"));
  const prediction=screen.getByLabelText("다음 실행 위치 예측") as HTMLSelectElement;
  const answer=prediction.options[1].value;
  fireEvent.change(prediction,{target:{value:answer}});
  fireEvent.click(screen.getByText("자동 재생"));
  fireEvent.click(screen.getByText("생성자와 참조"));
  expect(document.activeElement?.id).toBe("trace-memory");
  act(()=>vi.advanceTimersByTime(4000));
  fireEvent.click(screen.getByText("메서드 호출"));
  expect(screen.getByLabelText("실행 예제")).toHaveValue("super");
  expect(screen.getByLabelText("실행 흐름 진행")).toHaveAttribute("value","3");
  expect(screen.getByLabelText("다음 실행 위치 예측")).toHaveValue(answer);
  expect(screen.getByText("자동 재생")).toBeEnabled();
  first.unmount();
  render(library());
  expect(screen.getByLabelText("실행 흐름 진행")).toHaveAttribute("value","0");
});

it("stops playback on return to the full index and preserves the selected chapter",()=>{
  vi.useFakeTimers();
  render(<TraceSession.Provider value={new Map()}><TraceLibrary/></TraceSession.Provider>);
  fireEvent.click(screen.getByText("전체 보기"));
  const first=within(screen.getByRole("group",{name:"메서드 호출"}));
  fireEvent.click(first.getByText("자동 재생"));
  fireEvent.click(first.getByLabelText("메서드 호출에서 목차로"));
  act(()=>vi.advanceTimersByTime(4000));
  expect(screen.getByLabelText("실행 흐름 진행")).toHaveAttribute("value","0");
  fireEvent.click(screen.getByLabelText("동시성에서 목차로"));
  fireEvent.click(screen.getByText("선택한 실습만 보기"));
  expect(screen.getByRole("button",{name:"다음 동시성 기록"})).toBeEnabled();
  expect(screen.queryByLabelText("실행 흐름 진행")).toBeNull();
});
