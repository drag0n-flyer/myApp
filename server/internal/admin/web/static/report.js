import { api, el, clear, ready, fail, notice, showError, formatTime, definitionList, panel, badge, withBusy, focusOn } from "./common.js";

const root = document.getElementById("report");
const id = new URLSearchParams(window.location.search).get("id");

const name = (v, fallback) => (v === null || v === undefined ? fallback : v);
const REASONS = { spam: "Spam", abuse: "Abuse", other: "Other" };

// accountLink opens the account page, unless the account is gone.
function accountLink(id, username, gone) {
  if (!id || username === null || username === undefined) return gone;
  return el("a", { href: "account.html?id=" + encodeURIComponent(id) }, username);
}

async function markHandled(button) {
  await withBusy(button, async () => {
    try {
      await api("POST", "/admin/api/reports/" + encodeURIComponent(id) + "/handle");
      notice("Report marked as handled.");
      await load();
      focusOn(root.querySelector("h2"));
    } catch (err) {
      fail(err);
    }
  });
}

function render(r) {
  clear(root);
  root.removeAttribute("aria-busy");
  const handled = Boolean(r.handledAt);
  const button = el("button", { type: "button", disabled: handled }, handled ? "Already handled" : "Mark handled");
  button.addEventListener("click", () => markHandled(button));
  root.appendChild(
    panel(
      "Report",
      definitionList([
        ["State", handled ? badge("Handled " + formatTime(r.handledAt), "ok") : badge("Open", "warn")],
        ["Reported", formatTime(r.createdAt)],
        ["Reason", REASONS[r.reason] || r.reason],
        ["Reported account", accountLink(r.reportedAccountID, r.reportedUsername, "deleted account")],
        ["Reporter", accountLink(r.reporterAccountID, r.reporterUsername, "deleted")],
        ["Conversation ID", r.conversationID ? el("code", {}, r.conversationID) : null],
        ["Shared messages", String(r.messageCount)],
        ["Note", r.hasNote ? "Yes" : "No"],
        ["Handled by (admin id)", r.handledBy ? el("code", {}, r.handledBy) : null],
      ]),
      el("div", { className: "actions" }, button),
    ),
  );
}

async function load() {
  try {
    render(await api("GET", "/admin/api/reports/" + encodeURIComponent(id)));
  } catch (err) {
    showError(root, err.status === 404 ? Object.assign(err, { message: "That report does not exist." }) : err, load);
  }
}

await ready;
if (!id) {
  clear(root);
  notice("No report was chosen. Go back to the reports.", true);
} else {
  await load();
}
