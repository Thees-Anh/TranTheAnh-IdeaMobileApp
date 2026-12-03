-- Operator Coin adjustments (test accounts, support corrections) as signed ledger rows.
-- wallets.coins stays equal to the sum of wallet_transactions, so verification.sql keeps
-- passing and every adjustment is auditable (who/why in note, idempotent request_id).
-- Mobile roles cannot insert ledger rows or call the helper; run it from the SQL Editor:
-- supabase/operations/grant_test_coins.sql.
begin;

alter table public.wallet_transactions add column note text;

alter table public.wallet_transactions drop constraint ledger_shape;
alter table public.wallet_transactions add constraint ledger_shape check(
 (lucky_wheel_spin_id is null and wheel_leg is null and (
 (kind='quest_reward' and item_case_opening_id is null and quest_session_id is not null and reward_day is not null and reward_slot is not null
 and coins between 0 and 80 and pet_xp in (5,10,20,30,40,50) and balance_after>=coins and request_id is null and item_id is null and quantity is null and unit_price is null)
 or (kind='shop_purchase' and item_case_opening_id is null and quest_session_id is null and reward_day is null and reward_slot is null
 and pet_xp=0 and request_id is not null and item_id is not null and quantity between 1 and 100 and quantity is not null
 and unit_price between 0 and 1000000 and unit_price is not null and coins=-(quantity::bigint*unit_price))
 or (kind='item_case_opening' and item_case_opening_id is not null and quest_session_id is null and reward_day is null and reward_slot is null
 and pet_xp=0 and request_id is not null and item_id is not null and quantity=1 and unit_price between 1 and 1000000 and unit_price is not null and coins=-unit_price::bigint)
 or (kind='admin_grant' and item_case_opening_id is null and quest_session_id is null and reward_day is null and reward_slot is null
 and pet_xp=0 and request_id is not null and item_id is null and quantity is null and unit_price is null
 and coins<>0 and coins between -100000 and 100000)))
 or (kind='lucky_wheel' and lucky_wheel_spin_id is not null and wheel_leg is not null and item_case_opening_id is null and quest_session_id is null
 and reward_day is null and reward_slot is null and pet_xp=0 and request_id is not null and item_id is null and quantity is null and unit_price is null
 and ((wheel_leg='PAYMENT' and coins<0) or (wheel_leg='REWARD' and coins>0)))
);
-- Only operator adjustments carry a reason; it must say why.
alter table public.wallet_transactions add constraint admin_grant_note check(
 (kind='admin_grant') = (note is not null) and (note is null or char_length(btrim(note)) between 3 and 200));

create function pawquest_private.prepare_admin_grant() returns trigger
language plpgsql security definer set search_path='' as $$
declare balance bigint;
begin
 select w.coins into balance from public.wallets w
  join public.profiles p on p.id=w.user_id and p.deleted_at is null
  where w.user_id=new.user_id for update of w;
 if not found then raise exception 'Account unavailable' using errcode='P1102'; end if;
 if balance+new.coins<0 then raise exception 'Adjustment would make the balance negative' using errcode='P1106'; end if;
 new.balance_after:=balance+new.coins; new.pet_xp:=0; new.note:=btrim(new.note);
 new.created_at:=clock_timestamp();
 return new;
end $$;
create trigger admin_grant_prepare before insert on public.wallet_transactions
 for each row when(new.kind='admin_grant') execute function pawquest_private.prepare_admin_grant();
-- Same wallet update as the other debit/credit legs: wallets.coins := balance_after.
create trigger admin_grant_apply after insert on public.wallet_transactions
 for each row when(new.kind='admin_grant') execute function pawquest_private.apply_item_case_debit();

-- Operator helper: adjust by account email. Idempotent per request id (unique(user_id,request_id)).
create function pawquest_private.admin_grant_coins(p_email text,p_coins integer,p_note text,p_request_id uuid default gen_random_uuid())
returns table(email text,coins_added integer,balance bigint,already_applied boolean)
language plpgsql set search_path='' as $$
declare target uuid; existing public.wallet_transactions%rowtype;
begin
 select u.id into target from auth.users u where lower(u.email)=lower(btrim(p_email));
 if target is null then raise exception 'No account with email %',p_email using errcode='P0002'; end if;
 select * into existing from public.wallet_transactions t where t.user_id=target and t.request_id=p_request_id;
 if found then
  if existing.kind<>'admin_grant' or existing.coins<>p_coins then
   raise exception 'Request id already used for a different transaction' using errcode='23505'; end if;
  return query select lower(btrim(p_email)),existing.coins::integer,(select w.coins from public.wallets w where w.user_id=target),true;
  return;
 end if;
 insert into public.wallet_transactions(user_id,kind,coins,balance_after,pet_xp,request_id,note)
  values(target,'admin_grant',p_coins,0,0,p_request_id,p_note);
 return query select lower(btrim(p_email)),p_coins,(select w.coins from public.wallets w where w.user_id=target),false;
end $$;

revoke all on function pawquest_private.prepare_admin_grant(),
 pawquest_private.admin_grant_coins(text,integer,text,uuid) from public, anon, authenticated, service_role;

comment on column public.wallet_transactions.note is 'Reason for an operator admin_grant adjustment; null for every other kind.';
commit;
