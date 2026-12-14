import {useState} from "react";

const problems=[
  ["cannot find symbol","변수나 메서드가 선언된 범위, 철자, import를 확인하세요.","선언을 찾은 뒤 사용 위치에서 그 이름에 접근할 수 있는지 확인하세요."],
  ["incompatible types","식의 실제 타입과 대입할 대상 타입을 적어 보세요.","변환이 필요하다면 범위를 벗어난 입력에서도 값이 유지되는지 확인하세요."],
  ["effectively final","람다가 읽는 지역 변수를 다시 대입하는 줄이 있나요?","값을 복사한 경우와 객체 필드를 바꾼 경우를 나누어 예측하세요."],
  ["NumberFormatException","변환 직전 문자열에 공백, 기호 또는 범위 밖 숫자가 있는지 확인하세요.","0, 음수와 숫자가 아닌 문자열의 처리 기준을 구분하세요."],
  ["IndexOutOfBoundsException","접근한 인덱스와 그 순간의 길이를 나란히 적어 보세요.","길이 0과 1, 마지막 원소에서 반복 조건과 종료 위치를 확인하세요."],
  ["NullPointerException","이 줄에서 참조를 역참조하는 식을 하나씩 분리하고 null이 처음 들어온 위치를 찾으세요.","조회 결과가 있을 때와 없을 때를 모두 확인하세요."],
  ["ArithmeticException","산술 연산의 입력과 예외 메시지를 확인하세요. 정수 나눗셈이라면 분모를 먼저 보세요.","0과 음수, 경계값을 포함해 요구사항에 맞는 결과인지 확인하세요."],
  ["NoSuchElementException","다음 입력이나 검색 결과가 반드시 있는지 확인하세요.","결과가 없는 경우와 정확히 한 건인 경우를 비교하세요."]
];

export function diagnosticAt(source:string,diagnostic:string){
  const compiler=diagnostic.match(/^(?:\/tmp\/)?Main\.java:([1-9]\d*): error: ([^\r\n]+)/m);
  const exception=diagnostic.match(/^Exception in thread "[^"\r\n]+" ([\w.$]+)(?::|\r?$)/m);
  const frame=exception && diagnostic.slice(exception.index).match(/^\s*at [\w.$<>]+\(Main\.java:([1-9]\d*)\)\r?$/m);
  const line=Number(compiler?.[1]??frame?.[1]);
  const lines=source.split(/\r\n?|\n/);
  if(!Number.isSafeInteger(line)||line<1||line>lines.length)return null;
  const reason=compiler?.[2]??exception?.[1]??"";
  const problem=problems.find(([key])=>reason.includes(key));
  return {line,lines,phase:compiler?"컴파일":"실행",problem};
}

export function JavaDiagnostic({source,diagnostic,sample}:{source:string;diagnostic:string;sample:number}){
  const [phase,setPhase]=useState("");
  const info=diagnosticAt(source,diagnostic);
  if(!info)return null;
  const {line,lines,problem}=info;
  const first=Math.max(0,line-2);
  return <section className="execution-trace" aria-label="예제 오류 위치">
    <h3>예제 {sample} · Main.java {line}행</h3>
    <p>출력 문구로 추정한 위치입니다. 직접 출력한 문자열도 같은 모양일 수 있고 원인은 앞선 줄에 있을 수 있습니다.</p>
    <div className="trace-source">
      {lines.slice(first,line+1).map((code,i)=><div key={i} className={"trace-line "+(first+i+1===line?"trace-active":"")}>
        <span className="trace-line-no">{first+i+1}</span><code>{code}</code>
      </div>)}
    </div>
    <fieldset className="trace-prediction"><legend>어느 단계에서 멈췄을까요?</legend>
      {["컴파일","실행"].map(label=><button key={label} aria-pressed={phase===label} onClick={()=>setPhase(label)}>{label}</button>)}
    </fieldset>
    {phase&&<div className="trace-explanation" role="status">
      <strong>{phase===info.phase?"예측 일치":"다시 확인하세요"} · {info.phase} 단계로 추정</strong>
      <p>{info.phase==="컴파일"?"javac가 코드 위치와 error를 표시했습니다. 먼저 첫 오류를 수정하고 다시 컴파일하세요.":
        "예외 호출 기록에서 Main.java가 처음 나타난 줄입니다. 호출한 메서드가 받은 값도 확인하세요."}</p>
      {problem&&<><p>{problem[1]}</p><p>{problem[2]}</p></>}
      <p>수정한 뒤 같은 예제를 다시 실행하고, 이전에 통과한 입력도 확인하세요.</p>
    </div>}
  </section>;
}
