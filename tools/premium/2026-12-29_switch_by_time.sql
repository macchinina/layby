-- 6.0.0-beta3: the switch to the new plans happens by itself at midnight on 1 January 2027 (Rome), no manual step.
-- An offer is on sale when active, or once its starts_at has passed. The Ko-fi webhook judges each payment by the time
-- Ko-fi says it was paid, so a payment made on 31 December that reaches us late still gets Premium for good.

alter table public.premium_offers add column if not exists starts_at timestamptz;

create or replace function public.premium_offers()
returns json language sql stable security definer set search_path to 'public' as $$
  select coalesce(json_agg(json_build_object('id', id, 'kind', kind, 'days', days, 'price', price, 'url', url) order by sort), '[]'::json)
  from premium_offers where active or (starts_at is not null and starts_at <= now());
$$;

create or replace function public.premium_offers_beta()
returns json language sql stable security definer set search_path to 'public' as $$
  select coalesce(json_agg(json_build_object('id', id, 'kind', kind, 'days', days, 'price', price, 'url', url) order by sort), '[]'::json)
  from premium_offers where active or beta or (starts_at is not null and starts_at <= now());
$$;
revoke all on function public.premium_offers(), public.premium_offers_beta() from public;
grant execute on function public.premium_offers(), public.premium_offers_beta() to anon, authenticated;
