import {fireEvent,render,screen} from "@testing-library/react";
import {expect,it} from "vitest";
import {HttpJourney} from "./HttpJourney";

it.each([
  [2,201,3,1,["컨트롤러","서비스","상품 조회","중복 조회","재고 확인","예약 저장"]],
  [0,400,5,0,["예외 처리"]],
  [6,409,5,0,["컨트롤러","서비스","상품 조회","중복 조회","재고 확인","예외 처리"]]
] as const)("shows only observed calls and post-request state for quantity %i",(q,status,stock,rows,branch)=>{
  render(<HttpJourney/>);
  fireEvent.click(screen.getByText(q+"개 요청"));
  expect(screen.queryByText(/실제 [0-9]+/)).toBeNull();
  expect(screen.queryByText("다음 단계 →")).toBeNull();
  fireEvent.click(screen.getByText("201 생성 성공"));
  const order=["요청","입력 검사",...branch,"응답"];
  order.forEach((step,i)=>{
    expect(screen.getByText((i+1)+" "+step)).toHaveAttribute("aria-current","step");
    if(i<order.length-1)fireEvent.click(screen.getByText("다음 단계 →"));
  });
  expect(screen.getByText(new RegExp("실제 "+status))).toBeVisible();
  expect(screen.getByText("재고 5 → "+stock+"개 · 예약 0 → "+rows+"건")).toBeVisible();
  expect(screen.getByText("예약 API 직접 구현 →")).toHaveAttribute("href","#/spring-project/reservation-api/H2");
  fireEvent.click(screen.getByText("이전 단계"));
  expect(screen.queryByText(/실제 [0-9]+/)).toBeNull();
  fireEvent.click(screen.getByText("처음부터"));
  expect(screen.getByText("201 생성 성공")).toBeEnabled();
});
it("resets the previous prediction on switching cases",()=>{
  render(<HttpJourney/>);
  fireEvent.click(screen.getByText("400 잘못된 요청"));
  fireEvent.click(screen.getByText("다음 단계 →"));
  fireEvent.click(screen.getByText("2개 요청"));
  expect(screen.getByText("2 입력 검사")).toHaveAttribute("aria-current","step");
  fireEvent.click(screen.getByText("0개 요청"));
  expect(screen.queryByText("이전 단계")).toBeNull();
  expect(screen.getByText(/수량 0개로/)).toBeVisible();
});
