import {it,expect} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {ReservationTrace} from "./ReservationTrace";

it.each([["rollback",5],["commit",3]] as const)("distinguishes flush and %s", (mode,quantity)=>{
  render(<ReservationTrace/>);
  const select=screen.getByLabelText("감사 기록 대역");
  fireEvent.change(select,{target:{value:mode}});
  const next=()=>fireEvent.click(screen.getByText("다음 예약 단계"));
  next();
  expect(screen.getByText(/관리 객체 수량 3 · JDBC 수량 5/)).toBeVisible();
  next();
  expect(screen.getByText(/관리 객체 수량 3 · JDBC 수량 3/)).toBeVisible();
  fireEvent.click(screen.getByText(quantity+"개"));
  expect(screen.getByRole("status")).toHaveTextContent("일치");
  next();
  expect(screen.getByText(/트랜잭션 없음 · 관리 객체/)).toHaveTextContent("JDBC 수량 "+quantity);
  expect(screen.getByText("다음 예약 단계")).toBeDisabled();
  fireEvent.change(select,{target:{value:mode==="commit"?"rollback":"commit"}});
  expect(screen.getByText("이전 예약 단계")).toBeDisabled();
  expect(screen.queryByRole("status")).toBeNull();
});
