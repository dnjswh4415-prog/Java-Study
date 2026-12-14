import {it,expect} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {IndexPlanTrace} from "./IndexPlanTrace";

it("separates EXPLAIN from returned IDs even when two different plans choose the same key",()=>{
  render(<IndexPlanTrace/>);
  for(const [name,type] of [["분류만","ref"],["분류와 수량","range"],["수량만","index"],["인덱스 제외","ALL"]]){
    fireEvent.click(screen.getByText(name));
    expect(screen.queryByRole("status")).toBeNull();
    expect(screen.queryByText(/반환 id/)).toBeNull();
    expect(screen.queryByRole("link")).toBeNull();
    fireEvent.click(screen.getByText(new RegExp("^"+type+" ·")));
    expect(screen.getByRole("status")).toHaveTextContent("예측 일치 · type = "+type);
    if(type==="range"){
      fireEvent.click(screen.getByText(/^index ·/));
      expect(screen.getByRole("status")).toHaveTextContent("CI 관찰과 일치 · 로컬 기록 · type = range");
      expect(screen.getByText(/CI에서는 type = index/)).toBeVisible();
    }
    expect(screen.getByText(/선택 key/)).toHaveTextContent(type==="ALL"?"NULL":"idx_category_quantity");
    expect(screen.queryByText(/반환 id/)).toBeNull();
    fireEvent.click(screen.getByText("별도로 실행한 SELECT 결과 보기"));
    expect(screen.getByText(/반환 id = 1, 2/)).toBeVisible();
    expect(screen.getByRole("link")).toHaveAttribute("href","#/retention/m-index");
  }
});
