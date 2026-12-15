import {it,expect} from "vitest";
import {render,screen,within} from "@testing-library/react";
import {CounterexampleTimeline} from "./CounterexampleTimeline";

const wallet={id:"wallet-key",input:"5 0 3\nx A 1\ny B 1\nx A 2",expected:"OK\nOK\nCONFLICT\n5 0",
 reference:"OK\nOK\nCONFLICT\n5 0",candidate:"OK\nOK\nREPLAY\n5 0",predictionCorrect:true,counterexampleFound:true};

it("keeps earlier requests for the same key even if final totals coincide",()=>{
 render(<CounterexampleTimeline {...wallet}/>);
 expect(screen.getByText("3번 요청에서 처음 달라집니다")).toBeVisible();
 const table=within(screen.getByRole("table",{name:"첫 차이와 관련 요청"}));
 expect(table.getByText("1번 x A 1")).toBeVisible();
 expect(table.queryByText("2번 y B 1")).toBeNull();
 expect(table.getByText("REPLAY")).toBeVisible();
 expect(screen.getByText(/최종 집계가 같아도/)).toBeVisible();
});
it("maps job IDs independently of worker, command and whitespace",()=>{
 render(<CounterexampleTimeline {...wallet} id="job-state"
  input={" 3\tCLAIM j a\r\nCOMPLETE j a CLAIM j b"} expected="OK" predictionCorrect={false}
  reference={"OK\nOK\nCONFLICT\n0 1"} candidate={"OK\nOK\nOK\n1 1"}/>);
 const table=within(screen.getByRole("table",{name:"첫 차이와 관련 요청"}));
 expect(table.getByText("2번 COMPLETE j a")).toBeVisible();
 expect(table.getByText("3번 CLAIM j b")).toBeVisible();
 expect(screen.getByText(/마지막 집계까지/)).toBeVisible();
 expect(screen.getByText(/집계 한 줄/)).toBeVisible();
});
it("withholds alignment when evidence is missing or malformed",()=>{
 const view=render(<CounterexampleTimeline {...wallet} reference={null}/>);
 expect(view.container).toBeEmptyDOMElement();
 view.rerender(<CounterexampleTimeline {...wallet} candidate="OK"/>);
 expect(view.container).toBeEmptyDOMElement();
 view.rerender(<CounterexampleTimeline {...wallet} input="5 0 0" expected="5 0" reference="5 0" candidate="5 0" counterexampleFound={false}/>);
 expect(screen.getByText(/요청이 없어/)).toBeVisible();
 expect(screen.queryByRole("table",{name:"첫 차이와 관련 요청"})).toBeNull();
});
