import {expect,it} from "vitest";
import {fireEvent,render,screen} from "@testing-library/react";
import {diagnosticAt,JavaDiagnostic} from "./JavaDiagnostic";

const source="class Main {\r\n  int[] a = {};\r\n  int x = a[0];\r\n}";
const failure='Exception in thread "main" java.lang.ArrayIndexOutOfBoundsException: Index 0\n\tat Main.<init>(Main.java:3)\n\tat Main.main(Main.java:1)';
it("picks the first source frame and distinguishes an exception from compilation",()=>{
  render(<JavaDiagnostic source={source} diagnostic={failure} sample={2}/>);
  expect(screen.getByText("예제 2 · Main.java 3행")).toBeVisible();
  expect(screen.getByText("int x = a[0];").closest(".trace-line")).toHaveClass("trace-active");
  expect(screen.queryByText(/접근한 인덱스/)).toBeNull();
  fireEvent.click(screen.getByText("컴파일"));
  expect(screen.getByRole("status")).toHaveTextContent("다시 확인하세요");
  fireEvent.click(screen.getByText("실행"));
  expect(screen.getByRole("status")).toHaveTextContent("접근한 인덱스");
});
it("supports javac and skips incomplete, wrong-file or out-of-bounds locations",()=>{
  expect(diagnosticAt(source,"/tmp/Main.java:2: error: cannot find symbol")?.phase).toBe("컴파일");
  expect(diagnosticAt(source,"Main.java:4: error: incompatible types")?.problem?.[0]).toBe("incompatible types");
  for(const invalid of ["Main.java:5: error: invalid","Main.java:0: error: error","Other.java:2: error: invalid","at Main.main(Main.java:2)","timeout"]){
    expect(diagnosticAt(source,invalid)).toBeNull();
  }
});
