import { api, el, clear, ready, fail, notice, showError, formatTime, formatNumber, table, confirmDialog, announce, emptyState, loading, badge, withBusy, formError, setActions, toast, focusOn } from "./common.js";

const list = document.getElementById("invite-list");
const more = document.getElementById("more");
const count = document.getElementById("count");
const showAll = document.getElementById("show-all");
const dialog = document.getElementById("invite-dialog");
const form = document.getElementById("invite-form");
const submit = document.getElementById("invite-submit");
const created = document.getElementById("created");
const fields = document.getElementById("invite-fields");
const errorBox = document.getElementById("invite-error");

let rows = [];
let next = null;

const STATE_WORDS = { active: "Active", "used up": "Used up", expired: "Expired", revoked: "Revoked" };
const STATE_KIND = { active: "ok", "used up": "neutral", expired: "warn", revoked: "bad" };

async function revoke(inv, button) {
  const ok = await confirmDialog("Revoke invite " + inv.codePrefix + "? Nobody can use it to sign up after this.", null, {
    title: "Revoke invite",
    confirmLabel: "Revoke",
    danger: true,
  });
  if (!ok) return;
  await withBusy(button, async () => {
    try {
      await api("POST", "/admin/api/invites/" + encodeURIComponent(inv.id) + "/revoke");
      notice("Invite revoked.");
      await reload();
      focusOn(list.querySelector(".table-wrap") || list);
    } catch (err) {
      fail(err);
    }
  });
}

function render() {
  clear(list);
  list.removeAttribute("aria-busy");
  if (rows.length === 0) {
    list.appendChild(
      emptyState(
        showAll.checked ? "No invites yet" : "No active invites",
        "Create an invite to let someone sign up on this server.",
        "invites",
      ),
    );
  } else {
    const body = rows.map((inv) => {
      let action = "—";
      if (inv.state === "active") {
        action = el("button", { type: "button", className: "secondary", "aria-label": "Revoke invite " + inv.codePrefix }, "Revoke");
        action.addEventListener("click", () => revoke(inv, action));
      }
      return [
        el("code", {}, inv.codePrefix),
        badge(STATE_WORDS[inv.state] || inv.state, STATE_KIND[inv.state]),
        inv.state === "active" ? String(inv.usesLeft) : "—",
        formatTime(inv.createdAt),
        formatTime(inv.expiresAt),
        action,
      ];
    });
    list.appendChild(table("Invites", ["Code", "State", "Uses left", "Created", "Expires", "Action"], body));
  }
  count.textContent = rows.length === 0 ? "" : "Showing " + formatNumber(rows.length) + (next === null ? "" : " so far");
  more.hidden = next === null;
}

// fetchPage loads one page; the server filters by state.
async function fetchPage() {
  const params = new URLSearchParams({ state: showAll.checked ? "all" : "active" });
  if (next) params.set("after", next);
  const data = await api("GET", "/admin/api/invites?" + params.toString());
  rows = rows.concat(data.invites || []);
  next = data.next || null;
}

async function reload() {
  rows = [];
  next = null;
  try {
    await fetchPage();
    render();
  } catch (err) {
    showError(list, err, reload);
  }
}

more.addEventListener("click", () =>
  withBusy(more, async () => {
    try {
      await fetchPage();
      render();
    } catch (err) {
      fail(err);
    }
  }),
);

showAll.addEventListener("change", () => {
  clear(list).appendChild(loading());
  more.hidden = true;
  reload();
});

// The dialog: first the form, then the one-time link.
function openDialog() {
  form.reset();
  created.hidden = true;
  fields.hidden = false;
  submit.hidden = false;
  formError(form, "");
  document.getElementById("invite-cancel").textContent = "Cancel";
  dialog.showModal();
  document.getElementById("uses").focus();
}

document.getElementById("invite-cancel").addEventListener("click", () => dialog.close());
dialog.addEventListener("click", (e) => {
  if (e.target === dialog) dialog.close();
});

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  const uses = Number(document.getElementById("uses").value);
  const days = Number(document.getElementById("days").value);
  if (!Number.isInteger(uses) || uses < 1 || uses > 100) {
    formError(form, "Uses must be a whole number from 1 to 100.");
    return;
  }
  if (!Number.isInteger(days) || days < 1 || days > 90) {
    formError(form, "Days must be a whole number from 1 to 90.");
    return;
  }
  formError(form, "");
  await withBusy(submit, async () => {
    try {
      const made = await api("POST", "/admin/api/invites", { uses, days });
      const field = document.getElementById("invite-link");
      field.value = made.link;
      fields.hidden = true;
      created.hidden = false;
      submit.hidden = true;
      document.getElementById("invite-cancel").textContent = "Done";
      field.focus();
      field.select();
      toast("Invite created.");
      await reload();
    } catch (err) {
      formError(form, err.message || "Something went wrong.");
    }
  });
});

document.getElementById("copy-link").addEventListener("click", async () => {
  const field = document.getElementById("invite-link");
  field.select();
  try {
    await navigator.clipboard.writeText(field.value);
    toast("Link copied.");
  } catch (e) {
    announce("Press Control+C to copy the selected link.");
  }
});

await ready;
const add = el("button", { type: "button" }, "New invite");
add.addEventListener("click", openDialog);
setActions(add);
await reload();
