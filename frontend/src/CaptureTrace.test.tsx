import {expect,it} from "vitest";
import {render,screen,fireEvent,within} from "@testing-library/react";
import {JavaDepth} from "./JavaDepth";

it("requires diagnosis before observing predicate results and resets the follow-up",()=>{
  render(<JavaDepth lessonId="advanced-functional" sourceUrl="#"/>);
  const lab=within(screen.getByRole("region",{name:"람다 캡처 실험"}));
  const click=(name:string)=>fireEvent.click(lab.getByRole("button",{name}));
  expect(lab.queryByText(/compiler.err/)).toBeNull();
  click("fixed만 변경");
  expect(lab.getByText(/compiler.err/)).toBeVisible();
  expect(lab.queryByText("true, false")).toBeNull();
  click("컴파일 오류");
  click("false, false");
  expect(lab.getByText(/예측 불일치 · 실제 결과 true, false/)).toBeVisible();
  click("true, false");
  click("fixed");
  expect(lab.getByRole("link")).toHaveAttribute("href","#/retention/advanced-functional");
  click("람다 실험 초기화");
  expect(lab.queryByRole("link")).toBeNull();
});
