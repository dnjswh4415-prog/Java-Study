import {it,expect} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {RenameDiagnosis} from "./RenameDiagnosis";

it("separates a correct prediction from a successful fix and resets evidence",()=>{
  render(<RenameDiagnosis/>);
  for(const [label,prediction,expected] of [
    ["변경한 뒤 저장소에서 flush 호출","Pen","예측 일치 · 변경 미반영"],
    ["호출자가 트랜잭션 메서드를 직접 호출","Pen","예측 불일치 · 저장 성공"],
    ["같은 객체에서 트랜잭션 메서드 호출","Book","예측 불일치 · 변경 미반영"]
  ]){
    fireEvent.click(screen.getByText(label));
    expect(screen.queryByRole("status")).toBeNull();
    const button=screen.getByText("실험 기록과 비교");
    expect(button).toBeDisabled();
    fireEvent.change(screen.getByLabelText("JDBC 재조회 예측"),{target:{value:prediction}});
    fireEvent.click(button);
    expect(screen.getByRole("status")).toHaveTextContent(expected);
  }
});
