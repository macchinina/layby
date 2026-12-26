-- Layby Premium a tempo (5.2): codici da 1 mese / 12 mesi, Membership Ko-fi mensile, offerte lette dall'app.
-- Tutto aggiuntivo: i codici di oggi restano "per sempre". Finché premium_offers è vuota, niente cambia per nessuno.

alter table public.premium_codes
  add column if not exists kind text not null default 'forever' check (kind in ('forever', 'time', 'member')),
  add column if not exists days int check (days is null or days > 0),
  add column if not exists starts_at timestamptz,
  add column if not exists ends_at timestamptz,
  add column if not exists bonus_days int not null default 0,
  add column if not exists member_key text; -- sha-256 dell'email Ko-fi del socio (non l'email), solo per le Membership

create index if not exists premium_codes_member_key on public.premium_codes (member_key) where member_key is not null;
create index if not exists premium_redemptions_device on public.premium_redemptions (device);

-- Le offerte che l'app mostra e che il webhook riconosce. url = link Ko-fi (ko-fi.com/s/<codice> per i prodotti,
-- la pagina Membership per il mensile). amount = prezzo in euro, per il controllo del minimo.
create table if not exists public.premium_offers (
  id text primary key,
  kind text not null check (kind in ('time', 'member')),
  days int not null check (days > 0),
  amount numeric not null check (amount > 0),
  price text not null,           -- come lo mostra l'app, es. "€3"
  url text not null,
  sort int not null default 0,
  active boolean not null default true
);
alter table public.premium_offers enable row level security; -- nessuna policy: si legge solo con premium_offers()

-- Stato Premium di un telefono: per sempre, oppure fino a quando.
create or replace function public.premium_state(p_device text)
returns json language sql stable security definer set search_path to 'public' as $$
  select json_build_object(
    'ok', true,
    'forever', coalesce(bool_or(c.kind = 'forever'), false),
    'until', max(c.ends_at),
    'member', coalesce(bool_or(c.kind = 'member' and c.ends_at > now() - interval '3 days'), false))
  from premium_redemptions r join premium_codes c on c.code = r.code
  where r.device = p_device;
$$;

create or replace function public.premium_status(p_device text)
returns json language plpgsql security definer set search_path to 'public' as $$
begin
  if length(coalesce(p_device, '')) < 8 or length(p_device) > 100 then
    return json_build_object('ok', false, 'reason', 'invalid');
  end if;
  return premium_state(p_device);
end $$;

-- Attivazione per Layby 5.2+: somma i giorni a quelli rimasti e aggiunge i giorni bonus.
create or replace function public.redeem_premium2(p_code text, p_device text)
returns json language plpgsql security definer set search_path to 'public' as $$
declare c record; n int; clean text; cur timestamptz; last_end timestamptz; st timestamptz; bonus int := 0; s json;
begin
  clean := upper(regexp_replace(coalesce(p_code, ''), '[^A-Za-z0-9]', '', 'g'));
  if length(clean) < 8 or length(coalesce(p_device, '')) < 8 or length(p_device) > 100 then
    return json_build_object('ok', false, 'reason', 'invalid');
  end if;
  select * into c from premium_codes where upper(regexp_replace(code, '[^A-Za-z0-9]', '', 'g')) = clean for update;
  if not found then return json_build_object('ok', false, 'reason', 'unknown'); end if;
  if exists (select 1 from premium_redemptions where code = c.code and device = p_device) then
    s := premium_state(p_device);
    return (s::jsonb || jsonb_build_object('bonus', 0))::json;
  end if;
  select count(*) into n from premium_redemptions where code = c.code;
  if n >= c.max_devices then return json_build_object('ok', false, 'reason', 'used'); end if;

  if c.kind <> 'forever' and c.starts_at is null then
    -- Primo telefono che lo attiva: parte dalla scadenza attuale, se Premium è ancora attivo, altrimenti da adesso.
    select max(pc.ends_at) into last_end from premium_redemptions r join premium_codes pc on pc.code = r.code where r.device = p_device;
    cur := case when last_end > now() then last_end else null end;
    st := coalesce(cur, now());
    if c.kind = 'time' then
      if cur is not null then
        bonus := case when c.days >= 365 then 30 when c.days >= 28 then 3 else 0 end;   -- rinnovo prima della scadenza
      elsif last_end is not null and last_end > now() - interval '30 days' and c.days >= 365 then
        bonus := 30;                                                                     -- ritorno entro 30 giorni
      end if;
    end if;
    update premium_codes set starts_at = st, ends_at = st + make_interval(days => c.days + bonus), bonus_days = bonus
      where code = c.code;
  end if;
  insert into premium_redemptions(code, device) values (c.code, p_device);
  s := premium_state(p_device);
  return (s::jsonb || jsonb_build_object('bonus', bonus))::json;
end $$;

-- Le versioni fino alla 5.1 conoscono solo Premium per sempre: i codici a tempo chiedono di aggiornare Layby.
create or replace function public.redeem_premium(p_code text, p_device text)
returns json language plpgsql security definer set search_path to 'public' as $$
declare c record; n int; clean text;
begin
  clean := upper(regexp_replace(coalesce(p_code, ''), '[^A-Za-z0-9]', '', 'g'));
  if length(clean) < 8 or length(coalesce(p_device, '')) < 8 or length(p_device) > 100 then
    return json_build_object('ok', false, 'reason', 'invalid');
  end if;
  select * into c from premium_codes where upper(regexp_replace(code, '[^A-Za-z0-9]', '', 'g')) = clean;
  if not found then return json_build_object('ok', false, 'reason', 'unknown'); end if;
  if c.kind <> 'forever' then return json_build_object('ok', false, 'reason', 'update'); end if;
  if exists (select 1 from premium_redemptions where code = c.code and device = p_device) then
    return json_build_object('ok', true);
  end if;
  select count(*) into n from premium_redemptions where code = c.code;
  if n >= c.max_devices then return json_build_object('ok', false, 'reason', 'used'); end if;
  insert into premium_redemptions(code, device) values (c.code, p_device);
  return json_build_object('ok', true);
end $$;

create or replace function public.premium_offers()
returns json language sql stable security definer set search_path to 'public' as $$
  select coalesce(json_agg(json_build_object('id', id, 'kind', kind, 'days', days, 'price', price, 'url', url) order by sort), '[]'::json)
  from premium_offers where active;
$$;

revoke all on function public.premium_state(text) from public, anon, authenticated;
revoke all on function public.premium_status(text), public.redeem_premium2(text, text), public.premium_offers() from public;
grant execute on function public.premium_status(text), public.redeem_premium2(text, text), public.premium_offers() to anon, authenticated;
