// deno test --allow-env --import-map=test/import_map.json test/webhook_test.ts  (from the kofi-webhook folder)
import { tables } from "./fake_supabase.ts";
Deno.env.set("SUPABASE_URL", "x"); Deno.env.set("SUPABASE_SERVICE_ROLE_KEY", "x");
Deno.env.set("KOFI_TOKEN", "tok"); Deno.env.set("RESEND_API_KEY", "k"); Deno.env.set("MAIL_FROM", "Layby <a@b.c>");
Deno.env.set("KOFI_ITEM", "4e071f731c");
let handler: (r: Request) => Promise<Response>;
(Deno as any).serve = (h: any) => { handler = h; };
const mails: any[] = [];
globalThis.fetch = (async (_u: any, init: any) => { mails.push(JSON.parse(init.body)); return new Response("{}", { status: 200 }); }) as any;
await import("../index.ts");

function check(c: boolean, what: string) { if (!c) throw new Error("FAIL " + what); console.log("ok ", what); }
let n = 0;
async function post(d: any) {
  const f = new FormData(); f.set("data", JSON.stringify({ verification_token: "tok", email: "Pat@Example.com", currency: "EUR", kofi_transaction_id: d.tx ?? "tx" + (++n), ...d }));
  return (await handler(new Request("http://x", { method: "POST", body: f }))).text();
}
const codes = () => tables.premium_codes;

Deno.test("Premium webhook", async () => {
  // before the switch: same as today
  check((await post({ type: "Shop Order", amount: "5", shop_items: [{ direct_link_code: "4e071f731c", quantity: 1 }] })).startsWith("sent"), "old product sends");
  check(codes().at(-1).kind === "forever", "old product = forever");
  check((await post({ type: "Donation", amount: "5" })).startsWith("sent") && codes().at(-1).kind === "forever", "tip 5 = forever before switch");
  check((await post({ type: "Subscription", amount: "3", is_subscription_payment: true })).startsWith("ignored"), "membership ignored before switch");
  check((await post({ type: "Donation", amount: "4" })).includes("below"), "tip 4 refused before switch");

  // 6.0 beta, before the switch: beta offers sell through their own links only; everything else unchanged
  tables.premium_offers.push(
    { id: "bm", kind: "time", days: 31, amount: 3, url: "https://ko-fi.com/s/month1", active: false, beta: true },
    { id: "bmem", kind: "member", days: 31, amount: 3, url: "https://ko-fi.com/macchinina/tiers", active: false, beta: true });
  await post({ type: "Shop Order", amount: "3", shop_items: [{ direct_link_code: "month1", quantity: 1 }] });
  check(codes().at(-1).kind === "time" && codes().at(-1).days === 31, "beta: month product = 31 days");
  await post({ type: "Shop Order", amount: "5", shop_items: [{ direct_link_code: "4e071f731c", quantity: 1 }] });
  check(codes().at(-1).kind === "forever", "beta: old €5 link still forever");
  await post({ type: "Donation", amount: "5" }); check(codes().at(-1).kind === "forever", "beta: tip 5 still forever");
  check((await post({ tx: "bmem1", type: "Subscription", amount: "3", is_subscription_payment: true, is_first_subscription_payment: true })).startsWith("membership code"), "beta: membership works");
  tables.premium_offers.length = 0;
  tables.premium_codes = tables.premium_codes.filter((c: any) => c.kind !== "member");

  // 6.0.0-beta3: the switch by time, judged by the payment time
  tables.premium_offers.push({ id: "t1", kind: "time", days: 31, amount: 3, url: "https://ko-fi.com/s/month1", active: false, starts_at: "2027-01-01T00:00:00+01:00" });
  await post({ type: "Shop Order", amount: "5", timestamp: "2026-12-31T22:58:00Z", shop_items: [{ direct_link_code: "4e071f731c", quantity: 1 }] });
  check(codes().at(-1).kind === "forever", "time switch: paid 31 Dec 23:58 Rome, arrives late = for good");
  await post({ type: "Shop Order", amount: "5", timestamp: "2026-12-31T23:01:00Z", shop_items: [{ direct_link_code: "4e071f731c", quantity: 1 }] });
  check(codes().at(-1).kind === "time" && codes().at(-1).days === 31, "time switch: paid 1 Jan 00:01 Rome = 1 month");
  tables.premium_offers.length = 0;

  // the switch
  tables.premium_offers.push(
    { id: "m", kind: "time", days: 31, amount: 3, url: "https://ko-fi.com/s/month1", active: true },
    { id: "y", kind: "time", days: 365, amount: 25, url: "https://ko-fi.com/s/year12", active: true },
    { id: "mem", kind: "member", days: 31, amount: 3, url: "https://ko-fi.com/macchinina/tiers", active: true });
  await post({ type: "Shop Order", amount: "3", shop_items: [{ direct_link_code: "month1", quantity: 1 }] });
  check(codes().at(-1).kind === "time" && codes().at(-1).days === 31, "month product = 31 days");
  check(mails.at(-1).text.includes("It lasts 1 month") && mails.at(-1).text.includes("Layby 5.2"), "month email text");
  await post({ type: "Shop Order", amount: "50", shop_items: [{ direct_link_code: "year12", quantity: 2 }] });
  check(codes().slice(-2).every((c: any) => c.days === 365), "2 × year = two 365-day codes");
  check((await post({ type: "Shop Order", amount: "20", shop_items: [{ direct_link_code: "year12", quantity: 1 }] })).includes("below"), "year below price refused");
  await post({ type: "Shop Order", amount: "5", shop_items: [{ direct_link_code: "4e071f731c", quantity: 1 }] });
  check(codes().at(-1).kind === "time" && codes().at(-1).days === 31, "old €5 link after the switch = 1 month, never forever");
  await post({ type: "Donation", amount: "25" }); check(codes().at(-1).days === 365, "tip 25 = 12 months");
  await post({ type: "Donation", amount: "10" }); check(codes().at(-1).days === 31, "tip 10 = 1 month");
  check((await post({ type: "Donation", amount: "2" })).includes("below"), "tip 2 refused");
  await post({ type: "Donation", amount: "30", currency: "USD" }); check(codes().at(-1).days === 365, "tip $30 = 12 months");

  // membership
  const before = codes().length;
  check((await post({ tx: "mem1", type: "Subscription", amount: "3", is_subscription_payment: true, is_first_subscription_payment: true })).startsWith("membership code"), "first membership payment");
  const mc = codes().at(-1);
  check(mc.kind === "member" && mc.days === 31 && !!mc.member_key && !JSON.stringify(mc).includes("xample"), "member code, email not stored");
  check((await post({ tx: "mem1", type: "Subscription", amount: "3" })) === "already done", "Ko-fi retry: nothing new");
  await post({ tx: "mem2", type: "Subscription", amount: "3", email: "pat@example.com" });
  check(codes().length === before + 1 && mc.days === 62, "renewal before activation: same code, 62 days");
  check(mails.at(-1).subject.includes("one more month"), "renewal email");
  // activated: ends_at moves
  mc.starts_at = new Date().toISOString(); mc.ends_at = new Date(Date.now() + 10 * 86_400_000).toISOString();
  await post({ tx: "mem3", type: "Subscription", amount: "3" });
  const left = (Date.parse(mc.ends_at) - Date.now()) / 86_400_000;
  check(left > 40.9 && left < 41.1, "renewal after activation: +31 days on the end date");
  // a renewal Ko-fi sends twice, the first time with the email failing
  globalThis.fetch = (async () => new Response("x", { status: 500 })) as any;
  await post({ tx: "mem4", type: "Subscription", amount: "3" });
  const e1 = Date.parse(mc.ends_at);
  globalThis.fetch = (async (_u: any, init: any) => { mails.push(JSON.parse(init.body)); return new Response("{}", { status: 200 }); }) as any;
  await post({ tx: "mem4", type: "Subscription", amount: "3" });
  check(Date.parse(mc.ends_at) === e1, "retried renewal adds the days once");
  check((await post({ type: "Subscription", amount: "1" })).includes("below"), "membership below price refused");
  // refunded member subscribes again: a new working code, the revoked one stays dead
  mc.revoked = true; const dead = mc.ends_at;
  check((await post({ tx: "mem5", type: "Subscription", amount: "3" })).startsWith("membership code"), "after a refund: new membership code");
  check(mc.ends_at === dead && codes().at(-1).revoked === false && codes().at(-1).code !== mc.code, "revoked code not extended");
  await post({ tx: "mem6", type: "Subscription", amount: "3" });
  check(codes().at(-1).days === 62, "next payment extends the new code");
  // retry after the code was saved but the order wasn't: no second code
  const n0 = codes().length;
  await post({ tx: "lost1", type: "Donation", amount: "10" });
  const saved = tables.kofi_orders.find((o: any) => o.transaction_id === "lost1"); tables.kofi_orders.splice(tables.kofi_orders.indexOf(saved), 1);
  await post({ tx: "lost1", type: "Donation", amount: "10" });
  check(codes().length === n0 + 1, "lost order row: Ko-fi retry reuses the code");
  await post({ tx: "lostm", type: "Subscription", amount: "3", email: "new@example.com" });
  const sm = tables.kofi_orders.find((o: any) => o.transaction_id === "lostm"); tables.kofi_orders.splice(tables.kofi_orders.indexOf(sm), 1);
  await post({ tx: "lostm", type: "Subscription", amount: "3", email: "new@example.com" });
  check(codes().length === n0 + 2, "lost order row: membership retry reuses the code");
  await post({ type: "Shop Order", amount: "25", shop_items: [{ direct_link_code: "4e071f731c", quantity: 1 }] });
  check(codes().at(-1).days === 365, "old link paid €25 = 12 months");
  check((await post({ type: "Commission", amount: "50" })).startsWith("ignored"), "commission ignored");
  const f = new FormData(); f.set("data", JSON.stringify({ verification_token: "bad" }));
  check((await handler(new Request("http://x", { method: "POST", body: f }))).status === 403, "bad token 403");
});
