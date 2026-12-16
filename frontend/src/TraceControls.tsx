import {useRef,type ReactNode} from "react";

export function TraceControls({children}:{children:ReactNode}){
  const controls=useRef<HTMLDivElement>(null);
  function focusTrace(){
    controls.current?.focus({preventScroll:true});
    controls.current?.scrollIntoView?.({block:"start"});
  }
  return <>
    <button className="trace-focus" onClick={focusTrace}>코드와 호출 스택 함께 보기 ↓</button>
    <div ref={controls} tabIndex={-1} className="trace-controls">{children}</div>
  </>;
}
