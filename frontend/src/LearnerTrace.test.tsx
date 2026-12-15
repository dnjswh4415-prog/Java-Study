import {it,expect,vi,afterEach} from "vitest";
import {render,screen,fireEvent,waitFor} from "@testing-library/react";
import {LearnerTrace} from "./LearnerTrace";
import {api,type Task} from "./api";
vi.mock("./api",()=>({api:vi.fn()}));
afterEach(()=>vi.resetAllMocks());
const sample={fixture:"",input:"a",expected:"a"};
const task:Task={id:1101,language:"JAVA",title:"test",lessonId:"lesson",samples:[sample,{...sample,input:"b"}],
 totalTests:9,starter:"",description:"",hints:[],revision:"v1"};
const props={task,enabled:true,busy:false,code:"call();\nreturn x;",setBusy:vi.fn()};
it("shows both actual frames only after a manual run, then clears stale evidence on edit",async()=>{
 vi.mocked(api).mockResolvedValueOnce({status:"LIMIT",steps:[
  [{line:1,method:"main",locals:"n=2"}],
  [{line:2,method:"call",locals:"x=3"},{line:1,method:"main",locals:"n=2"}]
 ]});
 const {rerender,container}=render(<LearnerTrace {...props}/>);
 fireEvent.click(screen.getByText("내 코드의 변수와 호출 스택 추적"));
 fireEvent.change(screen.getByRole("combobox"),{target:{value:"2"}});
 expect(api).not.toHaveBeenCalled();
 fireEvent.click(screen.getByText("격리 추적 실행"));
 expect(await screen.findByText("n=2")).toBeVisible();
 expect(api).toHaveBeenCalledWith("/tasks/1101/trace","POST",{code:props.code,sample:2});
 fireEvent.click(screen.getByText("다음 중단점"));
 expect(screen.getByText("x=3")).toBeVisible();
 expect(container.querySelector(".trace-waiting")).toHaveTextContent("call();");
 expect(screen.getByRole("status")).toHaveTextContent("기록 한도");
 fireEvent.click(screen.getByText("이전 중단점"));
 expect(screen.queryByText("x=3")).toBeNull();
 rerender(<LearnerTrace {...props} code="edited"/>);
 await waitFor(()=>expect(screen.queryByText("n=2")).toBeNull());
 expect(api).toHaveBeenCalledTimes(1);
});
it("keeps execution off by default and reports unavailable data without grading",async()=>{
 const {rerender}=render(<LearnerTrace {...props} enabled={false}/>);
 fireEvent.click(screen.getByText("내 코드의 변수와 호출 스택 추적"));
 expect(screen.getByText("격리 추적 실행")).toBeDisabled();
 vi.mocked(api).mockResolvedValueOnce({status:"UNAVAILABLE",steps:[]});
 rerender(<LearnerTrace {...props}/>);
 fireEvent.click(screen.getByText("격리 추적 실행"));
 expect(await screen.findByRole("alert")).toHaveTextContent("관찰 기록이 없습니다");
 expect(screen.queryByText("다음 중단점")).toBeNull();
});
