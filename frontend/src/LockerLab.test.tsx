import {afterEach,it,expect,vi} from "vitest";
import {render,screen,fireEvent,waitFor} from "@testing-library/react";
import {LockerLab} from "./LockerLab";

afterEach(()=>vi.unstubAllGlobals());
const starter=()=>fireEvent.click(screen.getByText("빈 편집기에 첫 테스트 넣기"));
const run=()=>screen.getByText("JUnit 격리 실행");
const edit=(value:string)=>fireEvent.change(screen.getByRole("textbox"),{target:{value}});
async function setup(results:unknown[],enabled=true){
  const fetcher=vi.fn(async(_:string,opts?:RequestInit)=>{
    if(opts?.method!=="POST")return Response.json({enabled});
    const row=results.shift();
    if(!row)throw Error();
    return Response.json(row);
  });
  vi.stubGlobal("fetch",fetcher);
  render(<LockerLab/>);
  starter();
  if(enabled)await waitFor(()=>expect(run()).toBeEnabled());
  else await screen.findByText(/격리 실행이 꺼져/);
  return fetcher;
}
it("interprets assertion failures only on mutants and clears feedback on edits",async()=>{
  const fetcher=await setup([{status:"COMPLETE",stages:[
    {id:"reference",status:"PASS"},{id:"duplicate",status:"PASS"},{id:"missing",status:"FAIL",line:9}
  ]}]);
  expect(fetcher).toHaveBeenCalledTimes(1);
  expect(screen.queryByText(/중복 입고 결함/)).toBeNull();
  fireEvent.click(run());
  expect(await screen.findByText("검증 실패 · 결함 발견")).toBeVisible();
  expect(screen.getByText("테스트 통과 · 결함 놓침")).toBeVisible();
  fireEvent.click(screen.getByText("9행으로 이동"));
  const editor=screen.getByRole("textbox") as HTMLTextAreaElement;
  expect(editor.value.slice(editor.selectionStart,editor.selectionEnd)).toContain("assertTrue");
  fireEvent.click(screen.getByText(/로그 읽기 연습/));
  fireEvent.click(screen.getByText("두 번째 입고가 true를 반환했다"));
  expect(screen.getByRole("status")).toHaveTextContent("13행");
  edit("changed");
  expect(screen.queryByText(/결함 발견/)).toBeNull();
  expect(screen.queryByText(/로그 읽기 연습/)).toBeNull();
});
it("distinguishes baseline failure, compile errors, exceptions and unscored runs",async()=>{
  await setup([{status:"COMPLETE",stages:[{id:"reference",status:"FAIL"}]},
    {status:"BUILD_ERROR",line:7},{status:"UNSCORED"},
    {status:"COMPLETE",stages:[{id:"reference",status:"PASS"},{id:"duplicate",status:"ERROR"}]}]);
  for(const pattern of [/먼저 정상 구현/,/컴파일하지 못했습니다/,/미채점/,/실행 오류 · 미판정/]){
    fireEvent.click(run());
    expect(await screen.findByText(pattern)).toBeVisible();
    expect(screen.queryByText("검증 실패 · 결함 발견")).toBeNull();
  }
});
it("retains separate drafts and sends the API implementation only on request",async()=>{
  const fetcher=await setup([{status:"COMPLETE",stages:[{id:"create",status:"FAIL"}]}]);
  fireEvent.click(screen.getByText(/Spring API 독립 구현/));
  expect(screen.getByRole("textbox")).toHaveValue("");
  expect(screen.queryByText(/첫 테스트 넣기/)).toBeNull();
  edit("class LockerController {}");
  fireEvent.click(screen.getByText("API 격리 실행"));
  expect(await screen.findByText("MockMvc 계약별 실행 결과")).toBeVisible();
  expect(JSON.parse(String(fetcher.mock.calls[1][1]?.body))).toEqual({mode:"API",code:"class LockerController {}"});
  fireEvent.click(screen.getByText(/JUnit 테스트 작성/));
  expect((screen.getByRole("textbox") as HTMLTextAreaElement).value).toContain("class LockerTest");
  expect(screen.queryByText("MockMvc 계약별 실행 결과")).toBeNull();
});
it("rejects oversized UTF-8 and retains the draft after a failed request",async()=>{
  await setup([]);
  edit("한".repeat(2667));
  expect(run()).toBeDisabled();
  edit("corrected");
  fireEvent.click(run());
  expect(await screen.findByRole("alert")).toHaveTextContent("격리 실행을 완료하지 못했습니다");
  expect(screen.getByRole("textbox")).toHaveValue("corrected");
});
it("keeps execution disabled when the server has no grader",async()=>{
  const fetcher=await setup([],false);
  expect(run()).toBeDisabled();
  expect(fetcher).toHaveBeenCalledTimes(1);
});
it("lets a beginner predict a return and inspect unchanged state without starting a judge",async()=>{
  const fetcher=await setup([],false);
  fireEvent.click(screen.getByText(/그림으로 먼저/));
  fireEvent.click(screen.getByText("A 입고"));
  expect(screen.queryByText(/요청 후 ·/)).toBeNull();
  fireEvent.click(screen.getByText("true"));
  expect(screen.getByText("요청 후 · 1개")).toBeVisible();
  fireEvent.click(screen.getByText("이 상태에서 다음 요청"));
  fireEvent.click(screen.getByText("A 입고"));
  fireEvent.click(screen.getByText("true"));
  expect(screen.getByText(/반환값 false/)).toBeVisible();
  expect(screen.getByText("요청 후 · 1개")).toBeVisible();
  expect(fetcher).toHaveBeenCalledTimes(1);
});
