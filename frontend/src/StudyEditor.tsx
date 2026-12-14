import {lazy,Suspense} from "react";

export type EditorProps={
  label:string;
  value:string;
  language:string;
  editable:boolean;
  onChange:(value:string)=>void;
};

function PlainEditor({label,value,editable,onChange}:EditorProps){
  return <>
    <p role="status">코드 편집기를 불러오지 못해 기본 입력창을 사용합니다. 초안 저장은 계속 사용할 수 있습니다.</p>
    <textarea aria-label={label} value={value} disabled={!editable} spellCheck={false}
      rows={20} style={{width:"100%",fontFamily:"monospace"}} onChange={e=>onChange(e.target.value)}/>
  </>;
}

const Editor=lazy(()=>import("./SyntaxEditor").catch(()=>({default:PlainEditor})));

export function StudyEditor(props:EditorProps){
  return <Suspense fallback={<p role="status">코드 편집기를 준비하고 있습니다.</p>}>
    <Editor {...props}/>
  </Suspense>;
}
