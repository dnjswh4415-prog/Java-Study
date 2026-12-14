import {afterEach,it,expect,vi} from "vitest";
import {render,screen,fireEvent,renderHook,act} from "@testing-library/react";
import {useContractRetest} from "./ContractRetest";
import {SpringProject} from "./SpringProject";

afterEach(()=>vi.unstubAllGlobals());
const cases=["생성","재고","누락","검증"].map((label,i)=>({label,id:String(i),status:i?"PASS":"FAIL",hint:"관찰"}));
const first={engine:"H2",total:4,passed:3,status:"FAIL",cases};
it("detects regressions even when the number of passes does not change",async()=>{
  const challenge={id:"reservation-api",revision:"v1",files:[{name:"Service.java",code:"initial"}],
    contracts:[],requirements:[],hints:[],reflection:[],sourceUrls:[],publicTests:4,fullTests:10};
  const results=[first,{...first,cases:cases.map((c,i)=>({...c,status:i===1?"FAIL":"PASS"})).reverse()}];
  vi.stubGlobal("fetch",vi.fn(async(url:string)=>Response.json(url.endsWith("/run")?
    results.shift():{enabled:true,challenge,history:[]})));
  render(<SpringProject/>);
  const run=await screen.findByText("공개 계약 실행 (4)");
  fireEvent.click(run);
  expect(await screen.findByText("다음 실행에서 확인할 항목")).toBeVisible();
  fireEvent.change(screen.getByLabelText("Service.java 코드"),{target:{value:"changed"}});
  expect(screen.queryByLabelText("계약 재검증")).toBeNull();
  fireEvent.click(run);
  expect(await screen.findByText("생성 · 실패 → 통과")).toBeVisible();
  expect(screen.getByText("재고 · 통과 → 실패")).toBeVisible();
  expect(screen.getByText(/이전에 통과한 항목부터/)).toHaveTextContent("재고");
  fireEvent.change(screen.getByLabelText("실행 DB"),{target:{value:"MYSQL"}});
  expect(screen.queryByLabelText("계약 재검증")).toBeNull();
});
it("keeps distinct baselines and ignores incomplete or malformed reports",()=>{
  const {result}=renderHook(useContractRetest);
  const record=(engine:string,mode:string,report=first)=>act(()=>result.current.record("task","v1",engine,mode,report));
  record("H2","PUBLIC");
  record("MYSQL","PUBLIC",{...first,engine:"MYSQL"});
  expect(result.current.previous).toBeUndefined();
  record("H2","FULL");
  expect(result.current.previous).toBeUndefined();
  record("H2","PUBLIC",{...first,cases:[cases[0],cases[0],cases[1],cases[2]]});
  record("H2","PUBLIC",{...first,status:"BUILD_ERROR",cases:[]});
  expect(result.current.previous).toBeUndefined();
  record("H2","PUBLIC");
  expect(result.current.previous).toBe(first.cases);
});
