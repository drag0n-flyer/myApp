package identity_test

import (
	"context"
	"errors"
	"regexp"
	"testing"
	"time"

	"github.com/drag0n-flyer/myApp/server/internal/core"
	"github.com/drag0n-flyer/myApp/server/internal/identity"
	"github.com/drag0n-flyer/myApp/server/internal/testkit"
)

func (e *signupEnv) suspend(t *testing.T, accountID string) {
	t.Helper()
	if changed, err := e.m.AdminSuspendAccount(context.Background(), accountID); err != nil || !changed {
		t.Fatalf("suspend: %v %v", changed, err)
	}
}

func (e *signupEnv) unsuspend(t *testing.T, accountID string) {
	t.Helper()
	if changed, err := e.m.AdminUnsuspendAccount(context.Background(), accountID); err != nil || !changed {
		t.Fatalf("unsuspend: %v %v", changed, err)
	}
}

func TestVerifySuspended(t *testing.T) {
	e := newSignupEnv(t)
	s, _ := e.signUp(t, "ana")
	ctx := context.Background()
	if _, err := e.m.Verify(ctx, s.SessionToken); err != nil {
		t.Fatal(err)
	}
	if _, err := e.d.DB.Exec(ctx, `update sessions set last_used_at = $1`, e.d.Now().Add(-time.Hour)); err != nil {
		t.Fatal(err)
	}
	var before time.Time
	if err := e.d.DB.QueryRow(ctx, `select last_used_at from sessions`).Scan(&before); err != nil {
		t.Fatal(err)
	}
	e.suspend(t, s.AccountID)
	if _, err := e.m.Verify(ctx, s.SessionToken); !errors.Is(err, core.ErrSuspended) {
		t.Fatalf("suspended: %v", err)
	}
	var after time.Time
	if err := e.d.DB.QueryRow(ctx, `select last_used_at from sessions`).Scan(&after); err != nil {
		t.Fatal(err)
	}
	if !after.Equal(before) {
		t.Fatal("last_used_at touched while suspended")
	}
	if _, err := e.m.Verify(ctx, "unknown"); !errors.Is(err, core.ErrNotFound) {
		t.Fatalf("unknown: %v", err)
	}
	e.unsuspend(t, s.AccountID)
	if _, err := e.m.Verify(ctx, s.SessionToken); err != nil {
		t.Fatalf("after unsuspend: %v", err)
	}
}

func TestAuthedRouteSuspended(t *testing.T) {
	e := newSignupEnv(t)
	s, _ := e.signUp(t, "ana")
	e.suspend(t, s.AccountID)
	if r := e.c.DoToken(s.SessionToken, "GET", "/v1/me", nil); r.Status != 403 || r.Code() != "account_suspended" {
		t.Fatalf("suspended: %s", r)
	}
	if r := e.c.DoToken("bogus", "GET", "/v1/me", nil); r.Status != 401 {
		t.Fatalf("unknown token: %s", r)
	}
	e.unsuspend(t, s.AccountID)
	if r := e.c.DoToken(s.SessionToken, "GET", "/v1/me", nil); r.Status != 200 {
		t.Fatalf("after unsuspend: %s", r)
	}
}

func TestEmailSignInSuspended(t *testing.T) {
	e := newSignupEnv(t)
	s, _ := e.signUp(t, "ana")
	e.suspend(t, s.AccountID)
	e.emailStart(t, "ana@example.org")
	code := regexp.MustCompile(`is (\d{6})\.`).FindStringSubmatch(e.f.Mail.Last().Body)[1]
	wrong := "000000"
	if code == wrong {
		wrong = "000001"
	}
	_, got := e.emailFinish(t, "ana@example.org", wrong)
	// A normal account, with its own code pending, answers a wrong code the same way.
	e.signUp(t, "bea")
	e.emailStart(t, "bea@example.org")
	_, normal := e.emailFinish(t, "bea@example.org", wrong)
	if got.Status != 400 || got.Status != normal.Status || got.Code() != normal.Code() || string(got.Body) != string(normal.Body) {
		t.Fatalf("wrong code differs: suspended %s, normal %s", got, normal)
	}
	if _, r := e.emailFinish(t, "ana@example.org", code); r.Status != 403 || r.Code() != "account_suspended" {
		t.Fatalf("right code: %s", r)
	}
	if e.count(t, `select count(*) from devices where account_id = $1`, s.AccountID) != 1 ||
		e.count(t, `select count(*) from sessions where account_id = $1`, s.AccountID) != 1 {
		t.Fatal("a device or session was created")
	}
}

func TestLinkClaimSuspended(t *testing.T) {
	e := newSignupEnv(t)
	approver, _ := e.signUp(t, "ana")
	l := e.linkStart(t)
	if r := e.approve(approver.SessionToken, l, l.Secret, "aGk"); r.Status != 204 {
		t.Fatalf("approve: %s", r)
	}
	e.suspend(t, approver.AccountID)
	bad := l
	bad.ClaimToken = "wrong"
	if r := e.claim(bad); r.Status != 403 || r.Code() != "forbidden" {
		t.Fatalf("wrong claim token: %s", r)
	}
	if r := e.claim(l); r.Status != 403 || r.Code() != "account_suspended" {
		t.Fatalf("claim: %s", r)
	}
	if e.count(t, `select count(*) from devices where account_id = $1`, approver.AccountID) != 1 ||
		e.count(t, `select count(*) from sessions where account_id = $1`, approver.AccountID) != 1 {
		t.Fatal("a device or session was created")
	}
	e.unsuspend(t, approver.AccountID)
	if r := e.claim(l); r.Status != 200 {
		t.Fatalf("claim after unsuspend: %s", r)
	}
}

func TestPasskeySignInSuspended(t *testing.T) {
	e := newSignupEnv(t)
	first, a := e.signUp(t, "ana")
	e.suspend(t, first.AccountID)
	if _, status, code := e.signin(t, a, nil); status != 403 || code != "account_suspended" {
		t.Fatalf("signin: %d %s", status, code)
	}
	if e.count(t, `select count(*) from devices where account_id = $1`, first.AccountID) != 1 {
		t.Fatal("a device was created")
	}
	e.unsuspend(t, first.AccountID)
	if _, status, code := e.signin(t, a, nil); status != 200 {
		t.Fatalf("after unsuspend: %d %s", status, code)
	}
}

func TestAdminSuspendModule(t *testing.T) {
	d, f := testkit.NewDeps(t)
	m := identity.New(d)
	bob := testkit.Account(t, d, "bob")
	mac := testkit.Device(t, d, bob.AccountID, "mac")
	eve := testkit.Account(t, d, "eve")
	ctx := context.Background()
	if _, err := m.AdminSuspendAccount(ctx, core.NewID()); !errors.Is(err, core.ErrNotFound) {
		t.Fatalf("unknown: %v", err)
	}
	if _, err := m.AdminSuspendAccount(ctx, "x"); !errors.Is(err, core.ErrNotFound) {
		t.Fatalf("bad id: %v", err)
	}
	if _, err := m.AdminUnsuspendAccount(ctx, core.NewID()); !errors.Is(err, core.ErrNotFound) {
		t.Fatalf("unknown unsuspend: %v", err)
	}
	if changed, err := m.AdminUnsuspendAccount(ctx, bob.AccountID); err != nil || changed {
		t.Fatalf("unsuspend not suspended: %v %v", changed, err)
	}
	if changed, err := m.AdminSuspendAccount(ctx, bob.AccountID); err != nil || !changed {
		t.Fatalf("suspend: %v %v", changed, err)
	}
	got := map[string]int{}
	for _, x := range f.Live.Disconnected {
		got[x.DeviceID]++
	}
	if len(f.Live.Disconnected) != 2 || got[bob.DeviceID] != 1 || got[mac.DeviceID] != 1 || got[eve.DeviceID] != 0 {
		t.Fatalf("disconnected %+v", f.Live.Disconnected)
	}
	var at time.Time
	if err := d.DB.QueryRow(ctx, `select suspended_at from accounts where id = $1`, bob.AccountID).Scan(&at); err != nil || !at.Equal(d.Now()) {
		t.Fatalf("suspended_at %v %v", at, err)
	}
	if changed, err := m.AdminSuspendAccount(ctx, bob.AccountID); err != nil || changed {
		t.Fatalf("second suspend: %v %v", changed, err)
	}
	if len(f.Live.Disconnected) != 4 {
		t.Fatalf("second suspend should disconnect again: %+v", f.Live.Disconnected)
	}
	if changed, err := m.AdminUnsuspendAccount(ctx, bob.AccountID); err != nil || !changed {
		t.Fatalf("unsuspend: %v %v", changed, err)
	}
	if changed, err := m.AdminUnsuspendAccount(ctx, bob.AccountID); err != nil || changed {
		t.Fatalf("second unsuspend: %v %v", changed, err)
	}
}

// A repeat suspend is how an admin retries: it cuts the live connections again.
func TestAdminSuspendRetryDisconnectsAgain(t *testing.T) {
	d, f := testkit.NewDeps(t)
	m := identity.New(d)
	bob := testkit.Account(t, d, "bob")
	mac := testkit.Device(t, d, bob.AccountID, "mac")
	ctx := context.Background()
	if changed, err := m.AdminSuspendAccount(ctx, bob.AccountID); err != nil || !changed {
		t.Fatalf("suspend: %v %v", changed, err)
	}
	f.Live.Disconnected = nil
	if changed, err := m.AdminSuspendAccount(ctx, bob.AccountID); err != nil || changed {
		t.Fatalf("retry: %v %v", changed, err)
	}
	got := map[string]int{}
	for _, x := range f.Live.Disconnected {
		got[x.DeviceID]++
	}
	if len(f.Live.Disconnected) != 2 || got[bob.DeviceID] != 1 || got[mac.DeviceID] != 1 {
		t.Fatalf("retry disconnected %+v", f.Live.Disconnected)
	}
}
