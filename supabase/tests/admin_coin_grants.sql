begin;
create function pg_temp.grant_assert(value boolean,message text) returns void language plpgsql as $$
begin if value is distinct from true then raise exception 'Admin grant ASSERT: %',message; end if; end $$;
insert into auth.users(id,email) values
 ('f7100000-0000-0000-0000-000000000001','Tester.Grant@example.invalid'),
 ('f7100000-0000-0000-0000-000000000002','other-grant@example.invalid');

-- Mobile roles can neither call the helper nor write ledger rows.
select pg_temp.grant_assert(not has_function_privilege('authenticated','pawquest_private.admin_grant_coins(text,integer,text,uuid)','EXECUTE')
 and not has_function_privilege('anon','pawquest_private.admin_grant_coins(text,integer,text,uuid)','EXECUTE'),'helper is operator-only');
select set_config('request.jwt.claim.sub','f7100000-0000-0000-0000-000000000001',true);
set local role authenticated;
do $$begin
 begin insert into public.wallet_transactions(user_id,kind,coins,balance_after,pet_xp,request_id,note)
  values('f7100000-0000-0000-0000-000000000001','admin_grant',99999,0,0,gen_random_uuid(),'self grant');
  raise exception 'client granted itself Coins';
 exception when insufficient_privilege then null; end;
end $$;
reset role;

-- Grant by email (case-insensitive), idempotent per request id.
select pg_temp.grant_assert((select balance=5000 and not already_applied from pawquest_private.admin_grant_coins(
 ' tester.grant@EXAMPLE.invalid ',5000,'Closed testing','f7200000-0000-0000-0000-000000000001')),'grant applied');
select pg_temp.grant_assert((select balance=5000 and already_applied from pawquest_private.admin_grant_coins(
 'tester.grant@example.invalid',5000,'Closed testing','f7200000-0000-0000-0000-000000000001')),'replay does not grant twice');
do $$begin
 begin perform pawquest_private.admin_grant_coins('tester.grant@example.invalid',7000,'Different amount','f7200000-0000-0000-0000-000000000001');
  raise exception 'request id reused for another amount';
 exception when unique_violation then null; end;
end $$;
select pg_temp.grant_assert((select coins from public.wallets where user_id='f7100000-0000-0000-0000-000000000002')=0,'other accounts untouched');

-- Taking back: allowed down to 0, never below.
select pg_temp.grant_assert((select balance=1000 from pawquest_private.admin_grant_coins('tester.grant@example.invalid',-4000,'Correction')),'negative adjustment');
do $$begin
 begin perform pawquest_private.admin_grant_coins('tester.grant@example.invalid',-1001,'Too much'); raise exception 'balance went negative';
 exception when sqlstate 'P1106' then null; end;
end $$;

-- Shape rules: a reason is required, zero and huge amounts are rejected, unknown emails fail.
do $$begin
 begin perform pawquest_private.admin_grant_coins('tester.grant@example.invalid',10,null); raise exception 'grant without reason';
 exception when check_violation then null; end;
 begin perform pawquest_private.admin_grant_coins('tester.grant@example.invalid',0,'Nothing'); raise exception 'zero grant';
 exception when check_violation then null; end;
 begin perform pawquest_private.admin_grant_coins('tester.grant@example.invalid',100001,'Too large'); raise exception 'oversized grant';
 exception when check_violation then null; end;
 begin perform pawquest_private.admin_grant_coins('nobody@example.invalid',10,'Unknown'); raise exception 'unknown email granted';
 exception when no_data_found then null; end;
end $$;

-- Ledger stays append-only and wallet = sum(ledger); XP is unaffected.
do $$begin
 begin update public.wallet_transactions set coins=1 where kind='admin_grant'; raise exception 'ledger row edited';
 exception when sqlstate '55000' then null; end;
end $$;
select pg_temp.grant_assert((select w.coins=sum(t.coins) from public.wallets w join public.wallet_transactions t on t.user_id=w.user_id
 where w.user_id='f7100000-0000-0000-0000-000000000001' group by w.coins),'wallet equals ledger sum');
select pg_temp.grant_assert((select xp from public.pets where user_id='f7100000-0000-0000-0000-000000000001')=0,'no XP from grants');
select pg_temp.grant_assert((select count(*) from public.wallet_transactions where user_id='f7100000-0000-0000-0000-000000000001'
 and kind='admin_grant' and note is not null)=2,'two audited adjustments');

-- Granted Coins are spendable like earned ones.
select set_config('request.jwt.claim.sub','f7100000-0000-0000-0000-000000000001',true);
set local role authenticated;
select pg_temp.grant_assert((select coins from public.wallets where user_id='f7100000-0000-0000-0000-000000000001')=1000,'owner sees balance');
reset role;

-- Deleted accounts cannot receive Coins.
select set_config('request.jwt.claim.sub','f7100000-0000-0000-0000-000000000002',true);
set local role authenticated;
select public.delete_my_account();
reset role;
do $$begin
 begin perform pawquest_private.admin_grant_coins('other-grant@example.invalid',10,'After deletion'); raise exception 'granted to deleted account';
 exception when sqlstate 'P1102' or no_data_found then null; end;
end $$;
rollback;
