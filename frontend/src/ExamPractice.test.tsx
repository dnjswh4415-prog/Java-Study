import {fireEvent,render,screen} from "@testing-library/react";
import {expect,it,vi} from "vitest";
import {ExamPractice} from "./ExamPractice";
import {api} from "./api";

vi.mock("./api",()=>({api:vi.fn()}));
const props={enabled:true,taskId:"stock",busy:false,code:"Main",setBusy:vi.fn()};

it("keeps the student's test across edits, invalidating previous comparisons",async()=>{
 const {rerender}=render(<ExamPractice {...props}/>);
 fireEvent.click(screen.getByText("제출 전 직접 테스트하기"));
 const input=screen.getByLabelText("내 테스트 입력");
 fireEvent.change(input,{target:{value:"5\n6"}});
 fireEvent.change(screen.getByLabelText("내 예상 출력"),{target:{value:"REJECT 5"}});
 expect(api).not.toHaveBeenCalled();
 vi.mocked(api).mockResolvedValueOnce({completed:true,output:"OK -1",firstDifference:1});
 fireEvent.click(screen.getByText("내 코드 격리 실행"));
 expect(await screen.findByText(/처음 다른 줄/)).toBeVisible();
 expect(api).toHaveBeenCalledWith("/blank-exam/stock/practice","POST",{code:"Main",input:"5\n6",expected:"REJECT 5"});
 rerender(<ExamPractice {...props} code="fixed"/>);
 expect(input).toHaveValue("5\n6");
 expect(screen.queryByText("OK -1")).toBeNull();
 vi.mocked(api).mockResolvedValueOnce({completed:true,output:"REJECT 5",firstDifference:null});
 fireEvent.click(screen.getByText("내 코드 격리 실행"));
 expect(await screen.findByText(/내 예상과 일치/)).toBeVisible();
 fireEvent.change(input,{target:{value:"한".repeat(1001)}});
 expect(screen.queryByText(/내 예상과 일치/)).toBeNull();
 expect(screen.getByText("내 코드 격리 실행")).toBeDisabled();
});

it("blocks disabled execution and shows diagnostics separately",async()=>{
 const {rerender}=render(<ExamPractice {...props} enabled={false}/>);
 fireEvent.click(screen.getByText("제출 전 직접 테스트하기"));
 const run=screen.getByText("내 코드 격리 실행");
 expect(run).toBeDisabled();
 rerender(<ExamPractice {...props}/>);
 vi.mocked(api).mockResolvedValueOnce({completed:false,output:"Main.java:4: error",firstDifference:null});
 fireEvent.click(run);
 expect(await screen.findByText(/실행 미완료/)).toBeVisible();
 expect(screen.getByText("Main.java:4: error")).toBeVisible();
 expect(screen.queryByText(/내 예상과 일치/)).toBeNull();
});
