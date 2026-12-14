import CodeMirror from "@uiw/react-codemirror";
import {java} from "@codemirror/lang-java";
import {sql} from "@codemirror/lang-sql";
import type {EditorProps} from "./StudyEditor";

const JAVA=[java()];
const SQL=[sql()];

export default function SyntaxEditor({label,language,value,editable,onChange}:EditorProps){
  return <CodeMirror aria-label={label} height="440px" value={value}
    editable={editable} onChange={onChange} extensions={language==="JAVA"?JAVA:SQL}/>;
}
