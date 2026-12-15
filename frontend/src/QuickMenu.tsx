import {useEffect,useRef,useState} from "react";
import type {Lesson} from "./api";

type Group={title:string;items:string[][]};
const aliases:Record<string,string>={
  "locker-lab":"주니트 테스트 junit", "spring-project":"스프링 컨트롤러",
  spring:"스프링 부트",mysql:"데이터베이스 쿼리",books:"자바 java 이론",
  "execution-trace":"시각화 자바 흐름",practice:"문제 풀이 코딩",insights:"오답 분석"
};
const clean=(text:string)=>text.toLowerCase().replace(/\s/g,"");

export function QuickMenu({groups,route,lessons}:{groups:Group[];route:string;lessons:Lesson[]}){
  const [open,setOpen]=useState(false);
  const [query,setQuery]=useState("");
  const input=useRef<HTMLInputElement>(null);
  const toggle=useRef<HTMLButtonElement>(null);
  const menu=useRef<HTMLElement>(null);
  const term=clean(query);
  const view=route.split("/")[0];
  const filtered=term?groups.map(group=>({...group,items:group.items.filter(([key,label])=>
    clean(label+" "+key+" "+(aliases[key]??"")).includes(term))})):groups;
  const extra=term?[
    ...(clean("Spring HTTP 요청 흐름 스프링 예약 컨트롤러 MVC").includes(term)?[["execution-trace/http","Spring HTTP 요청 흐름"]]:[]),
    ...lessons.filter(l=>clean(l.title+" "+l.summary).includes(term)).map(l=>["books/"+l.id,l.title])
  ]:[];
  const matches=term?[{title:"바로가기",items:extra},...filtered]:filtered;
  const count=matches.reduce((n,g)=>n+g.items.length,0);
  function close(){setOpen(false);setQuery("");}
  useEffect(()=>{close();},[route]);
  useEffect(()=>{
    function shortcut(e:KeyboardEvent){
      if(e.target instanceof HTMLElement&&e.target.closest('textarea,[contenteditable="true"],input:not([type="search"])'))return;
      if((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==="k"&&!e.isComposing){
        e.preventDefault();
        setOpen(true);
        requestAnimationFrame(()=>{input.current?.focus();input.current?.select();});
      }
    }
    window.addEventListener("keydown",shortcut);
    return ()=>window.removeEventListener("keydown",shortcut);
  },[]);
  return <>
    <button ref={toggle} className="nav-toggle" aria-controls="study-nav" aria-expanded={open}
      onClick={()=>open?close():setOpen(true)}>{open?"학습 메뉴 닫기":"학습 메뉴 열기"}</button>
    <nav ref={menu} id="study-nav" aria-label="주 메뉴" className={open?"is-open":""} onKeyDown={e=>{
      if(e.nativeEvent.isComposing)return;
      if(e.key==="Escape"){
        if(query){setQuery("");input.current?.focus();}
        else {close();if(toggle.current?.offsetWidth)toggle.current.focus();else document.getElementById("content")?.focus();}
      }
      if(e.target===input.current&&term&&e.key==="Enter")menu.current?.querySelector<HTMLAnchorElement>("section a")?.click();
    }}>
      <div className="menu-lookup">
        <input type="search" ref={input} aria-label="메뉴와 단원 찾기" aria-keyshortcuts="Control+k Meta+k" placeholder="메뉴·단원 찾기" value={query}
          onChange={e=>setQuery(e.target.value)}/>
        {query?<button aria-label="검색어 지우기" onClick={()=>{setQuery("");input.current?.focus();}}>×</button>:<kbd>Ctrl K</kbd>}
      </div>
      {term&&<small role="status">{count?count+"개 결과 · Enter로 첫 항목 열기":"일치하는 항목이 없습니다. 다른 단어로 검색하세요."}</small>}
      {matches.filter(g=>g.items.length).map(g=><section className="nav-group" key={g.title} aria-label={g.title}>
        <h2>{g.title}</h2>
        {g.items.map(([key,label])=><a key={key} href={"#/"+key} onClick={close}
          aria-current={(term?route:view)===key?"page":undefined}>{label}</a>)}
      </section>)}
      {!term&&<a className="mobile-focus-link" href="/focus.html">집중 타이머</a>}
    </nav>
  </>;
}
