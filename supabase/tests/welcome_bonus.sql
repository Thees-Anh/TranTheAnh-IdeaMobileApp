begin;
create function pg_temp.welcome_assert(value boolean,message text) returns void language plpgsql as $$
begin if value is distinct from true then raise exception 'Welcome bonus ASSERT: %',message; end if; end $$;
update public.app_config set welcome_bonus_coins=500 where singleton;

-- Sign-up path (auth trigger): the new account starts with 500 Coins, recorded in the ledger.
insert into auth.users(id,email) values('f8100000-0000-0000-0000-000000000001','welcome@example.invalid');
select pg_temp.welcome_assert((select coins from public.wallets where user_id='f8100000-0000-0000-0000-000000000001')=500,'new account gets 500');
select pg_temp.welcome_assert((select count(*)=1 and min(coins)=500 and min(balance_after)=500 and min(pet_xp)=0
 from public.wallet_transactions where user_id='f8100000-0000-0000-0000-000000000001' and kind='welcome_bonus'),'one ledger row');
select pg_temp.welcome_assert((select xp from public.pets where user_id='f8100000-0000-0000-0000-000000000001')=0,'no XP');

-- ensure_account retries never repeat it.
select set_config('request.jwt.claim.sub','f8100000-0000-0000-0000-000000000001',true);
set local role authenticated;
select pg_temp.welcome_assert((public.ensure_account()#>>'{wallet,coins}')::int=500,'ensure_account shows the bonus');
select public.ensure_account();
reset role;
select pg_temp.welcome_assert((select count(*) from public.wallet_transactions where user_id='f8100000-0000-0000-0000-000000000001')=1,'retry adds nothing');
do $$begin
 begin insert into public.wallet_transactions(user_id,kind,coins,balance_after,pet_xp) values('f8100000-0000-0000-0000-000000000001','welcome_bonus',500,0,0);
  raise exception 'second welcome bonus accepted';
 exception when unique_violation then null; end;
end $$;

-- Clients cannot credit themselves a bonus.
select set_config('request.jwt.claim.sub','f8100000-0000-0000-0000-000000000001',true);
set local role authenticated;
do $$begin
 begin insert into public.wallet_transactions(user_id,kind,coins,balance_after,pet_xp) values(auth.uid(),'welcome_bonus',500,0,0);
  raise exception 'client inserted a bonus';
 exception when insufficient_privilege then null; end;
end $$;
reset role;

-- Accounts first created through ensure_account (no auth trigger rows yet) also get it once.
alter table auth.users disable trigger user;
insert into auth.users(id,email) values('f8100000-0000-0000-0000-000000000002','late@example.invalid');
alter table auth.users enable trigger user;
select pg_temp.welcome_assert(not exists(select 1 from public.wallets where user_id='f8100000-0000-0000-0000-000000000002'),'no rows before readiness');
select set_config('request.jwt.claim.sub','f8100000-0000-0000-0000-000000000002',true);
set local role authenticated;
select pg_temp.welcome_assert((public.ensure_account()#>>'{wallet,coins}')::int=500,'ensure_account path gets 500');
reset role;

-- The bonus is spendable like earned Coins and the invariants hold.
select pg_temp.welcome_assert((select bool_and(w.coins=(select sum(t.coins) from public.wallet_transactions t where t.user_id=w.user_id))
 from public.wallets w where w.user_id in ('f8100000-0000-0000-0000-000000000001','f8100000-0000-0000-0000-000000000002')),'wallet equals ledger sum');

-- 0 turns the bonus off for later sign-ups; the amount is bounded.
update public.app_config set welcome_bonus_coins=0 where singleton;
insert into auth.users(id,email) values('f8100000-0000-0000-0000-000000000003','nobonus@example.invalid');
select pg_temp.welcome_assert((select coins from public.wallets where user_id='f8100000-0000-0000-0000-000000000003')=0,'disabled bonus');
select pg_temp.welcome_assert(not exists(select 1 from public.wallet_transactions where user_id='f8100000-0000-0000-0000-000000000003'),'no row when disabled');
do $$begin
 begin update public.app_config set welcome_bonus_coins=10001 where singleton; raise exception 'oversized bonus accepted';
 exception when check_violation then null; end;
end $$;
rollback;
