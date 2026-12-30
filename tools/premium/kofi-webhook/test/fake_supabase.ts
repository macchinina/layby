// In-memory stand-in for supabase-js, enough for the webhook's queries. Tests only.
export const tables: Record<string, any[]> = { kofi_orders: [], premium_codes: [], premium_offers: [] };
const keys: Record<string, string> = { kofi_orders: "transaction_id", premium_codes: "code" };
class Q {
  f: ((r: any) => boolean)[] = []; op = "select"; val: any = null; ord: [string, boolean] | null = null; lim = 1e9;
  constructor(public t: string) {}
  select(_c?: string) { return this; }
  eq(k: string, v: any) { this.f.push((r) => r[k] === v); return this; }
  or(expr: string) { const parts = expr.split(",").map((p) => p.split(".")); this.f.push((r) => parts.some(([k, _op, v]) => String(r[k]) === v)); return this; }
  order(k: string, o: { ascending: boolean }) { this.ord = [k, o.ascending]; return this; }
  limit(n: number) { this.lim = n; return this; }
  insert(v: any) { this.op = "insert"; this.val = v; return this; }
  upsert(v: any) { this.op = "upsert"; this.val = v; return this; }
  update(v: any) { this.op = "update"; this.val = v; return this; }
  rows() { let r = tables[this.t].filter((x) => this.f.every((f) => f(x))); if (this.ord) { const [k, a] = this.ord; r = [...r].sort((x, y) => (x[k] < y[k] ? -1 : 1) * (a ? 1 : -1)); } return r.slice(0, this.lim); }
  run() {
    const T = tables[this.t]; const key = keys[this.t];
    if (this.op === "insert") { for (const v of [].concat(this.val)) { if (T.some((r) => r[key] === (v as any)[key])) return { error: { message: "dup" } }; T.push({ created_at: new Date().toISOString() + Math.random(), ...(this.t === "premium_codes" ? { revoked: false } : {}), ...(v as any) }); } return { error: null }; }
    if (this.op === "upsert") { const v = this.val; const ex = T.find((r) => r[key] === v[key]); if (ex) Object.assign(ex, v); else T.push({ ...v }); return { error: null }; }
    if (this.op === "update") { for (const r of this.rows()) Object.assign(r, this.val); return { error: null }; }
    return { data: this.rows(), error: null };
  }
  maybeSingle() { const r = this.run() as any; return Promise.resolve({ data: r.data?.[0] ?? null, error: null }); }
  then(res: any, rej: any) { return Promise.resolve(this.run()).then(res, rej); }
}
export function createClient(_u: string, _k: string) { return { from: (t: string) => new Q(t) }; }
