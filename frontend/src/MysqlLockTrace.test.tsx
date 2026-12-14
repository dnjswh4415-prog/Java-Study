import {it,expect} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {MysqlLockTrace} from "./MysqlLockTrace";

it("separates consistent reads, immediate conflicts and retry after rollback",()=>{
  render(<MysqlLockTrace/>);
  const click=(text:string)=>fireEvent.click(screen.getByText(text));
  const next=()=>click("다음 잠금 단계");
  expect(screen.getByText("선택한 인덱스 PRIMARY")).toBeVisible();
  next(); next(); next();
  expect(screen.getByText("수량 5")).toBeVisible();
  click("오류 1205");
  expect(screen.getByRole("status")).toHaveTextContent("다시");
  click("오류 3572");
  expect(screen.getByRole("status")).toHaveTextContent("일치");
  next();
  expect(screen.getByText("오류 번호 3572")).toBeVisible();
  next();
  expect(screen.queryByRole("status")).toBeNull();
  click("수량 5 반환");
  expect(screen.getByRole("status")).toHaveTextContent("일치");
  next();
  expect(screen.getByText("다음 잠금 단계")).toBeDisabled();
  click("잠금 관찰 초기화");
  expect(screen.queryByText(/오류 번호 3572/)).toBeNull();
});
