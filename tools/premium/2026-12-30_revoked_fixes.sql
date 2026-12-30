-- 6.0.1 review fixes (30 Dec 2026)
-- G-005: a revoked (refunded) code no longer counts as "Premium still on" when a new time code is redeemed.
CREATE OR REPLACE FUNCTION public.redeem_premium2(p_code text, p_device text)
 RETURNS json
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare c record; n int; clean text; cur timestamptz; last_end timestamptz; st timestamptz; bonus int := 0; s json; mine timestamptz;
begin
  clean := upper(regexp_replace(coalesce(p_code, ''), '[^A-Za-z0-9]', '', 'g'));
  if length(clean) < 8 or length(coalesce(p_device, '')) < 8 or length(p_device) > 100 then
    return json_build_object('ok', false, 'reason', 'invalid');
  end if;
  select * into c from premium_codes where upper(regexp_replace(code, '[^A-Za-z0-9]', '', 'g')) = clean for update;
  if not found then return json_build_object('ok', false, 'reason', 'unknown'); end if;
  if c.revoked then return json_build_object('ok', false, 'reason', 'revoked'); end if;
  if exists (select 1 from premium_redemptions where code = c.code and device = p_device) then
    s := premium_state(p_device);
    return (s::jsonb || jsonb_build_object('bonus', 0))::json;
  end if;
  select count(*) into n from premium_redemptions where code = c.code;
  if n >= c.max_devices then return json_build_object('ok', false, 'reason', 'used'); end if;

  if c.kind <> 'forever' and c.starts_at is null then
    select max(case pc.kind when 'time' then coalesce(r.ends_at, pc.ends_at) when 'member' then pc.ends_at end) into last_end
      from premium_redemptions r join premium_codes pc on pc.code = r.code
      where r.device = p_device and not coalesce(pc.revoked, false);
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
    mine := least(c.ends_at, now() + (c.ends_at - c.starts_at));
  end if;
  insert into premium_redemptions(code, device, ends_at) values (c.code, p_device, case when c.kind = 'time' then mine end);
  s := premium_state(p_device);
  return (s::jsonb || jsonb_build_object('bonus', bonus))::json;
end $function$;
