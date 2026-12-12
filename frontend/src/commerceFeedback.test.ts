import {it,expect} from "vitest";
import {compareFiles,sourceSize,failureHint,caseHints} from "./commerceFeedback";
it("classifies file additions, deletions and modifications without mutating inputs",()=>{
 const before={"A.java":"old","B.java":"removed","D.java":"same"};
 const after={"A.java":"new","C.java":"added","D.java":"same"};
 expect(compareFiles(before,after)).toEqual([{name:"A.java",kind:"modified"},{name:"B.java",kind:"deleted"},{name:"C.java",kind:"added"},{name:"D.java",kind:"unchanged"}]);
 expect(before["A.java"]).toBe("old");expect(after["A.java"]).toBe("new");
});
it("enforces UTF-8 bytes rather than character count and rejects empty or unsafe files",()=>{
 expect(sourceSize({"A.java":"가".repeat(5334)}).valid).toBe(false);
 expect(sourceSize({"A.java":"가".repeat(5333)}).valid).toBe(true);
 expect(sourceSize({"A.java":"  "}).valid).toBe(false);
 expect(sourceSize({"../A.java":"code"}).valid).toBe(false);
 expect(sourceSize(Object.fromEntries(Array.from({length:8},(_,i)=>["A"+i+".java","x".repeat(16000)]))).valid).toBe(false);
});
it("maps all 34 known contracts to stage and concept with no fabricated unknown hint",()=>{
 expect(Object.values(caseHints).filter(x=>x.stage===1)).toHaveLength(5);
 expect(Object.values(caseHints).filter(x=>x.stage===2)).toHaveLength(6);
 expect(Object.values(caseHints).filter(x=>x.stage===3)).toHaveLength(7);
 expect(Object.values(caseHints).filter(x=>x.stage===4)).toHaveLength(8);
 expect(Object.values(caseHints).filter(x=>x.stage===5)).toHaveLength(8);
 expect(failureHint("sameKeyConcurrentRequestsCreateExactlyOneOrder")?.href).toBe("#/spring/transaction");
 expect(failureHint("insufficientSecondItemRollsBackFirstDeduction")?.href).toBe("#/spring/transaction");
 expect(failureHint("modifiedSignatureIsRejected")?.href).toBe("#/spring/security");
 expect(failureHint("unknown")).toBeUndefined();
 expect(failureHint("constructor")).toBeUndefined();
});
