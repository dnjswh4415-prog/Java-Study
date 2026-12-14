import {it,expect,vi,afterEach} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {LearningOutcomes} from "./LearningOutcomes";

afterEach(()=>vi.unstubAllGlobals());

it("reports prior exposure and regressions at equal counts without inflating evidence",async()=>{
 const comparison={attempts:3,priorTraining:1,priorOtherEngine:2,latestPassed:11,latestTotal:12,
   latestVerified:true,latestAt:"2026-12-12",comparable:true,fixed:["입력 검증"],regressed:["감사 실패 후 상태"],remaining:["감사 실패 후 상태"]};
 const exam={item:"bundle-reservation",mode:"INDEPENDENT_MYSQL",passed:11,total:12,at:"2026-12-01",comparison};
 const fetcher=vi.fn(async()=>Response.json({modes:[],firstExams:[
   exam,{...exam,mode:"INDEPENDENT_H2",comparison:{...comparison,latestVerified:false,latestPassed:12,comparable:false,attempts:1,fixed:[],regressed:[],remaining:[]}},
   {mode:"BLANK_EXAM",item:"job",passed:2,total:6,at:"2026-11-10"}
 ]}));
 vi.stubGlobal("fetch",fetcher);
 render(<LearningOutcomes disabled={false}/>);
 expect(fetcher).not.toHaveBeenCalled();
 fireEvent.click(screen.getByText("성과 비교 조회"));
 const mysql=await screen.findByLabelText("두 상품 묶음 예약 API MYSQL 제출 비교");
 expect(mysql).toHaveTextContent("연속 훈련 1건 · 다른 DB의 개별 제출 2건");
 expect(mysql).toHaveTextContent("최근 통과한 항목 · 입력 검증");
 expect(mysql).toHaveTextContent("최근 실패한 항목 · 감사 실패 후 상태");
 expect(mysql.querySelector("a")).toHaveAttribute("href","#/spring-project/bundle-reservation/MYSQL");
 expect(screen.getByText(/비교할 두 번째 제출/)).toBeVisible();
 expect(screen.queryByText(/모두 통과했습니다/)).toBeNull();
 expect(screen.getByText(/항목 상세 미확인/)).toBeVisible();
 expect(screen.getByText(/job · 2\/6/)).toBeVisible();
 expect(fetcher).toHaveBeenCalledTimes(1);
});
