export type Frame={line:number;method:string;locals:string};
type Instance={id:string;type:string;fields:Record<string,string>};
export type Heap={observed:boolean;limited:boolean;objects:Instance[]};

// Align from the caller end so a constructor frame does not hide a change in main.
function bindings(frames:Frame[]){
 return frames.flatMap((frame,i)=>frame.locals.split(", ").flatMap(item=>{
  const match=/^([^=]+)=(O\d+|null)$/.exec(item);
  if(!match)return [];
  const name=frame.method+"."+match[1];
  return [{name,id:match[2],depth:frames.length-i}];
 }));
}

type Props={stack:Frame[];previousStack?:Frame[];heap?:Heap;previous?:Heap};
export function LearnerHeap({stack,previousStack,heap,previous}:Props){
 if(!heap?.observed)return <p className="muted">이 기록에는 필드 정보가 없습니다. 추적 이미지를 다시 빌드하면 객체 필드도 볼 수 있습니다.</p>;
 const current=bindings(stack),prior=bindings(previousStack??[]);
 const switches=current.flatMap(binding=>{
  const old=prior.find(p=>p.name===binding.name&&p.depth===binding.depth);
  if(!old||old.id===binding.id)return [];
  return [<p key={binding.depth+":"+binding.name} className="trace-field-changed">
   참조 변화 · {binding.name} · {old.id} → {binding.id}
  </p>];
 });
 return <section aria-label="내 코드의 객체와 참조">
  <h4>Heap · 관찰한 객체</h4>
  {switches}
  {!heap.objects.length&&<p>현재 보이는 변수에서 확인한 사용자 정의 객체가 없습니다.</p>}
  {heap.objects.map(object=>{
   const before=previous?.objects.find(o=>o.id===object.id);
   const incoming=current.filter(b=>b.id===object.id).map(b=>b.name);
   for(const owner of heap.objects){
    for(const [field,value] of Object.entries(owner.fields)){
     if(value===object.id)incoming.push(owner.id+"."+field);
    }
   }
   return <article key={object.id} className={"memory-object "+object.id} aria-label={object.id+" 객체"}>
    <strong>{object.id} · {object.type}</strong>
    {incoming.length>0&&<p>이 객체를 참조 · {incoming.join(", ")}</p>}
    {Object.keys(object.fields).length===0&&<p>표시할 인스턴스 필드가 없습니다.</p>}
    <dl className="trace-vars">{Object.entries(object.fields).map(([field,value])=>{
     const old=before&&Object.hasOwn(before.fields,field)?before.fields[field]:undefined;
     const changed=old!==undefined&&old!==value;
     return <div key={field} className={changed?"trace-field-changed":""}>
      <dt>{field}</dt>
      <dd>{changed?<>{old} → <strong>{value}</strong></>:value}</dd>
     </div>;
    })}</dl>
   </article>;
  })}
  {heap.limited&&<p>표시 한도에 도달해 일부 객체 또는 필드를 생략했습니다.</p>}
  <small>화살표는 직전 중단점에서 현재까지의 변화입니다. 객체가 목록에서 사라져도 메모리 해제를 뜻하지 않습니다.</small>
 </section>;
}
