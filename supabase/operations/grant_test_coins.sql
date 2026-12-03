-- GRANT (OR TAKE BACK) COINS. Run explicitly in the SQL Editor of the production project.
-- Requires migration 20261203003700_admin_coin_grants.sql.
--
-- Writes one signed admin_grant row to the Coins ledger and updates the wallet in the same
-- transaction, so verification.sql keeps passing and the history shows who got what and why.
--   * Use a negative amount to take Coins back (the balance can never go below 0).
--   * At most 100000 Coins per row; run again for more.
--   * Only for test/support accounts. Do not hand out Coins to real players after launch.
--   * The person sees the new balance after pulling to refresh or reopening the app.
begin;
select * from pawquest_private.admin_grant_coins(
    p_email => 'tester@example.com',          -- <<< account email
    p_coins => 5000,                          -- <<< amount (negative to take back)
    p_note  => 'Closed testing: shop and gacha'  -- <<< reason, 3-200 characters
);
commit;

-- Every operator adjustment so far (newest first):
-- select u.email, t.coins, t.balance_after, t.note, t.created_at
--   from public.wallet_transactions t join auth.users u on u.id = t.user_id
--   where t.kind = 'admin_grant' order by t.created_at desc;
