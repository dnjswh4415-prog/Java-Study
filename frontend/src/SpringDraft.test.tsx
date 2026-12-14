import {afterEach,expect,it,vi} from "vitest";
import {cleanup,fireEvent,render,screen} from "@testing-library/react";
import {SpringProject} from "./SpringProject";
import challenge from "../../src/main/resources/spring-project/seat-cancellation.json";

const legacy="java-study:spring-project:"+challenge.id+":"+challenge.revision;
const old=JSON.stringify(Object.fromEntries(challenge.files.map(f=>[f.name,"old "+f.name])));
async function open(sourceAttemptId?:string,initialEngine="H2"){
  vi.stubGlobal("fetch",vi.fn(async()=>Response.json({enabled:false,challenge,history:[]})));
  render(<SpringProject challengeId={challenge.id} sourceAttemptId={sourceAttemptId} initialEngine={initialEngine}/>);
  return screen.findByRole("textbox",{name:"ReservationController.java 코드"});
}
afterEach(()=>{cleanup();vi.unstubAllGlobals();localStorage.clear();});
it("keeps training code out of independent exams while preserving same-context engine switches",async()=>{
  const training=await open("-");
  fireEvent.change(training,{target:{value:"guided"}});
  cleanup();
  const exam=await open();
  expect(exam).toHaveValue(challenge.files[0].code);
  fireEvent.change(exam,{target:{value:"solo"}});
  cleanup();
  expect(await open("checkpoint","MYSQL")).toHaveValue("guided");
  cleanup();
  expect(await open(undefined,"MYSQL")).toHaveValue("solo");
});
it("requires explicit recovery of an unclassified draft and leaves the original untouched",async()=>{
  localStorage.setItem(legacy,old);
  const exam=await open();
  expect(exam).toHaveValue(challenge.files[0].code);
  fireEvent.click(screen.getByText("이전 공용 초안 선택"));
  expect(exam).toHaveValue(challenge.files[0].code);
  fireEvent.click(screen.getByText("선택한 코드로 복원"));
  expect(exam).toHaveValue("old ReservationController.java");
  expect(localStorage.getItem(legacy)).toBe(old);
});
