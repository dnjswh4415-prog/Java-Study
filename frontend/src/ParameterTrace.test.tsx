import {expect,it} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {ParameterTrace} from "./ParameterTrace";

it("shows caller and target references, then compares predictions with each recorded output",()=>{
 const {container}=render(<ParameterTrace/>);
 const next=()=>fireEvent.click(screen.getByText("다음 참조 상태"));
 for(const [call,output] of [
  ["replace(order);","2:2"],
  ["order = replace(order);","5:2"],
  ["update(order);","5:5"]
 ]){
  fireEvent.click(screen.getByText(call,{selector:"button"}));
  expect(screen.queryByText(/실제 표준 출력/)).toBeNull();
  expect(screen.getByText("5:2")).toHaveAttribute("aria-pressed","false");
  fireEvent.click(screen.getByText("5:2"));
  next();next();next();
  expect(screen.getByText("target → O1")).toBeVisible();
  expect(screen.getByText("order → O1")).toBeVisible();
  expect(container.querySelector(".trace-waiting")).toHaveTextContent(call);
  next();
  if(output!=="5:5"){
   expect(screen.getByText("target → O2")).toBeVisible();
   expect(screen.getByText("order → O1")).toBeVisible();
   next();
  }else expect(container.querySelector(".trace-field-changed")).toHaveTextContent("2 → 5");
  expect(screen.getByText("order → "+(output==="5:2"?"O2":"O1"))).toBeVisible();
  expect(screen.getByText("receipt → O1")).toBeVisible();
  expect(screen.queryByText(/target →/)).toBeNull();
  next();
  expect(screen.getByText("실제 표준 출력 · "+output)).toBeVisible();
  expect(screen.getByRole("status")).toHaveTextContent(output==="5:2"?"두 수량 조건을 모두 충족":"예측 5:2와 다릅니다");
  expect(screen.getByRole("link")).toHaveAttribute("href","#/retention/deep-references");
 }
});
