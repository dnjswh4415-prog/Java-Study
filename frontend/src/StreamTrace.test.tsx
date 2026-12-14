import {expect,it} from "vitest";
import {fireEvent,render,screen} from "@testing-library/react";
import {StreamTrace} from "./StreamTrace";
import {JavaDepth} from "./JavaDepth";

const click=(name:string)=>fireEvent.click(screen.getByRole("button",{name}));
const choose=(value:string)=>fireEvent.change(screen.getByLabelText("실행 방식"),{target:{value}});
it.each([
  ["first", [26,27,6,6,11,29], "20"],
  ["all", [26,27,6,6,11,6,6,11,6,31], "[20, 40]"],
  ["loop", [17,6,6,11,20], "20"]
] as const)("replays %s at the logging sites", (mode,lines,result)=>{
  const {container}=render(<StreamTrace/>);
  choose(mode);
  lines.forEach((line,i)=>{
    if(i) click("다음 Stream 기록");
    expect(container.querySelector(".trace-line-no")).toHaveTextContent(String(line));
  });
  expect(screen.getByText("최종 출력 "+result)).toBeVisible();
  expect(screen.getByText("다음 Stream 기록")).toBeDisabled();
  click("이전 Stream 기록");
  expect(screen.queryByText("최종 출력 "+result)).toBeNull();
  click("Stream 초기화");
  expect(screen.getByText("이전 Stream 기록")).toBeDisabled();
});
it("checks predictions and clears feedback when switching modes in the textbook",()=>{
  render(<JavaDepth lessonId="advanced-stream" sourceUrl="#"/>);
  click("map");
  expect(screen.getByRole("status")).toHaveTextContent("다시");
  click("terminal");
  expect(screen.getByRole("status")).toHaveTextContent("일치");
  choose("loop");
  expect(screen.queryByRole("status")).toBeNull();
  click("filter");
  expect(screen.getByRole("status")).toHaveTextContent("일치");
});
