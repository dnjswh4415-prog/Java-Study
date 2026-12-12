import React from "react";
import {it,expect,vi,afterEach} from "vitest";
import {render,screen,fireEvent,cleanup,waitFor} from "@testing-library/react";
import {CommerceCodeReview} from "./CommerceCodeReview";
import {api} from "./api";
vi.mock("./api",()=>({api:vi.fn()}));
afterEach(()=>{cleanup();vi.resetAllMocks();});
const history=[{id:"saved",stage:1,engine:"H2",status:"FAIL",createdAt:"2026-12-12"}];
const selection={attemptId:"saved",file:"A.java",fromLine:1,toLine:2,caseId:"activeProductsAreSortedAndPageIsStable"};
const evidence={...selection,stage:1,revision:"r1",engine:"H2",status:"FAIL",passed:4,total:5,sourceHash:"a".repeat(64),baselineId:null,fileChange:"NO_BASELINE",caseStatus:"FAIL",excerpt:"class A {}\n// review"};
const detail={files:{"A.java":evidence.excerpt},cases:[{id:selection.caseId,status:"FAIL"}]};
async function load(){
 fireEvent.change(screen.getByLabelText("리뷰 대상 제출"),{target:{value:"saved"}});
 fireEvent.click(screen.getByRole("button",{name:"리뷰 제출 불러오기"}));
 await screen.findByLabelText("리뷰 파일");
 fireEvent.click(screen.getByRole("button",{name:"리뷰 근거 미리보기"}));
 await screen.findByRole("heading",{name:"로컬 모델에 전달될 근거"});
}
it("never invokes model on mount, load or preview; requires explicit consent for one request",async()=>{
 const mock=vi.mocked(api);
 mock.mockResolvedValueOnce(detail).mockResolvedValueOnce({evidence,evidenceHash:"preview1",localReady:true}).mockResolvedValueOnce({evidenceHash:"preview1",attemptId:"saved",sourceHash:evidence.sourceHash,file:"A.java",caseId:selection.caseId,model:"qwen3:4b",finding:{quote:"class A {}",fromLine:1,toLine:1,observation:"점검",question:"질문",nextCheck:"재검증"},inputTokens:null,outputTokens:20,status:"UNVERIFIED_LOCAL_MODEL_SUGGESTION"});
 render(<CommerceCodeReview history={history}/>);
 expect(mock).not.toHaveBeenCalled();await load();
 expect(mock).toHaveBeenCalledTimes(2);
 expect(mock).toHaveBeenLastCalledWith("/commerce-evolution/code-review/preview","POST",selection);
 const button=screen.getByRole("button",{name:"로컬 AI 리뷰 1회 요청"});
 expect(button).toBeDisabled();fireEvent.click(screen.getByRole("checkbox"));fireEvent.click(button);
 await screen.findByRole("heading",{name:"로컬 모델 제안 · 미검증"});
 expect(mock).toHaveBeenCalledTimes(3);
 expect(mock).toHaveBeenLastCalledWith("/commerce-evolution/code-review","POST",{selection,evidenceHash:"preview1",consent:true});
 expect(button).toBeDisabled();expect(screen.getByText(/입력 미보고/)).toBeInTheDocument();
});
it("changing selected lines revokes consent and requires a fresh preview",async()=>{
 const mock=vi.mocked(api);
 mock.mockResolvedValueOnce(detail).mockResolvedValueOnce({evidence,evidenceHash:"preview1",localReady:true});
 render(<CommerceCodeReview history={history}/>);await load();
 fireEvent.click(screen.getByRole("checkbox"));
 fireEvent.change(screen.getByLabelText("리뷰 끝 줄"),{target:{value:"1"}});
 expect(screen.queryByRole("button",{name:"로컬 AI 리뷰 1회 요청"})).not.toBeInTheDocument();
 expect(mock).toHaveBeenCalledTimes(2);
});
it("disabled local model still allows preview but cannot be invoked",async()=>{
 const mock=vi.mocked(api);mock.mockResolvedValueOnce(detail).mockResolvedValueOnce({evidence,evidenceHash:"preview1",localReady:false});
 render(<CommerceCodeReview history={history}/>);await load();
 expect(screen.getByRole("checkbox")).toBeDisabled();expect(screen.getByRole("button",{name:"로컬 AI 리뷰 1회 요청"})).toBeDisabled();
 expect(mock).toHaveBeenCalledTimes(2);
});
it("rejects mismatched model evidence and does not retry",async()=>{
 const mock=vi.mocked(api);mock.mockResolvedValueOnce(detail).mockResolvedValueOnce({evidence,evidenceHash:"preview1",localReady:true}).mockResolvedValueOnce({evidenceHash:"wrong"});
 render(<CommerceCodeReview history={history}/>);await load();
 fireEvent.click(screen.getByRole("checkbox"));fireEvent.click(screen.getByRole("button",{name:"로컬 AI 리뷰 1회 요청"}));
 await screen.findByRole("alert");expect(screen.queryByRole("heading",{name:"로컬 모델 제안 · 미검증"})).not.toBeInTheDocument();
 await waitFor(()=>expect(mock).toHaveBeenCalledTimes(3));
});
