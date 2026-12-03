package identity

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/drag0n-flyer/myApp/server/internal/core"
	"github.com/jackc/pgx/v5"
)

// Lane B fills these for the admin dashboard.

// CreateInviteID is CreateInvite that also returns the invite's ID.
func (m *Module) CreateInviteID(ctx context.Context, uses int, ttl time.Duration) (id, code string, err error) {
	id, code, _, err = m.CreateInviteIn(ctx, m.d.DB, uses, ttl)
	return id, code, err
}

// CreateInviteIn creates an invite with q, which is the pool or a transaction,
// and returns the stored expiry along with the ID and code.
func (m *Module) CreateInviteIn(ctx context.Context, q interface {
	QueryRow(context.Context, string, ...any) pgx.Row
}, uses int, ttl time.Duration) (id, code string, expires time.Time, err error) {
	if uses < 1 || ttl <= 0 {
		return "", "", time.Time{}, fmt.Errorf("invite needs at least one use and a positive lifetime")
	}
	code = NewInviteCode()
	now := m.d.Now()
	err = q.QueryRow(ctx,
		`insert into invites (code, uses_left, expires_at, created_at) values ($1, $2, $3, $4) returning id::text, expires_at`,
		code, uses, now.Add(ttl), now).Scan(&id, &expires)
	if err != nil {
		return "", "", time.Time{}, err
	}
	return id, code, expires, nil
}

// RevokeInvite ends an invite: no uses left, and revoked_at set once. An
// unknown id is core.ErrNotFound; an already revoked invite is not an error.
func (m *Module) RevokeInvite(ctx context.Context, id string) error {
	if !uuidRE.MatchString(id) {
		return core.ErrNotFound
	}
	tag, err := m.d.DB.Exec(ctx,
		`update invites set uses_left = 0, revoked_at = $2 where id = $1 and revoked_at is null`,
		id, m.d.Now())
	if err != nil {
		return err
	}
	if tag.RowsAffected() == 1 {
		return nil
	}
	var exists bool
	if err := m.d.DB.QueryRow(ctx, `select exists (select 1 from invites where id = $1)`, id).Scan(&exists); err != nil {
		return err
	}
	if !exists {
		return core.ErrNotFound
	}
	return nil
}

// AdminRevokeDevice does what DELETE /v1/devices/{id} does, for any device.
// An unknown device is core.ErrNotFound.
func (m *Module) AdminRevokeDevice(ctx context.Context, deviceID string) error {
	if !uuidRE.MatchString(deviceID) {
		return core.ErrNotFound
	}
	var accountID string
	err := m.d.DB.QueryRow(ctx, `select account_id::text from devices where id = $1`, deviceID).Scan(&accountID)
	if errors.Is(err, pgx.ErrNoRows) {
		return core.ErrNotFound
	}
	if err != nil {
		return err
	}
	return m.revokeDevice(ctx, accountID, deviceID)
}

// AdminDeleteAccount does what DELETE /v1/me does, for any account. An
// unknown account is core.ErrNotFound.
func (m *Module) AdminDeleteAccount(ctx context.Context, accountID string) error {
	if !uuidRE.MatchString(accountID) {
		return core.ErrNotFound
	}
	return m.deleteAccount(ctx, accountID)
}

// suspendedCode is the WebSocket close code for a suspended account. It is
// not revokedCode, so a client does not mistake it for a removed device.
const suspendedCode = 4004

// AdminSuspendAccount stops the account from using the server until
// AdminUnsuspendAccount. Nothing is deleted. It reports whether it changed
// the row; it closes the account's live connections on every call. An unknown
// account is core.ErrNotFound.
func (m *Module) AdminSuspendAccount(ctx context.Context, accountID string) (changed bool, err error) {
	if !uuidRE.MatchString(accountID) {
		return false, core.ErrNotFound
	}
	changed, err = m.setSuspended(ctx, accountID, true)
	if err != nil {
		return changed, err
	}
	// Live connections are cut on every call, changed or not, so repeating a
	// suspend retries a failed one. If the row changed and a later step fails,
	// changed is still true. A device that connects after the commit is refused
	// by the session check.
	rows, err := m.d.DB.Query(ctx, `select id from devices where account_id = $1`, accountID)
	if err != nil {
		return changed, err
	}
	devs, err := pgx.CollectRows(rows, pgx.RowTo[string])
	if err != nil {
		return changed, err
	}
	for _, dev := range devs {
		m.d.Live.Disconnect(dev, suspendedCode, "suspended")
	}
	return changed, nil
}

// AdminUnsuspendAccount lifts a suspension. It reports whether it changed
// anything. An unknown account is core.ErrNotFound.
func (m *Module) AdminUnsuspendAccount(ctx context.Context, accountID string) (changed bool, err error) {
	if !uuidRE.MatchString(accountID) {
		return false, core.ErrNotFound
	}
	return m.setSuspended(ctx, accountID, false)
}

func (m *Module) setSuspended(ctx context.Context, accountID string, suspend bool) (bool, error) {
	var tag interface{ RowsAffected() int64 }
	var err error
	if suspend {
		tag, err = m.d.DB.Exec(ctx, `update accounts set suspended_at = $2 where id = $1 and suspended_at is null`, accountID, m.d.Now())
	} else {
		tag, err = m.d.DB.Exec(ctx, `update accounts set suspended_at = null where id = $1 and suspended_at is not null`, accountID)
	}
	if err != nil {
		return false, err
	}
	if tag.RowsAffected() == 1 {
		return true, nil
	}
	var exists bool
	if err := m.d.DB.QueryRow(ctx, `select exists (select 1 from accounts where id = $1)`, accountID).Scan(&exists); err != nil {
		return false, err
	}
	if !exists {
		return false, core.ErrNotFound
	}
	return false, nil
}
