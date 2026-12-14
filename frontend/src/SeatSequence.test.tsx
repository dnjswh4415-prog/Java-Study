import {expect,it} from "vitest";
import {fireEvent,render,screen} from "@testing-library/react";
import {SeatSequence} from "./SeatSequence";

it("asks for each resulting balance before showing the fixed H2 observation",()=>{
  render(<SeatSequence/>);
  const next=screen.getByText("다음 좌석 요청");
  for(const [i,result] of ["201","201","409 KEY_CONFLICT","409 STOCK_CONFLICT","204","204","409 CANCELLED_KEY"].entries()){
    expect(screen.queryByRole("status")).toBeNull();
    expect(next).toBeDisabled();
    fireEvent.click(screen.getByText("5석"));
    expect(screen.getByRole("status")).toHaveTextContent("예측 불일치");
    fireEvent.click(screen.getByText(i<4?"1석":"3석"));
    expect(screen.getByRole("status")).toHaveTextContent("예측 일치 · HTTP "+result);
    if(i<6)fireEvent.click(next);
  }
  expect(next).toBeDisabled();
  expect(screen.getByText(/새 키로 한 자리/)).toBeVisible();
  fireEvent.click(screen.getByText("좌석 복습 초기화"));
  expect(screen.queryByRole("status")).toBeNull();
  expect(screen.getByText(/요청 1\/7/)).toBeVisible();
});
