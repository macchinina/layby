// Ko-fi payment webhook → Layby Premium codes.
// Ko-fi POSTs form data with one field, "data", holding JSON.
//
// Before the switch (premium_offers empty) it works as before: a Shop Order for the Layby Premium product, or a
// one-time tip, of at least MIN_EUR creates a Premium code that lasts for good.
// After the switch (active rows in premium_offers, from Layby 5.2):
//   - a Shop Order for an offer's product (ko-fi.com/s/<code> in its url) creates a code for that offer's days;
//     the old KOFI_ITEM product (€5, linked from 5.0/5.1) sells the new plans: the longest one its price covers;
//   - a one-time tip gives the longest time offer it covers (e.g. €25 → 12 months, €3 → 1 month);
//   - a Ko-fi Membership payment ("Subscription") of at least the member offer's price creates a code on the first
//     payment and adds the offer's days to the same code on every later one. The member is recognised by a SHA-256
//     fingerprint of their Ko-fi email; the email itself is never stored.
// Secrets (Supabase › Edge Functions › Secrets, never in the app or repo):
//   KOFI_TOKEN, RESEND_API_KEY, MAIL_FROM. Optional: KOFI_ITEM, MIN_EUR (default 5), TIPS_UNLOCK ("0" = tips off).
import { createClient } from "jsr:@supabase/supabase-js@2";

const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
const ok = (msg = "ok") => { console.log("kofi-webhook:", msg); return new Response(msg, { status: 200 }); };

type Offer = { id: string; kind: "time" | "member"; days: number; amount: number; url: string };
type Grant = { kind: "forever" | "time" | "member"; days: number | null };

function newCode(): string {
  const b = crypto.getRandomValues(new Uint8Array(6));
  const hex = Array.from(b, (x) => x.toString(16).padStart(2, "0")).join("").toUpperCase();
  return `LAYBY-${hex.slice(0, 4)}-${hex.slice(4, 8)}-${hex.slice(8, 12)}`;
}

async function sha256(s: string): Promise<string> {
  const d = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s));
  return Array.from(new Uint8Array(d), (x) => x.toString(16).padStart(2, "0")).join("");
}

/** The direct link code in a Ko-fi shop url (ko-fi.com/s/<code>), or "". */
const linkCode = (url: string) => (url.match(/\/s\/([A-Za-z0-9]+)/)?.[1] ?? "");

/** How long a code lasts, in both languages. */
function length(g: Grant): [string, string] {
  if (g.kind === "forever") return ["It lasts for good", "Vale per sempre"];
  if (g.kind === "member") return ["Your monthly membership adds a month on every payment, to the same code", "La tua iscrizione mensile aggiunge un mese a ogni pagamento, sullo stesso codice"];
  const d = g.days ?? 0;
  if (d >= 365 && d % 365 === 0) return [d === 365 ? "It lasts 12 months" : `It lasts ${d / 365} years`, d === 365 ? "Vale 12 mesi" : `Vale ${d / 365} anni`];
  if (d >= 28 && d <= 31) return ["It lasts 1 month", "Vale 1 mese"];
  return [`It lasts ${d} days`, `Vale ${d} giorni`];
}

function mail(codes: string[], g: Grant): { subject: string; text: string } {
  const list = codes.join("\n");
  const [en, it] = length(g);
  const timed = g.kind !== "forever";
  return {
    subject: "Your Layby Premium code",
    text:
      `Thank you for supporting Layby!\n\nYour Premium code:\n${list}\n\n${en}, from the day you activate it. ` +
      `Open Layby on your phone › Premium, enter the code and tap Activate. It works on up to 3 of your phones.` +
      (timed ? ` It needs Layby 5.2 or newer. If Premium is still on when you activate it, the new time starts when the old one ends.` : "") +
      `\n\n---\n\nGrazie per aver sostenuto Layby!\n\nIl tuo codice Premium:\n${list}\n\n${it}, dal giorno in cui lo attivi. ` +
      `Apri Layby sul telefono › Premium, inserisci il codice e tocca Attiva. Vale su un massimo di 3 tuoi telefoni.` +
      (timed ? ` Serve Layby 5.2 o più recente. Se Premium è ancora attivo quando lo attivi, il nuovo periodo parte quando finisce quello vecchio.` : "") +
      `\n\nIf something doesn't work, write to support@getlayby.com. / Se qualcosa non va, scrivi a support@getlayby.com.`,
  };
}

function extended(days: number): { subject: string; text: string } {
  return {
    subject: "Layby Premium: one more month",
    text:
      `Thank you! Your Ko-fi membership payment arrived and your Layby Premium code has ${days} more days. ` +
      `Nothing to do: Layby picks it up by itself within a day.\n\n---\n\n` +
      `Grazie! Il pagamento della tua iscrizione Ko-fi è arrivato e il tuo codice Layby Premium ha ${days} giorni in più. ` +
      `Non devi fare nulla: Layby lo vede da solo entro un giorno.\n\nsupport@getlayby.com`,
  };
}

async function send(tx: string, to: string, m: { subject: string; text: string }): Promise<{ sent: boolean; note: string }> {
  const key = Deno.env.get("RESEND_API_KEY");
  const from = Deno.env.get("MAIL_FROM");
  if (!to || !key || !from) return { sent: false, note: `email not sent: missing ${!to ? "address" : "mail settings"}` };
  const r = await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: { Authorization: `Bearer ${key}`, "Content-Type": "application/json", "Idempotency-Key": `kofi-${tx}` },
    body: JSON.stringify({ from, to: [to], reply_to: "support@getlayby.com", subject: m.subject, text: m.text }),
  });
  return { sent: r.ok, note: r.ok ? "sent" : `resend ${r.status}` };
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return new Response("method", { status: 405 });
  let d: any;
  try {
    const form = await req.formData();
    d = JSON.parse(String(form.get("data") ?? ""));
  } catch {
    console.log("kofi-webhook: bad request");
    return new Response("bad request", { status: 400 });
  }
  const token = (Deno.env.get("KOFI_TOKEN") ?? "").trim();
  const sent = String(d?.verification_token ?? "").trim();
  if (!token || sent !== token) {
    console.log(`kofi-webhook: forbidden (token set: ${token.length > 0}, lengths ${token.length}/${sent.length}, type ${d?.type})`);
    return new Response("forbidden", { status: 403 });
  }

  const tx = String(d.kofi_transaction_id ?? "");
  if (!tx) return new Response("no transaction", { status: 400 });
  const { data: seen } = await db.from("kofi_orders").select("transaction_id, codes, email_sent").eq("transaction_id", tx).maybeSingle();
  if (seen?.email_sent) return ok("already done");

  // Active offers are the plans on sale to everyone (from the switch). Beta offers (6.0 beta, before the switch) are sold
  // only by their own Ko-fi links and the membership; tips and the old €5 link keep working as before the switch.
  // From 6.0.0-beta3 the switch comes by itself: an offer is on sale from its starts_at (midnight 1 January, Rome),
  // judged by when Ko-fi says the payment was made, so a 31 December payment that reaches us late keeps Premium for good.
  const paidAt = Date.parse(String(d.timestamp ?? "")) || Date.now();
  const { data: offerRows } = await db.from("premium_offers").select("id, kind, days, amount, url, active, beta, starts_at");
  const all: (Offer & { active: boolean })[] = (offerRows ?? [])
    .map((o: any) => ({ ...o, amount: Number(o.amount),
      active: o.active === true || (o.starts_at != null && Date.parse(o.starts_at) <= paidAt) }))
    .filter((o: any) => o.active || o.beta === true);
  const offers: Offer[] = all.filter((o) => o.active);
  const switched = offers.length > 0;

  const amount = Number(d.amount);
  const currency = String(d.currency ?? "").toUpperCase();
  const minEur = Number(Deno.env.get("MIN_EUR") ?? "5");
  // About one euro in each accepted currency. Other currencies are logged and skipped.
  const rate: Record<string, number> = { EUR: 1, USD: 1, GBP: 0.85, CHF: 1, CAD: 1.5, AUD: 1.6, NZD: 1.8, SEK: 11, NOK: 11, DKK: 7.4, PLN: 4.3 };
  const fx = rate[currency];
  const eur = fx ? amount / fx : NaN;
  const to = String(d.email ?? "").trim();

  // ---- Ko-fi Membership (monthly, renews by itself) ----
  if (d.type === "Subscription") {
    const member = all.find((o) => o.kind === "member");
    if (!member) return ok("ignored: membership (no member offer)");
    if (!(eur >= member.amount * 0.98)) {
      await db.from("kofi_orders").upsert({ transaction_id: tx, amount, currency, note: "below minimum (Subscription)" });
      return ok("ignored: membership below minimum");
    }
    if (!to) return ok("ignored: membership without email");
    const key = await sha256("layby-member:" + to.toLowerCase());
    const { data: mine } = await db.from("premium_codes").select("code, note, days, starts_at, ends_at")
      .eq("member_key", key).eq("kind", "member").eq("revoked", false).order("created_at", { ascending: false }).limit(1).maybeSingle();
    // A revoked (refunded) membership code is never extended: a new subscription after a refund gets a new code.
    if (mine && mine.note !== `member ${tx}`) {
      // A later payment: the same code gets the offer's days more (once per Ko-fi transaction, even if Ko-fi retries).
      if (!seen) {
        const upd = mine.starts_at
          ? { ends_at: new Date(Math.max(Date.parse(mine.ends_at), Date.now()) + member.days * 86_400_000).toISOString() }
          : { days: (mine.days ?? 0) + member.days };
        const u = await db.from("premium_codes").update(upd).eq("code", mine.code);
        if (u.error) { console.log("kofi-webhook: db error", u.error.message); return new Response("db", { status: 500 }); }
        await db.from("kofi_orders").upsert({ transaction_id: tx, amount, currency, codes: [mine.code], note: "Subscription renewal" });
      }
      const r = await send(tx, to, extended(member.days));
      await db.from("kofi_orders").update({ email_sent: r.sent, note: r.sent ? "Subscription renewal" : r.note }).eq("transaction_id", tx);
      return ok(`membership extended (${r.note})`);
    }
    let codes: string[] = seen?.codes ?? [];
    // A retry after the code was saved but not the order: the same code, never a second one.
    if (codes.length === 0 && mine && mine.note === `member ${tx}`) codes = [mine.code];
    if (codes.length === 0) {
      codes = [newCode()];
      const ins = await db.from("premium_codes").insert({ code: codes[0], note: `member ${tx}`, max_devices: 3, kind: "member", days: member.days, member_key: key });
      if (ins.error) { console.log("kofi-webhook: db error", ins.error.message); return new Response("db", { status: 500 }); }
      await db.from("kofi_orders").upsert({ transaction_id: tx, amount, currency, codes, note: "Subscription" });
    }
    const r = await send(tx, to, mail(codes, { kind: "member", days: member.days }));
    await db.from("kofi_orders").update({ email_sent: r.sent, note: r.sent ? "Subscription" : r.note }).eq("transaction_id", tx);
    return ok(`membership code (${r.note})`);
  }

  // ---- Shop orders and one-time tips ----
  const tipsOn = (Deno.env.get("TIPS_UNLOCK") ?? "1").trim() !== "0";
  const grants: Grant[] = [];
  let needEur = 0;
  if (d.type === "Donation") {
    if (!tipsOn) return ok("ignored: tip (tips off)");
    if (d.is_subscription_payment) return ok("ignored: recurring tip");
    if (switched) {
      const best = offers.filter((o) => o.kind === "time" && eur >= o.amount * 0.98).sort((a, b) => b.days - a.days)[0];
      if (best) { grants.push({ kind: "time", days: best.days }); needEur = best.amount * 0.98; }
    } else { grants.push({ kind: "forever", days: null }); needEur = minEur; }
  } else if (d.type === "Shop Order") {
    const legacy = (Deno.env.get("KOFI_ITEM") ?? "").trim();
    const items: any[] = Array.isArray(d.shop_items) ? d.shop_items : [];
    for (const i of items) {
      const lc = String(i?.direct_link_code ?? "");
      const q = Math.min(10, Math.max(1, Number(i?.quantity) || 1));
      const offer = all.find((o) => o.kind === "time" && linkCode(o.url) === lc && lc !== "");
      if (offer) { for (let k = 0; k < q; k++) grants.push({ kind: "time", days: offer.days }); needEur += offer.amount * 0.98 * q; }
      else if (!legacy || lc === legacy) {
        if (!switched) { for (let k = 0; k < q; k++) grants.push({ kind: "forever", days: null }); needEur += minEur * q; }
        else {
          // From the switch the old link (in 5.0/5.1 and old pages) sells the new plans: what was paid buys the longest one it covers.
          const each = eur / q;
          const best = offers.filter((o) => o.kind === "time" && each >= o.amount * 0.98).sort((a, b) => b.days - a.days)[0];
          if (best) { for (let k = 0; k < q; k++) grants.push({ kind: "time", days: best.days }); needEur += best.amount * 0.98 * q; }
        }
      }
    }
    if (grants.length === 0) return ok(`ignored: other product (got ${items.map((i) => i?.direct_link_code).join(",") || "none"})`);
    grants.splice(10);
  } else {
    return ok(`ignored: ${d.type}`);
  }
  if (grants.length === 0 || !(eur >= needEur)) {
    await db.from("kofi_orders").upsert({ transaction_id: tx, amount, currency, note: `below minimum (${d.type})` });
    return ok(`ignored: below minimum (${d.type})`);
  }

  let codes: string[] = seen?.codes ?? [];
  const kind = d.type === "Donation" ? "tip" : "kofi";
  if (codes.length === 0) {
    // A retry after the codes were saved but not the order: the same codes, never new ones.
    const { data: made } = await db.from("premium_codes").select("code").eq("note", `${kind} ${tx}`);
    if (made && made.length > 0) codes = made.map((m: any) => m.code);
  }
  if (codes.length === 0) {
    codes = grants.map(newCode);
    const ins = await db.from("premium_codes").insert(codes.map((code, k) => ({
      code, note: `${kind} ${tx}`, max_devices: 3, kind: grants[k].kind, days: grants[k].days,
    })));
    if (ins.error) { console.log("kofi-webhook: db error", ins.error.message); return new Response("db", { status: 500 }); } // Ko-fi retries
    await db.from("kofi_orders").upsert({ transaction_id: tx, amount, currency, codes, note: d.type });
  }
  // One email; if an order mixes lengths, the first code's length is described and every code is listed.
  const r = await send(tx, to, mail(codes, grants[0]));
  await db.from("kofi_orders").update({ email_sent: r.sent, note: r.sent ? d.type : r.note }).eq("transaction_id", tx);
  return ok(r.sent ? `sent (${d.type})` : `codes created, ${r.note}`);
});
