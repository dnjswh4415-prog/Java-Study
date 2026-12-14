import {afterEach,it,expect,vi} from "vitest";
import {render,screen,fireEvent,waitFor} from "@testing-library/react";
import {RetentionLab} from "./RetentionLab";
import {StreamTrace} from "./StreamTrace";
import {TraceRecall} from "./TraceRecall";
import cards from "../../src/main/resources/retention/cards.json";

afterEach(()=>vi.unstubAllGlobals());
it("links every trace topic to both recall and transfer cards",()=>{
  render(<TraceRecall nodes={["deep-equality","advanced-hashmap","advanced-functional","advanced-stream","advanced-concurrency","s-ioc","s-boot","s-jpa","s-transaction","m-join","m-aggregate","m-index","m-transaction","m-locking"]}/>);
  for(const link of screen.getAllByRole("link")){
    const node=link.getAttribute("href")!.split("/").pop();
    expect(cards.filter(c=>c.nodeId===node).map(c=>c.kind).sort()).toEqual(["RECALL","TRANSFER"]);
  }
});
it("reveals the review link only at the end of a trace",()=>{
  render(<StreamTrace/>);
  expect(screen.queryByRole("link")).toBeNull();
  for(let i=0;i<5;i++)fireEvent.click(screen.getByText("다음 Stream 기록"));
  expect(screen.getByRole("link")).toHaveAttribute("href","#/retention/advanced-stream");
});
it("shows the selected schedule without starting or rating a session on navigation",async()=>{
  const post=vi.fn();
  const catalog={cards:cards.map(c=>({...c,schedule:c.kind==="TRANSFER"?{due:"2026-12-25"}:null}))};
  vi.stubGlobal("fetch",vi.fn(async(url:string,init?:RequestInit)=>{
    if(init?.method==="POST"){post(JSON.parse(String(init.body)));return Response.json({items:[],status:"DONE"});}
    return Response.json(url.endsWith("/history")?[]:url.endsWith("/status")?{enabled:false}:catalog);
  }));
  render(<RetentionLab initialNode="m-locking"/>);
  expect(await screen.findByText("선택한 단원 2문항 · 신규 1")).toBeVisible();
  expect(screen.getByText("응용 · 다음 복습 2026-12-25")).toBeVisible();
  expect(post).not.toHaveBeenCalled();
  fireEvent.click(screen.getByText("인출 시험 시작"));
  await waitFor(()=>expect(post).toHaveBeenCalledWith(expect.objectContaining({domain:"MYSQL",nodeId:"m-locking"})));
});
