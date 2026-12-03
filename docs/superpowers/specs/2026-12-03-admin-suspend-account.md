# Suspend an account from the admin dashboard

Lead's spec, 2026-12-03. The owner approved building this on 2026-12-03. It touches sign-in and
sessions, so it is on the owner's security review list.

## Why
The admin dashboard can only delete an account or revoke one device. Deleting cannot be undone and
destroys the person's keys and chats. A server admin dealing with abuse or a compromised account
needs a way to stop an account from using the server that can be lifted again.

## Behaviour
- An admin can suspend an account and later lift the suspension. Both are recorded in the audit log.
- While suspended, the account cannot use the server: every signed-in request and every attempt to
  sign in or link a device is refused with a clear, distinct error. Its live connections are closed
  at once.
- Suspension deletes nothing. Sessions, devices, keys, queued messages and group memberships stay,
  so lifting the suspension restores access on the same devices with no re-linking.
- Other people see no change. Messages sent to a suspended account queue as they do for an offline
  account and are delivered after the suspension is lifted (normal expiry rules apply).

## Decisions
- **403 `account_suspended`, never 401.** Clients treat 401 as "signed out" and may clear local
  data. A suspended account must keep its local data, so the error is its own code with status 403.
- **Sessions are kept, not deleted.** Deleting them would force new device links and lose protocol
  state; the check is done when a session is verified.
- **No account enumeration.** The suspended error is returned only to a caller who has already
  proved control of the account: a valid session token, or a sign-in that passed its code or passkey
  check. Before that point, a suspended account answers exactly like any other account.
- **Idempotent.** Suspending a suspended account, or lifting a suspension that is not there, succeeds
  and changes nothing (no second audit entry).

## Server
- Migration `server/internal/db/migrations/1005_account_suspended.sql`:
  `alter table accounts add column suspended_at timestamptz;`
- `core.ErrSuspended = errors.New("account suspended")` beside `core.ErrNotFound`.
- `httpx` error table: `"account_suspended": http.StatusForbidden`.
- `identity.Module.Verify`: the session lookup joins `accounts`; a session whose account has
  `suspended_at` set returns `core.ErrSuspended` and does not touch `last_used_at`.
  `httpx.authenticate` maps it to `Err("account_suspended", "this account is suspended")`.
  Every other caller of the verifier (the realtime socket's sign-in, if it calls it by another
  path) must refuse the same way.
- New sessions: `issueSession` checks `suspended_at` inside its transaction and returns
  `core.ErrSuspended`; every sign-in, sign-up-completion and device-link handler that reaches it
  answers `account_suspended`.
- `identity.Module.AdminSuspendAccount(ctx, accountID string) (changed bool, err error)` and
  `AdminUnsuspendAccount(ctx, accountID string) (changed bool, err error)`. Unknown account:
  `core.ErrNotFound`. Suspend sets `suspended_at` to the module's clock, then closes every live
  connection of the account's devices through the same `core.Disconnector` path device revocation
  uses.
- Admin API (same guards, CSRF and session rules as the other account routes):
  - `POST /admin/api/accounts/{id}/suspend`, body `{"reason": "abuse" | "user_request" | "other"}`,
    answers 204. Audit action `account.suspend` with the reason, written only when `changed`.
  - `POST /admin/api/accounts/{id}/unsuspend`, empty JSON body, answers 204. Audit action
    `account.unsuspend`, written only when `changed`.
  - `GET /admin/api/accounts` rows gain `"suspended": bool`; `GET /admin/api/accounts/{id}` gains
    `"suspended": bool` and `"suspendedAt": RFC 3339 string or null`.

## Admin dashboard
- Accounts table: a "Suspended" badge beside the username.
- Account page: a "Suspend account" button that opens the existing confirm dialog with a reason
  select; when suspended, a "Suspended since <date>" notice and a "Lift suspension" button with a
  confirm dialog. Success toast for both. Same styles as the 2026-12-03 redesign; no new scripts.

## Apps (second task, after the server part is merged)
When any request or the live connection answers `account_suspended`, the app shows a full-width
notice on the chat list: "This account is suspended on this server. Contact the person who runs
it." It keeps all local data, stops retrying fast (retry at most once a minute), and returns to
normal by itself when a request succeeds again. At sign-in the same sentence is shown as the error.
Strings go in the String Catalog and `strings.xml`.

Rules for the apps (added after the first Android review, 2026-12-03):
- **Suspended is "not now", never "no".** Inside the app a suspended answer is a transient
  failure, like being offline. Nothing queued may be failed, dropped or abandoned because of it:
  outgoing messages, receipts, edits, group creation and other pending group changes, key uploads
  and attachment uploads all wait and go out after the suspension is lifted. Code that treats a 403
  as a final rejection must not see a suspended answer as one.
- The once-a-minute pacing delays requests; it never invents a rejection.
- A real sign-out signal (401, the device-revoked close code) still signs out and wipes as before,
  also while the app believes it is suspended. The check that confirms a 401 is not paced.
- Signing out while suspended works: the app skips the server call it cannot make and wipes local
  data as a normal sign-out does. The device stays listed on the server.
- When the suspension is lifted, the app does what it does at session start (push registration
  included), without a restart.
- The live socket closes with code 4004 when the account is suspended.

## Tests (server)
- Verify: a suspended account's token gives `core.ErrSuspended`; after unsuspend the same token works.
- An authed route answers 403 `account_suspended` for a suspended account, 401 for an unknown token.
- Email-code sign-in for a suspended account: a wrong code answers exactly as for a normal account;
  the right code answers `account_suspended` and creates no session or device.
- Device link and passkey sign-in for a suspended account are refused the same way.
- Suspend closes live connections (the `coretest.Live` fake records one Disconnect per device).
- Suspend and unsuspend are idempotent; one audit entry per real change; unknown id is 404.
- Admin API: guards and CSRF as for `deleteAccount`; bad reason is 400; list and detail show the flag.
- Messages sent to a suspended account are queued and delivered after unsuspend.

## Not in scope
Timed suspensions, a reason shown to the person, bulk actions, a suspended filter in the accounts
table, and stopping push wake-ups to suspended devices.
