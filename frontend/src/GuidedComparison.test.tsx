import {it,expect,vi,afterEach} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {GuidedLearning} from "./GuidedLearning";

afterEach(()=>vi.unstubAllGlobals());
it("shows a source comparison separately from the contract result",async()=>{
  const session={id:"a",status:"ACTIVE",stepIndex:4,events:[],steps:[],current:null,questions:[],
    sourceComparison:"H2 통과본과 다른 파일은 ProductRepository.java입니다."};
  vi.stubGlobal("fetch",vi.fn(async(_url:string,opts?:RequestInit)=>Response.json(opts?.method==="POST"?session:[])));
  render(<GuidedLearning/>);
  expect(screen.queryByLabelText("DB별 제출 코드 비교")).toBeNull();
  fireEvent.click(screen.getByText("통합 세션 시작 / 이어가기"));
  expect(await screen.findByLabelText("DB별 제출 코드 비교")).toHaveTextContent("ProductRepository.java");
  expect(screen.getByRole("link",{name:"같은 코드로 두 환경에서 구현 검증하기"})).toHaveAttribute("href","#/progressive-project");
});
