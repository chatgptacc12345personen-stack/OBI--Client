import {it, expect} from "vitest";
import {DatabaseSync} from "node:sqlite";
// @ts-expect-error Worker JS
import {orders,receipt} from "../services/social-worker/src/orders.mjs";
function db(){
  const d=new DatabaseSync(":memory:");
  d.exec("CREATE TABLE pay (id TEXT, what TEXT, cents INTEGER, at INTEGER, code TEXT); CREATE TABLE code(hash TEXT, usedby TEXT); INSERT INTO code VALUES ('digest','player')");
  const insert=d.prepare("INSERT INTO pay VALUES (?, 't500', 499, ?, ?)");
  for(let i=0;i<22;i++)insert.run("cs_live_"+i,i,"SECRET");
  insert.run("cs_test_abc",23,"SECRET");
  insert.run("cs_live_pending",24,null);
  return { exec:(q:string,...args:any[])=>({toArray:()=>d.prepare(q).all(...args)}) };
}
it("separates incomplete orders and tests, returns only the account that redeemed the code",async()=>{
 const sql=db(),hash=async()=>"digest";
 const first=await orders(sql,hash,0,"live");
 expect(first.next).toBe(true);
 expect(first.rows).toHaveLength(20);
 expect(first.rows[0]).toMatchObject({redeemedBy:"player",test:false,confirmed:true});
 expect(JSON.stringify(first)).not.toMatch(/SECRET|cs_live_|digest/);
 expect((await orders(sql,hash,1,"live")).rows).toHaveLength(2);
 expect((await orders(sql,hash,0,"open")).rows).toMatchObject([{confirmed:false,redeemedBy:null}]);
 expect((await orders(sql,hash,0,"test")).rows).toMatchObject([{test:true}]);
});
it("checks session and amount before showing minimal billing details",async()=>{
 const sql=db(),body={currency:"eur",amount_subtotal:499,amount_total:594,id:"cs_live_0",payment_status:"paid",customer_details:{name:"Example",email:"a@example.com",address:"private"}};
 const query=(changes:object)=>receipt(sql,1,async()=>({ok:true,body:{...body,...changes}}));
 expect(await query({})).toEqual({paid:true,total:594,name:"Example",email:"a@example.com"});
 expect(await query({amount_subtotal:1})).toBeNull();
 expect(await query({id:"cs_test_abc"})).toBeNull();
 expect(await query({payment_status:"unpaid"})).toEqual({paid:false,expired:false});
});
