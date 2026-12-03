package admin

import (
	"context"
	"errors"
	"strings"
	"testing"
	"time"

	"github.com/drag0n-flyer/myApp/server/internal/core"
	"github.com/drag0n-flyer/myApp/server/internal/testkit"
)

func TestAdminSuspendAccount(t *testing.T) {
	m, d, f := newAccountEnv(t)
	bob := testkit.Account(t, d, "bob")
	testkit.Device(t, d, bob.AccountID, "mac")
	eve := testkit.Account(t, d, "eve")
	sus := "/admin/api/accounts/" + bob.AccountID + "/suspend"
	unsus := "/admin/api/accounts/" + bob.AccountID + "/unsuspend"

	for _, bad := range []any{
		map[string]string{"reason": "x"}, map[string]string{}, map[string]string{"reason": ""}, nil,
	} {
		if rec := call(t, m, "POST", sus, bad); rec.Code != 400 || errCode(rec) != "bad_request" {
			t.Errorf("%v: %d %s", bad, rec.Code, rec.Body.String())
		}
	}
	if rec := call(t, m, "POST", "/admin/api/accounts/"+core.NewID()+"/suspend", map[string]string{"reason": "abuse"}); rec.Code != 404 {
		t.Errorf("unknown suspend: %d", rec.Code)
	}
	if rec := call(t, m, "POST", "/admin/api/accounts/nope/suspend", map[string]string{"reason": "abuse"}); rec.Code != 404 {
		t.Errorf("bad id suspend: %d", rec.Code)
	}
	if rec := call(t, m, "POST", "/admin/api/accounts/"+core.NewID()+"/unsuspend", map[string]any{}); rec.Code != 404 {
		t.Errorf("unknown unsuspend: %d", rec.Code)
	}
	if auditCount(t, d, "account.suspend") != 0 || len(f.Live.Disconnected) != 0 {
		t.Fatal("a refused request changed something")
	}

	// Lifting a suspension that is not there succeeds and writes nothing.
	if rec := call(t, m, "POST", unsus, map[string]any{}); rec.Code != 204 {
		t.Fatalf("unsuspend of a normal account: %d", rec.Code)
	}
	if auditCount(t, d, "account.unsuspend") != 0 {
		t.Error("audit entry for a no-op unsuspend")
	}

	if rec := call(t, m, "POST", sus, map[string]string{"reason": "abuse"}); rec.Code != 204 {
		t.Fatal(rec.Code, rec.Body.String())
	}
	if call(t, m, "POST", sus, map[string]string{"reason": "other"}).Code != 204 {
		t.Fatal("second suspend not 204")
	}
	if auditCount(t, d, "account.suspend") != 1 {
		t.Errorf("suspend audit entries = %d, want 1", auditCount(t, d, "account.suspend"))
	}
	if rowCount(t, d, `select count(*) from admin_audit where action = 'account.suspend' and target = $1 and detail->>'reason' = 'abuse'`, bob.AccountID) != 1 {
		t.Error("audit entry lacks target or reason")
	}
	if len(f.Live.Disconnected) != 4 { // each suspend call cuts both devices
		t.Errorf("disconnected %+v", f.Live.Disconnected)
	}
	if rowCount(t, d, `select count(*) from accounts where id = $1 and suspended_at is not null`, eve.AccountID) != 0 {
		t.Error("another account was suspended")
	}

	if call(t, m, "POST", unsus, map[string]any{}).Code != 204 || call(t, m, "POST", unsus, map[string]any{}).Code != 204 {
		t.Fatal("unsuspend not 204")
	}
	if auditCount(t, d, "account.unsuspend") != 1 {
		t.Errorf("unsuspend audit entries = %d, want 1", auditCount(t, d, "account.unsuspend"))
	}
}

func TestAccountsShowSuspended(t *testing.T) {
	m, d, _ := newAccountEnv(t)
	ana := testkit.Account(t, d, "ana")
	bob := testkit.Account(t, d, "bob")
	at := time.Date(2026, 12, 3, 10, 0, 0, 0, time.UTC)
	mustExec(t, d, `update accounts set suspended_at = $2 where id = $1`, bob.AccountID, at)

	var list struct {
		Accounts []struct {
			Username  string
			Suspended bool
		}
	}
	decodeBody(t, call(t, m, "GET", "/admin/api/accounts", nil), &list)
	if len(list.Accounts) != 2 || list.Accounts[0].Suspended || !list.Accounts[1].Suspended {
		t.Fatalf("list %+v", list)
	}
	type detail struct {
		Suspended   bool
		SuspendedAt *time.Time
	}
	var one detail
	decodeBody(t, call(t, m, "GET", "/admin/api/accounts/"+bob.AccountID, nil), &one)
	if !one.Suspended || one.SuspendedAt == nil || !one.SuspendedAt.Equal(at) {
		t.Fatalf("suspended detail %+v", one)
	}
	rec := call(t, m, "GET", "/admin/api/accounts/"+ana.AccountID, nil)
	one = detail{}
	decodeBody(t, rec, &one)
	if one.Suspended || one.SuspendedAt != nil {
		t.Fatalf("normal detail %+v", one)
	}
	if !strings.Contains(rec.Body.String(), `"suspendedAt":null`) {
		t.Errorf("suspendedAt is not an explicit null: %s", rec.Body)
	}
}

// failingIdentity reports a change and then an error, as AdminSuspendAccount
// does when a step after the commit fails.
type failingIdentity struct{ Identity }

func (failingIdentity) AdminSuspendAccount(context.Context, string) (bool, error) {
	return true, errors.New("device list failed")
}

func TestSuspendFailureAfterCommitStillAudits(t *testing.T) {
	m, d, _ := newAccountEnv(t)
	bob := testkit.Account(t, d, "bob")
	m.src.Identity = failingIdentity{m.src.Identity}
	rec := call(t, m, "POST", "/admin/api/accounts/"+bob.AccountID+"/suspend", map[string]string{"reason": "abuse"})
	if rec.Code != 500 {
		t.Fatalf("status %d", rec.Code)
	}
	if auditCount(t, d, "account.suspend") != 1 {
		t.Fatal("no audit entry after a change followed by an error")
	}
}
