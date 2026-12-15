import {it,expect} from "vitest";
import {render,screen,within} from "@testing-library/react";
import {LearnerHeap} from "./LearnerHeap";

const frame=(locals:string,method="main")=>({line:3,method,locals});
const box=(id:string,qty:string,next="null")=>({id,type:"Main$Box",fields:{qty,next}});
const first={observed:true,limited:false,objects:[box("O2","0")]};
const shared=[frame("order=O2, alias=O2")];

it("distinguishes a shared field write from rebinding after a constructor call",()=>{
 const changed={...first,objects:[box("O2","5","O2")]};
 const view=render(<LearnerHeap stack={shared} previousStack={shared} heap={changed} previous={first}/>);
 expect(screen.getAllByRole("article")).toHaveLength(1);
 expect(screen.getByText(/main.order, main.alias, O2.next/)).toBeVisible();
 expect(screen.getByLabelText("O2 객체")).toHaveTextContent("0 → 5");
 expect(screen.queryByText(/참조 변화/)).toBeNull();
 const after={...first,objects:[box("O2","5","O3"),box("O3","0")]};
 view.rerender(<LearnerHeap stack={[frame("order=O2, alias=O3")]}
  previousStack={[frame("this=O3","new"),...shared]} heap={after} previous={changed}/>);
 expect(screen.getByText(/참조 변화 · main.alias · O2 → O3/)).toBeVisible();
 expect(screen.getByLabelText("O2 객체")).toHaveTextContent("O2 → O3");
 const third=within(screen.getByLabelText("O3 객체"));
 expect(third.getByText(/main.alias, O2.next/)).toBeVisible();
 expect(third.queryByText(/→/)).toBeNull();
});
it("does not invent fields for older traces or silently hide the observation limit",()=>{
 const view=render(<LearnerHeap stack={shared}/>);
 expect(screen.getByText(/필드 정보가 없습니다/)).toBeVisible();
 view.rerender(<LearnerHeap stack={shared} heap={{...first,limited:true}}/>);
 expect(screen.getByText(/일부 객체 또는 필드를 생략/)).toBeVisible();
});
