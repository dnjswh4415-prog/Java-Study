import {it,expect,vi,afterEach} from "vitest";
import {render,screen,fireEvent,within} from "@testing-library/react";
import {api} from "./api";
import {JavaErrorPatterns} from "./JavaErrorPatterns";
vi.mock("./api",()=>({api:vi.fn()}));
afterEach(()=>vi.resetAllMocks());

const group={signal:"INDEX",title:"반복과 경계",lesson:"deep-flow",occurrences:3,days:2,lastSeen:"2026-12-15",
 exercises:[{id:1101,title:"문자열",occurrences:2,state:"RETURNED"},{id:1102,title:"널",occurrences:1,state:"PASSED"}]};
const report={submissions:6,unclassified:1,groups:[group,{...group,signal:"OUTPUT",lesson:"list-filter",days:1,occurrences:1,
 exercises:[{id:1103,title:"양수",occurrences:1,state:"CURRENT"}]}]};
it("loads on demand and keeps one-off errors and the latest pass distinct",async()=>{
 vi.mocked(api).mockResolvedValueOnce(report);
 render(<JavaErrorPatterns/>);
 expect(api).not.toHaveBeenCalled();
 fireEvent.click(screen.getByText("Java 오류 기록 분석"));
 expect(await screen.findByText("인덱스 범위 오류 · 3회")).toBeVisible();
 expect(screen.getByText(/발생한 날짜 2일/)).toHaveTextContent("문제 2개");
 expect(screen.getByText(/통과 후 같은 유형 재발/)).toBeVisible();
 expect(screen.getByText(/최근 전체 통과/)).toBeVisible();
 const repeated=within(screen.getByText("인덱스 범위 오류 · 3회").closest("article")!);
 expect(repeated.getByRole("link",{name:"인출·응용 문제 풀기"})).toHaveAttribute("href","#/retention/deep-flow");
 expect(repeated.getByRole("link",{name:"코드 다시 점검하기"})).toHaveAttribute("href","#/practice/1101");
 expect(screen.getByText("출력 불일치 · 1회")).not.toBeVisible();
 fireEvent.click(screen.getByText(/한 번만 관찰된/));
 expect(screen.getByText("출력 불일치 · 1회")).toBeVisible();
 expect(api).toHaveBeenCalledTimes(1);
 expect(api).toHaveBeenCalledWith("/insights/java-errors");
});
it("keeps linked tasks but omits unrelated errors and avoids telling a passing learner to retry",async()=>{
 vi.mocked(api).mockResolvedValueOnce(report);
 render(<JavaErrorPatterns taskId={1102}/>);
 fireEvent.click(screen.getByText("Java 오류 기록 분석"));
 expect(await screen.findByText("널")).toBeVisible();
 expect(screen.getByText("문자열")).toBeVisible();
 expect(screen.queryByText("양수")).toBeNull();
 expect(screen.queryByText("코드 다시 점검하기")).toBeNull();
});
it("distinguishes a network failure from no submissions",async()=>{
 vi.mocked(api).mockRejectedValueOnce(Error()).mockResolvedValueOnce({submissions:0,unclassified:0,groups:[]});
 render(<JavaErrorPatterns/>);
 fireEvent.click(screen.getByText("Java 오류 기록 분석"));
 expect(await screen.findByRole("alert")).toBeVisible();
 expect(screen.queryByText(/아직 비교할/)).toBeNull();
 fireEvent.click(screen.getByText("Java 오류 기록 분석"));
 expect(await screen.findByText(/아직 비교할/)).toBeVisible();
 expect(screen.queryByRole("alert")).toBeNull();
});

it("links a first failure to a real pair of recall and transfer cards without calling it a recurrence",async()=>{
 const {default:cards}=await import("../../src/main/resources/retention/cards.json");
 vi.mocked(api).mockResolvedValueOnce({submissions:1,unclassified:0,groups:[{
  ...group,days:1,occurrences:1,exercises:[{id:1101,title:"문자열",state:"CURRENT",occurrences:1}]
 }]});
 render(<JavaErrorPatterns taskId={1101}/>);
 fireEvent.click(screen.getByText("Java 오류 기록 분석"));
 expect(await screen.findByText("두 번 이상 확인된 유형이 없습니다.")).toBeVisible();
 fireEvent.click(screen.getByText(/한 번만 관찰된/));
 expect(screen.getByText(/최근 제출에서 관찰/)).toBeVisible();
 const node=screen.getByRole("link",{name:"인출·응용 문제 풀기"}).getAttribute("href")!.split("/").pop();
 expect(cards.filter(card=>card.nodeId===node).map(card=>card.kind).sort()).toEqual(["RECALL","TRANSFER"]);
});
