export function PredictionCode({example}:{example?:string|null}){
 if(!example)return null;
 return <figure style={{marginInline:0}}>
  <figcaption>예측할 Java 코드 · 선언과 호출을 발췌했습니다. 실행 전에 값을 따라가세요.</figcaption>
  <pre aria-label="예측할 Java 코드"><code>{example}</code></pre>
 </figure>;
}
