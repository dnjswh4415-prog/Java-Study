import {afterEach,expect,it,vi} from "vitest";
import {fireEvent,render,screen} from "@testing-library/react";
import {ReservationChecks} from "./ReservationChecks";
import {SpringProject} from "./SpringProject";
import examples from "./reservationChecks.json";

afterEach(()=>vi.unstubAllGlobals());
const open=/JUnit 검증 설계 연습/;
const compare=()=>screen.getByRole("button",{name:"검증 결과 비교"});
function choose(name:string,value:string){
  fireEvent.change(screen.getByRole("combobox",{name}),{target:{value}});
}

it("distinguishes missed faults from a test that rejects the reference",()=>{
  render(<ReservationChecks/>);
  fireEvent.click(screen.getByText(open));
  expect(compare()).toBeDisabled();
  expect(screen.queryByText(/assertEquals/)).toBeNull();
  choose("HTTP 상태","201");
  fireEvent.click(compare());
  expect(screen.getByText(/상태만 200으로 응답 · 검출/)).toBeVisible();
  expect(screen.getByText(/3개가 남음 · 놓침/)).toBeVisible();
  choose("남은 재고","3");
  expect(screen.queryByText(/가상 결함별/)).toBeNull();
  fireEvent.click(compare());
  expect(screen.getByText(/정상 구현에서도 실패/)).toBeVisible();
  expect(screen.queryByText(/가상 결함별/)).toBeNull();
  choose("남은 재고","5");
  fireEvent.click(compare());
  expect(screen.getByText(/3개가 남음 · 검출/)).toBeVisible();
});

it("starts transfer from a fresh state and checks the error body as well as the status",()=>{
  expect(examples.map(e=>e.quantity)).toEqual([2,3]);
  render(<ReservationChecks/>);
  fireEvent.click(screen.getByText(open));
  choose("응답 본문","SAME_ID");
  fireEvent.click(compare());
  fireEvent.click(screen.getByText("수량 변경에 적용하기"));
  expect(compare()).toBeDisabled();
  expect(screen.queryByText(/참고 구현에서 확인한 결과/)).toBeNull();
  choose("HTTP 상태","409");
  choose("응답 본문","KEY_CONFLICT");
  choose("남은 재고","5");
  choose("예약 행 수","1");
  fireEvent.click(compare());
  expect(screen.getAllByText(/ · 검출$/)).toHaveLength(4);
  fireEvent.click(screen.getByText(/검증문 예시/));
  expect(screen.getByText(/second.andExpect/)).toHaveTextContent('jsonPath("$.code").value("KEY_CONFLICT")');
});

it.each(["reservation-api","seat-cancellation","bundle-reservation","coupon-claim"])(
  "limits practice to saved full reservation submissions and clears on edit (%s)",async id=>{
    const challenge={id,revision:"spring-project-v1",files:[{name:"Service.java",code:"initial"}],
      contracts:[],requirements:[],hints:[],reflection:[],sourceUrls:[],publicTests:4,fullTests:10};
    vi.stubGlobal("fetch",vi.fn(async(url:string,options?:RequestInit)=>{
      if(url.includes("/history?"))return Response.json([]);
      if(url.endsWith("/run")){
        const full=JSON.parse(String(options?.body)).mode==="FULL";
        return Response.json({status:"FAIL",saved:full,id:full?"attempt":null,passed:1,total:full?10:4,feedback:"finished"});
      }
      return Response.json({enabled:true,challenge,history:[]});
    }));
    render(<SpringProject challengeId={id}/>);
    const submit=await screen.findByText("전체 계약 제출 (10)");
    expect(screen.queryByText(open)).toBeNull();
    if(id==="reservation-api"){
      fireEvent.click(screen.getByText("공개 계약 실행 (4)"));
      await screen.findByText(/채점 기록 미저장/);
      expect(screen.queryByText(open)).toBeNull();
    }
    fireEvent.click(submit);
    await screen.findByText(/전체 제출 코드와 결과 저장됨/);
    if(id==="reservation-api"){
      expect(screen.getByText(open)).toBeVisible();
      fireEvent.change(screen.getByLabelText("Service.java 코드"),{target:{value:"edited"}});
    }
    expect(screen.queryByText(open)).toBeNull();
  });
