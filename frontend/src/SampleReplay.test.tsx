import {it,expect} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {SampleReplay} from "./SampleReplay";

it("uses only reported source positions and never executes printed markup",()=>{
  const samples=["A","B"].map(input=>({input,expected:"ok",fixture:""}));
  const {container}=render(<SampleReplay samples={samples} source={"first\nsecond"}
    outputs={["@step 2 n=1\r\n@step 999 <img src=x>\nend",""]}/>);
  expect(screen.getByText("second")).toBeVisible();
  expect(screen.getByText("n=1")).toBeVisible();
  fireEvent.click(screen.getByText("다음 출력"));
  expect(screen.getByText(/범위를 벗어났습니다/)).toBeVisible();
  expect(container.querySelector("img")).toBeNull();
  expect(container.querySelector("[aria-current]")).toBeNull();
  fireEvent.click(screen.getByText("다음 출력"));
  expect(screen.getByText("end")).toBeVisible();
  fireEvent.change(screen.getByLabelText("실행한 예제"),{target:{value:"1"}});
  expect(screen.getByText("빈 출력")).toBeVisible();
  expect(screen.getByText("이전 출력")).toBeDisabled();
  expect(screen.getByText("다음 출력")).toBeDisabled();
});
