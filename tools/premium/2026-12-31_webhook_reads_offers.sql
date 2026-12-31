-- 31 Dec 2026: the Ko-fi webhook (service role) could not read premium_offers, so it acted as if the switch hadn't happened.
grant select on public.premium_offers to service_role;
