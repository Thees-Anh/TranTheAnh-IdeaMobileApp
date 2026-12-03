-- Welcome bonus: every NEW account starts with Coins (default 500), recorded as one
-- welcome_bonus ledger row so wallets.coins keeps equalling the sum of its receipts.
-- Existing accounts are not touched. The amount lives in app_config so operators can
-- change it (0 turns the bonus off) without an app release.
begin;

alter table public.app_config add column welcome_bonus_coins integer not null default 500
 check(welcome_bonus_coins between 0 and 10000);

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
 and coins<>0 and coins between -100000 and 100000)
 or (kind='welcome_bonus' and item_case_opening_id is null and quest_session_id is null and reward_day is null and reward_slot is null
 and pet_xp=0 and request_id is null and item_id is null and quantity is null and unit_price is null
 and coins between 1 and 10000)))
 or (kind='lucky_wheel' and lucky_wheel_spin_id is not null and wheel_leg is not null and item_case_opening_id is null and quest_session_id is null
 and reward_day is null and reward_slot is null and pet_xp=0 and request_id is not null and item_id is null and quantity is null and unit_price is null
 and ((wheel_leg='PAYMENT' and coins<0) or (wheel_leg='REWARD' and coins>0)))
);
-- At most one welcome bonus per account, ever (retries and re-bootstrap cannot repeat it).
create unique index wallet_welcome_bonus_once on public.wallet_transactions(user_id) where kind='welcome_bonus';

create function pawquest_private.prepare_welcome_bonus() returns trigger
language plpgsql security definer set search_path='' as $$
declare balance bigint;
begin
 select coins into balance from public.wallets where user_id=new.user_id for update;
 if not found then raise exception 'Account unavailable' using errcode='P1102'; end if;
 new.balance_after:=balance+new.coins; new.pet_xp:=0; new.created_at:=clock_timestamp();
 return new;
end $$;
create trigger welcome_bonus_prepare before insert on public.wallet_transactions
 for each row when(new.kind='welcome_bonus') execute function pawquest_private.prepare_welcome_bonus();
create trigger welcome_bonus_apply after insert on public.wallet_transactions
 for each row when(new.kind='welcome_bonus') execute function pawquest_private.apply_item_case_debit();

-- Accounts are bootstrapped profile -> wallet -> pet (auth trigger and ensure_account), and the
-- ledger references both wallet and pet, so the bonus is credited once the pet row exists.
create function pawquest_private.grant_welcome_bonus() returns trigger
language plpgsql security definer set search_path='' as $$
declare amount integer;
begin
 select welcome_bonus_coins into amount from public.app_config where singleton;
 if coalesce(amount,0)>0
    and exists(select 1 from public.wallets where user_id=new.user_id)
    and not exists(select 1 from public.wallet_transactions where user_id=new.user_id and kind='welcome_bonus') then
  insert into public.wallet_transactions(user_id,kind,coins,balance_after,pet_xp) values(new.user_id,'welcome_bonus',amount,0,0);
 end if;
 return new;
end $$;
create trigger pets_welcome_bonus after insert on public.pets
 for each row execute function pawquest_private.grant_welcome_bonus();

revoke all on function pawquest_private.prepare_welcome_bonus(), pawquest_private.grant_welcome_bonus()
 from public, anon, authenticated, service_role;
comment on column public.app_config.welcome_bonus_coins is 'Coins credited once to each new account (welcome_bonus ledger row); 0 disables.';
commit;
