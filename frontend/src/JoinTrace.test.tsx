import {it,expect} from "vitest";
import {render,screen,fireEvent,within} from "@testing-library/react";
import {JoinTrace} from "./JoinTrace";

it("distinguishes a missing SQL row from zero and separates correct predictions from correct queries",()=>{
 render(<><JoinTrace exercise="aggregate"/><textarea id="mysql-sql" defaultValue="kept"/></>);
 for(const [i,[pending,absent]] of [["행 없음","행 없음"],["행 없음","0건"],["1건","1건"],["0건","0건"]].entries()){
  const check=screen.getByText("조회 기록과 대조");
  const fields=screen.getAllByRole("combobox");
  expect(fields[0]).toHaveValue("");
  expect(screen.queryByRole("table")).toBeNull();
  fireEvent.change(fields[0],{target:{value:pending}});
  expect(check).toBeDisabled();
  fireEvent.change(fields[1],{target:{value:absent}});
  fireEvent.click(check);
  expect(screen.getByRole("status")).toHaveTextContent("예측 일치 2/2 · 요구사항 "+(i===3?"충족":"미충족"));
  const rows=screen.getAllByRole("row");
  expect(within(rows[2]).getAllByRole("cell")[1]).toHaveTextContent(pending);
  expect(within(rows[3]).getAllByRole("cell")[1]).toHaveTextContent(absent);
  if(i<3)fireEvent.click(screen.getByText("다음 수정안 예측"));
 }
 fireEvent.click(screen.getByText("상품별 주문 수 직접 집계하기"));
 expect(screen.getByRole("textbox")).toHaveFocus();
 expect(screen.getByRole("textbox")).toHaveValue("kept");
 expect(screen.getAllByRole("link").map(a=>a.getAttribute("href"))).toEqual(["#/retention/m-join","#/retention/m-aggregate"]);
 fireEvent.click(screen.getByText("WHERE로 결제 필터"));
 expect(screen.queryByRole("status")).toBeNull();
});
