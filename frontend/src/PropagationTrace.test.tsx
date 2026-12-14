import {expect,it} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {PropagationTrace} from "./PropagationTrace";

it("separates the catch observation from the transaction outcome on all three paths",()=>{
  render(<PropagationTrace/>);
  for(const [mode,guess,result] of [
    ["REQUIRED","B 4 · rollbackOnly true","5 / 5"],
    ["REQUIRES_NEW","B 5 · rollbackOnly false","4 / 5"],
    ["SELF","B 4 · rollbackOnly false","4 / 4"]
  ]){
    fireEvent.change(screen.getByLabelText("호출 경로"),{target:{value:mode}});
    expect(screen.queryByText(result)).toBeNull();
    expect(screen.queryByRole("link")).toBeNull();
    fireEvent.click(screen.getByText("B 5 · rollbackOnly true"));
    expect(screen.getByRole("status")).toHaveTextContent("예측 불일치");
    fireEvent.click(screen.getByText(guess));
    expect(screen.getByRole("status")).toHaveTextContent("예측 일치");
    fireEvent.click(screen.getByText(result));
    expect(screen.getByText("예측 일치 · 최종 A / B = "+result)).toBeVisible();
    expect(!!screen.queryByText(/UnexpectedRollbackException/)).toBe(mode==="REQUIRED");
    expect(screen.getByRole("link",{name:/두 상품/})).toHaveAttribute("href","#/spring-project/bundle-reservation/H2");
    expect(screen.getByRole("link",{name:/인출 시험/})).toHaveAttribute("href","#/retention/s-transaction");
  }
  fireEvent.click(screen.getByText("전파 실험 초기화"));
  expect(screen.queryByRole("status")).toBeNull();
});
