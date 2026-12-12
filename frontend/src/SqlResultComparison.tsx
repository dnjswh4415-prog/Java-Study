import React from "react";
type Row=(string|null)[];
type Cell=string|null|undefined;
export function formatCell(value:Cell){return value===undefined?"(셀 없음)":value===null?"NULL (SQL 값)":JSON.stringify(value);}
export function compareRows(actual:Row[],expected:Row[]){
 return Array.from({length:Math.max(actual.length,expected.length)},(_,i)=>{
  const a=actual[i],e=expected[i];
  const cells=Array.from({length:Math.max(a?.length||0,e?.length||0)},(_,j)=>({actual:a?.[j],expected:e?.[j],same:a?.[j]===e?.[j]}));
  return {position:i+1,actualPresent:!!a,expectedPresent:!!e,cells,same:!!a&&!!e&&a.length===e.length&&cells.every(c=>c.same)};
 });
}
export function SqlResultComparison({actual,expected}:{actual:Row[];expected:Row[]}){
 const rows=compareRows(actual,expected),equal=rows.every(r=>r.same),shown=rows.slice(0,100);
 return <section className="visual-concept-library"><h4>공개 데이터 실제 결과 비교</h4><p><strong>{equal?"공개 결과 일치":"공개 결과 불일치"}</strong> · 실제 {actual.length}행 / 기대 {expected.length}행 · 위치별 비교 (정렬 순서 포함). 전체 제출의 비공개 결과는 여기서 알 수 없습니다.</p>
 {shown.length>0?<div className="sql-result-scroll"><table className="sql-result-comparison"><thead><tr><th scope="col">행 위치</th><th scope="col">실제 셀</th><th scope="col">기대 셀</th><th scope="col">비교</th></tr></thead><tbody>{shown.map(r=><tr key={r.position}><th scope="row">{r.position}</th><td>{!r.actualPresent?"(행 없음)":r.cells.map((c,i)=><span className={!c.same?"sql-cell-diff":""} key={i}>{i+1}: {formatCell(c.actual)}</span>)}</td><td>{!r.expectedPresent?"(행 없음)":r.cells.map((c,i)=><span className={!c.same?"sql-cell-diff":""} key={i}>{i+1}: {formatCell(c.expected)}</span>)}</td><td>{r.same?"일치":!r.actualPresent?"실제 행 누락":!r.expectedPresent?"추가 실제 행":"값·열 차이"}</td></tr>)}</tbody></table></div>:<p>두 공개 결과 모두 빈 배열입니다.</p>}
 {rows.length>shown.length&&<p>처음 100행만 표에 표시합니다. 전체 공개 JSON은 아래에서 확인하세요.</p>}
 <p className="muted">문자열은 따옴표로 표시하고 SQL NULL, 셀 없음, 행 없음을 구분합니다. 위치별 차이는 JOIN, WHERE, ORDER BY 등 원인 가설을 점검하기 위한 자료이며 오류 원인 자체는 아닙니다.</p></section>;
}
