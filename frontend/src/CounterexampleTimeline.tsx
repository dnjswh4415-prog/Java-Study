type Props={
 id:string;input:string;expected:string;
 reference:string|null;candidate:string|null;
 predictionCorrect:boolean|null;counterexampleFound:boolean|null;
};

// Match Scanner's default javaWhitespace token boundaries, including control separators.
const whitespace=/[\u0009-\u000d\u001c-\u0020\u1680\u2000-\u2006\u2008-\u200a\u2028\u2029\u205f\u3000]+/;
function realLines(text:string,n:number){
 const lines=text.replaceAll("\r\n","\n").split("\n");
 if(lines.length!==n+1||!/^\d+ \d+$/.test(lines[n]))return null;
 if(!lines.slice(0,n).every(line=>["OK","REJECT","REPLAY","CONFLICT"].includes(line)))return null;
 return lines;
}

export function CounterexampleTimeline({id,input,expected,reference,candidate,predictionCorrect,counterexampleFound}:Props){
 if(!reference||!candidate||predictionCorrect==null||counterexampleFound==null)return null;
 const wallet=id==="wallet-key";
 if(!wallet&&id!=="job-state")return null;
 const tokens=input.split(whitespace).filter(Boolean);
 const header=wallet?3:1;
 const n=Number(tokens[header-1]);
 if(!Number.isInteger(n)||n<0||n>100||tokens.length!==header+n*3)return null;
 const a=realLines(reference,n),b=realLines(candidate,n);
 if(!a||!b||counterexampleFound!==(reference!==candidate))return null;
 const guessed=expected.replaceAll("\r\n","\n").split("\n");
 const first=a.findIndex((line,i)=>line!==b[i]);
 const divergence=first>=0&&first<n;
 const request=(i:number)=>tokens.slice(header+i*3,header+i*3+3).join(" ");
 const keyAt=(i:number)=>tokens[header+i*3+(wallet?0:1)];
 const relevant=a.slice(0,first).map((_,i)=>i).filter(i=>divergence&&keyAt(i)===keyAt(first));
 const focus=new Set([...relevant,first,n]);
 const lineLabel=(i:number)=>i===n?(wallet?"최종 잔액 A B":"할당 수 · 완료 수"):(i+1)+"번 "+request(i);
 const comparison=(indices:number[],label:string)=>{
  return <table aria-label={label} className="sql-result-comparison">
   <thead><tr><th>요청 순서</th><th>참고 출력</th><th>결함 출력</th></tr></thead>
   <tbody>{indices.map(i=><tr key={i}>
    <th scope="row">{lineLabel(i)}</th><td>{a[i]}</td>
    <td className={a[i]===b[i]?"":"sql-cell-diff"}>{b[i]}</td>
   </tr>)}</tbody>
  </table>;
 }
 return <section aria-label="반례의 첫 출력 차이">
  <h3>{divergence?(first+1)+"번 요청에서 처음 달라집니다":first===n?"마지막 집계에서 처음 달라집니다":"두 프로그램의 출력이 같습니다"}</h3>
  {!predictionCorrect&&<p>요구사항 기준 예측이 참고 출력과 다릅니다. {guessed.length!==n+1?
    "요청마다 한 줄과 마지막 집계 한 줄을 작성했는지 확인하세요.":"예측한 각 줄의 값과 공백을 다시 확인하세요."}</p>}
  {divergence?<><p>{wallet?"같은 키":"같은 작업 ID"}의 앞선 요청과 첫 차이, 최종 결과를 모았습니다.</p>
   {comparison([...focus],"첫 차이와 관련 요청")}
   <p>{wallet?"이 키로 처음 성공한 요청의 출발 지갑과 금액을 비교하세요. 같은 키만으로 같은 요청이라고 판단하면 어떤 응답이 틀릴까요?":
    "작업이 완료된 뒤 소유자 목록에서 사라졌습니다. 미할당과 완료를 구별하려면 어떤 기록을 함께 확인해야 할까요?"}</p>
   <p>{a[n]===b[n]?"최종 집계가 같아도 요청별 응답은 다릅니다. 중간 응답도 테스트에 포함하세요.":
    "마지막 집계까지 달라졌습니다. 첫 차이 이후의 요청을 한 줄씩 제거해도 결함이 보이는지 예측하세요."}</p>
  </>:first<0&&<p>{n===0?"요청이 없어 초기 집계만 비교했습니다.":"이 입력에서는 차이를 찾지 못했습니다."} 같은 ID를 다시 사용할 때 앞선 성공이나 실패가 다음 응답에 어떤 영향을 주는지 생각해 보세요.</p>}
  <details><summary>전체 요청별 출력 비교</summary>{comparison(a.map((_,i)=>i),"전체 요청")}</details>
  <small>고정 프로그램의 출력 줄을 입력 순서와 연결했습니다. 내부 변수나 메모리 상태를 측정하지 않았습니다.</small>
 </section>;
}
