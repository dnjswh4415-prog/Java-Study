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

it("jumps to the first mismatching sample and line, making invisible characters explicit",()=>{
  const samples=["one","two"].map(input=>({input,expected:"a\nb c",fixture:""}));
  render(<SampleReplay source="" samples={samples} outputs={["a\nb c","a\r\nb\tc"]}
    difference={{sample:2,line:2,column:2,expectedCodePoint:32,actualCodePoint:9}}/>);
  expect(screen.queryByRole("status")).toBeNull();
  fireEvent.click(screen.getByText("예제 2 첫 차이로 이동"));
  expect(screen.getByLabelText("실행한 예제")).toHaveValue("1");
  expect(screen.getByRole("status")).toHaveTextContent("2행 2열");
  expect(screen.getByRole("status")).toHaveTextContent("공백 (U+0020)");
  expect(screen.getByRole("status")).toHaveTextContent("탭 (U+0009)");
  fireEvent.click(screen.getByText("이전 출력"));
  expect(screen.queryByRole("status")).toBeNull();
});
it("distinguishes missing output from extra debug text",()=>{
  const input={source:"",samples:[{input:"",expected:"x",fixture:""}],outputs:[""]};
  const diff={sample:1,line:1,column:1,expectedCodePoint:120,actualCodePoint:null};
  const {rerender}=render(<SampleReplay {...input} difference={diff}/>);
  expect(screen.getByRole("status")).toHaveTextContent("출력이 먼저 끝났습니다");
  rerender(<SampleReplay {...input} samples={[{input:"",expected:"",fixture:""}]} outputs={["x"]}
    difference={{...diff,expectedCodePoint:null,actualCodePoint:120}}/>);
  expect(screen.getByRole("status")).toHaveTextContent("예상보다 더 출력했습니다");
});
