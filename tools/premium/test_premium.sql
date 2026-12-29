-- Prove delle regole Premium a tempo. Uso: psql -v ON_ERROR_STOP=1 -f test_premium.sql (su un database di prova).
\set QUIET on
create or replace function pg_temp.check(ok boolean, what text) returns void language plpgsql as $$
begin if not coalesce(ok, false) then raise exception 'FAIL: %', what; end if; raise notice 'ok  %', what; end $$;

insert into premium_codes(code, note) values ('LAYBY-OLD1-0000-0001', 'test');
insert into premium_codes(code, note, kind, days) values
  ('LAYBY-MON1-0000-0001', 'test', 'time', 31), ('LAYBY-MON2-0000-0002', 'test', 'time', 31),
  ('LAYBY-YEAR-0000-0001', 'test', 'time', 365), ('LAYBY-YEAR-0000-0002', 'test', 'time', 365),
  ('LAYBY-MEMB-0000-0001', 'test', 'member', 31);

-- vecchia app: per sempre ok, a tempo chiede di aggiornare
select pg_temp.check((redeem_premium('LAYBY-OLD1-0000-0001', 'device-old-1')->>'ok')::bool, 'old app: forever code works');
select pg_temp.check(redeem_premium('LAYBY-MON1-0000-0001', 'device-old-1')->>'reason' = 'update', 'old app: time code asks to update');
select pg_temp.check((premium_status('device-old-1')->>'forever')::bool, 'forever status');

-- 1 mese, da zero: 31 giorni, niente bonus
select pg_temp.check((redeem_premium2('layby-mon1-0000-0001', 'device-aaaa')->>'bonus')::int = 0, 'monthly: no bonus first time');
select pg_temp.check(abs(extract(epoch from (premium_status('device-aaaa')->>'until')::timestamptz - (now() + interval '31 days'))) < 5, 'monthly: until = now + 31d');
select pg_temp.check(not (premium_status('device-aaaa')->>'forever')::bool, 'monthly: not forever');
-- stesso codice sul secondo telefono: stessa scadenza, nessun giorno in più
select pg_temp.check((redeem_premium2('LAYBY-MON1-0000-0001', 'device-bbbb')->>'until')::timestamptz = (premium_status('device-aaaa')->>'until')::timestamptz, 'second phone shares the window');
select redeem_premium2('LAYBY-MON1-0000-0001', 'device-cccc');
select pg_temp.check(redeem_premium2('LAYBY-MON1-0000-0001', 'device-dddd')->>'reason' = 'used', '4th phone refused');
-- riattivare sullo stesso telefono non aggiunge niente
select pg_temp.check((redeem_premium2('LAYBY-MON1-0000-0001', 'device-aaaa')->>'until')::timestamptz = (premium_status('device-bbbb')->>'until')::timestamptz, 'same phone again: unchanged');
-- rinnovo anticipato annuale: parte dalla scadenza, +30 giorni bonus
select pg_temp.check((redeem_premium2('LAYBY-YEAR-0000-0001', 'device-aaaa')->>'bonus')::int = 30, 'early yearly: +30 bonus');
select pg_temp.check(abs(extract(epoch from (premium_status('device-aaaa')->>'until')::timestamptz - (now() + interval '426 days'))) < 5, 'early yearly: 31 + 365 + 30');
-- rinnovo anticipato mensile (device-bbbb ha ancora il mese in corso): +3
select pg_temp.check((redeem_premium2('LAYBY-MON2-0000-0002', 'device-bbbb')->>'bonus')::int = 3, 'early monthly: +3 bonus');
-- ritorno entro 30 giorni dopo la scadenza, con l'annuale: +30
insert into premium_codes(code, note, kind, days, starts_at, ends_at) values ('LAYBY-PAST-0000-0001', 'test', 'time', 31, now() - interval '41 days', now() - interval '10 days');
insert into premium_redemptions(code, device) values ('LAYBY-PAST-0000-0001', 'device-eeee');
select pg_temp.check((premium_status('device-eeee')->>'until')::timestamptz < now(), 'expired phone is expired');
select pg_temp.check((redeem_premium2('LAYBY-YEAR-0000-0002', 'device-eeee')->>'bonus')::int = 30, 'win-back yearly: +30');
-- Membership: nessun bonus, member = true
select pg_temp.check((redeem_premium2('LAYBY-MEMB-0000-0001', 'device-ffff')->>'member')::bool, 'membership: member flag');
-- codici sbagliati
select pg_temp.check(redeem_premium2('LAYBY-NONE-0000-0000', 'device-ffff')->>'reason' = 'unknown', 'unknown code');
select pg_temp.check(redeem_premium2('x', 'device-ffff')->>'reason' = 'invalid', 'invalid code');
select pg_temp.check(premium_status('x')->>'reason' = 'invalid', 'invalid device');
select pg_temp.check(premium_status('device-nobody')->>'until' is null and not (premium_status('device-nobody')->>'forever')::bool, 'nobody: no premium');
-- offerte
select pg_temp.check(premium_offers()::text = '[]', 'no offers = old behaviour');
insert into premium_offers values ('m1', 'time', 31, 3, '€3', 'https://ko-fi.com/s/aaaa', 1, true), ('y1', 'time', 365, 25, '€25', 'https://ko-fi.com/s/bbbb', 2, true);
select pg_temp.check(json_array_length(premium_offers()) = 2, 'offers listed');
-- permessi: anon non chiama premium_state
set role anon;
do $$ begin perform premium_state('device-aaaa'); raise exception 'FAIL: anon called premium_state'; exception when insufficient_privilege then raise notice 'ok  anon cannot call premium_state'; end $$;
select pg_temp.check((premium_status('device-aaaa')->>'ok')::bool, 'anon can call premium_status');
reset role;

-- Review S1: a "hub" phone can't hand its carried-over days to other phones.
insert into premium_codes(code, note, kind, days) values ('LAYBY-HUBY-0000-0001', 'test', 'time', 365), ('LAYBY-HUBM-0000-0001', 'test', 'time', 31);
select redeem_premium2('LAYBY-HUBY-0000-0001', 'hub-device-1');
select redeem_premium2('LAYBY-HUBM-0000-0001', 'hub-device-1');
select pg_temp.check((premium_state('hub-device-1')->>'until')::timestamptz > now() + interval '390 days', 'hub: own days stack');
select redeem_premium2('LAYBY-HUBM-0000-0001', 'real-phone-2');
select pg_temp.check((premium_state('real-phone-2')->>'until')::timestamptz < now() + interval '35 days', 'second phone: at most the code''s own month');
select pg_temp.check((premium_state('real-phone-2')->>'until')::timestamptz > now() + interval '33 days', 'second phone: gets the month (31 + 3 bonus)');
select pg_temp.check((premium_state('hub-device-1')->>'until')::timestamptz > now() + interval '390 days', 'hub unchanged');
select pg_temp.check((redeem_premium('LAYBY-OLD1-0000-0001', 'old-phone-77')->>'ok')::boolean, 'old redeem still works');

-- 6.0.0-beta2: offerte solo beta e codici revocati
update premium_offers set active = false;
insert into premium_offers(id, kind, days, amount, price, url, sort, active, beta) values
  ('beta-m1', 'time', 31, 3, '€3', 'https://ko-fi.com/s/beta1', 1, false, true);
select pg_temp.check(json_array_length(premium_offers()) = 0, 'beta offer hidden from 5.2');
select pg_temp.check(json_array_length(premium_offers_beta()) = 1, 'beta offer listed for 6.0 beta');
insert into premium_codes(code, note) values ('LAYBY-REVK-0000-0001', 'test'), ('LAYBY-KEEP-0000-0001', 'test');
select redeem_premium2('LAYBY-REVK-0000-0001', 'rev-phone-1');
select redeem_premium2('LAYBY-KEEP-0000-0001', 'rev-phone-2');
select redeem_premium2('LAYBY-REVK-0000-0001', 'rev-phone-2');
update premium_codes set revoked = true where code = 'LAYBY-REVK-0000-0001';
select pg_temp.check(not (premium_state('rev-phone-1')->>'forever')::bool and (premium_state('rev-phone-1')->>'revoked')::bool, 'revoked: phone loses forever');
select pg_temp.check((premium_state('rev-phone-2')->>'forever')::bool, 'revoked: other valid code still counts');
select pg_temp.check(redeem_premium2('LAYBY-REVK-0000-0001', 'rev-phone-3')->>'reason' = 'revoked', 'revoked: cannot be redeemed');
select pg_temp.check(redeem_premium('LAYBY-REVK-0000-0001', 'rev-phone-3')->>'reason' = 'revoked', 'revoked: old app cannot redeem');
select pg_temp.check(not (premium_state('device-old-1')->>'revoked')::bool, 'others not revoked');

-- 6.0.0-beta3: switch by time
update premium_offers set active = false, beta = false, starts_at = now() + interval '1 hour';
select pg_temp.check(json_array_length(premium_offers()) = 0, 'switch: not before starts_at');
update premium_offers set starts_at = now() - interval '1 minute';
select pg_temp.check(json_array_length(premium_offers()) > 0, 'switch: on after starts_at');
\echo ALL TESTS PASSED
