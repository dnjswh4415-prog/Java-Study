import {expect,it} from "vitest";
import {fireEvent,render,screen} from "@testing-library/react";
import {OrderKeyTrace} from "./OrderKeyTrace";

const choose=(name:string)=>fireEvent.click(screen.getByRole("button",{name}));
it("separates prediction, a failed repair, observed ID results and transfer",()=>{
  render(<OrderKeyTrace/>);
  expect(screen.queryByText("219")).toBeNull();
  choose("3");
  expect(screen.getByRole("status")).toHaveTextContent("예측 불일치");
  expect(screen.getByRole("status")).toHaveTextContent("219");
  choose("참조에 final 추가");
  expect(screen.getByText(/참조의 재대입/)).toBeVisible();
  expect(screen.queryByText("↓ 결제 후")).toBeNull();
  choose("주문 ID로 조회");
  expect(screen.getAllByText("7")).toHaveLength(2);
  choose("주문 번호만");
  expect(screen.queryByRole("link")).toBeNull();
  choose("상점과 주문 번호의 쌍");
  expect(screen.getAllByRole("link").map(a=>a.getAttribute("href"))).toEqual(
    ["#/retention/deep-equality","#/retention/advanced-hashmap"]);
  choose("null");
  expect(screen.getByRole("status")).toHaveTextContent("예측 일치");
  expect(screen.queryByRole("link")).toBeNull();
  choose("주문 조회 실험 초기화");
  expect(screen.queryByRole("status")).toBeNull();
});
