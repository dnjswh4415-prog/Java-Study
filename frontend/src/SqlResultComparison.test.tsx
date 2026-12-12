import React from "react";
import {it,expect,afterEach} from "vitest";
import {render,screen,cleanup} from "@testing-library/react";
import {SqlResultComparison,compareRows,formatCell} from "./SqlResultComparison";
afterEach(cleanup);
it("compares order and cell count exactly and distinguishes SQL NULL from a string and missing cells",()=>{
 expect(compareRows([["a"],["b"]],[["b"],["a"]]).map(r=>r.same)).toEqual([false,false]);
 expect(compareRows([[null]],[["NULL"]])[0].same).toBe(false);
 expect(compareRows([["x"]],[["x",null]])[0].cells[1]).toEqual({actual:undefined,expected:null,same:false});
 expect(formatCell(null)).toBe("NULL (SQL 값)");expect(formatCell("NULL")).toBe('"NULL"');expect(formatCell(undefined)).toBe("(셀 없음)");
});
it("displays the actual public result and not a guessed reason",()=>{
 render(<SqlResultComparison actual={[["1",null]]} expected={[["1","NULL"],["2","10"]]}/>);
 expect(screen.getByText("공개 결과 불일치")).toBeInTheDocument();
 expect(screen.getByText("실제 행 누락")).toBeInTheDocument();
 expect(screen.getByText(/실제 1행 \/ 기대 2행/)).toBeInTheDocument();
 expect(screen.getByText(/비공개 결과는 여기서 알 수 없습니다/)).toBeInTheDocument();
});
it("shows empty public arrays as equal without asserting the full submission passed",()=>{
 render(<SqlResultComparison actual={[]} expected={[]}/>);
 expect(screen.getByText("공개 결과 일치")).toBeInTheDocument();
 expect(screen.getByText("두 공개 결과 모두 빈 배열입니다.")).toBeInTheDocument();
});
