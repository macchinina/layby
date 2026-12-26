# Layby Premium for a time (5.2)

- `2026-12-26_premium_time_codes.sql` — the database change: codes with a length (`kind` forever / time / member,
  `days`, `starts_at`, `ends_at`, `bonus_days`), `premium_offers`, and the functions `redeem_premium2`,
  `premium_status`, `premium_offers`. `redeem_premium` (Layby up to 5.1) keeps working for codes without an end and
  answers `update` for the others.
- `test_premium.sql` — checks of the rules on a test database (days add up, 3 phones share one window, bonus days,
  old apps). `psql -v ON_ERROR_STOP=1 -f test_premium.sql` after the migration.
- `kofi-webhook/` — the Ko-fi webhook that creates the codes. `deno test --no-check --allow-env
  --import-map=test/import_map.json test/webhook_test.ts` from that folder runs it against an in-memory database.

The switch: while `premium_offers` is empty, Premium is €5 once, for good, as before. Adding rows (one per Ko-fi
shop product, `url` = its `ko-fi.com/s/<code>` link, plus one `member` row for the monthly membership) turns on
the offers in Layby 5.2+ and in the webhook.

Rules: a code starts when the first phone activates it; if that phone is still Premium, it starts when the current
time ends, with 3 bonus days on 1 month or 30 on 12 months. 12 months within 30 days of an end also gets 30 days.
A membership code gets 31 more days on every Ko-fi payment.
