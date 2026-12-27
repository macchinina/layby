-- Review of 5.2.0-beta2 (S1 + old redeem): each phone gets its own end date for a time code, and the old
-- redeem function locks the code row like the new one. Nothing changes for codes "for good".

alter table public.premium_redemptions add column if not exists ends_at timestamptz;
-- Time codes already redeemed keep the end they have today.
update public.premium_redemptions r set ends_at = c.ends_at
  from public.premium_codes c where c.code = r.code and c.kind = 'time' and r.ends_at is null;

-- Until when: a time code ends for each phone on its own date; a membership follows the code (every payment moves it).
create or replace function public.premium_state(p_device text)
returns json language sql stable security definer set search_path to 'public' as $$
  select json_build_object(
    'ok', true,
    'forever', coalesce(bool_or(c.kind = 'forever'), false),
    'until', max(case c.kind when 'time' then coalesce(r.ends_at, c.ends_at) when 'member' then c.ends_at end),
    'member', coalesce(bool_or(c.kind = 'member' and c.ends_at > now() - interval '3 days'), false))
  from premium_redemptions r join premium_codes c on c.code = r.code
  where r.device = p_device;
$$;

create or replace function public.redeem_premium2(p_code text, p_device text)
returns json language plpgsql security definer set search_path to 'public' as $$
declare c record; n int; clean text; cur timestamptz; last_end timestamptz; st timestamptz; bonus int := 0; s json; mine timestamptz;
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
    -- First phone: starts from its current end, if Premium is still on, otherwise from now.
    select max(case pc.kind when 'time' then coalesce(r.ends_at, pc.ends_at) when 'member' then pc.ends_at end) into last_end
      from premium_redemptions r join premium_codes pc on pc.code = r.code where r.device = p_device;
    cur := case when last_end > now() then last_end else null end;
    st := coalesce(cur, now());
    if c.kind = 'time' then
      if cur is not null then
        bonus := case when c.days >= 365 then 30 when c.days >= 28 then 3 else 0 end;
      elsif last_end is not null and last_end > now() - interval '30 days' and c.days >= 365 then
        bonus := 30;
      end if;
    end if;
    update premium_codes set starts_at = st, ends_at = st + make_interval(days => c.days + bonus), bonus_days = bonus
      where code = c.code returning * into c;
    mine := c.ends_at;
  elsif c.kind = 'time' then
    -- Another phone: at most the code's own length from today, never the first phone's carried-over days.
    mine := least(c.ends_at, now() + (c.ends_at - c.starts_at));
  end if;
  insert into premium_redemptions(code, device, ends_at) values (c.code, p_device, case when c.kind = 'time' then mine end);
  s := premium_state(p_device);
  return (s::jsonb || jsonb_build_object('bonus', bonus))::json;
end $$;

create or replace function public.redeem_premium(p_code text, p_device text)
returns json language plpgsql security definer set search_path to 'public' as $$
declare c record; n int; clean text;
begin
  clean := upper(regexp_replace(coalesce(p_code, ''), '[^A-Za-z0-9]', '', 'g'));
  if length(clean) < 8 or length(coalesce(p_device, '')) < 8 or length(p_device) > 100 then
    return json_build_object('ok', false, 'reason', 'invalid');
  end if;
  select * into c from premium_codes where upper(regexp_replace(code, '[^A-Za-z0-9]', '', 'g')) = clean for update;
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

revoke all on function public.premium_state(text) from public, anon, authenticated;
revoke all on function public.redeem_premium2(text, text), public.redeem_premium(text, text) from public;
grant execute on function public.redeem_premium2(text, text), public.redeem_premium(text, text) to anon, authenticated;
