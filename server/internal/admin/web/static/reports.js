import { api, el, clear, ready, notice, showError, formatTime, formatNumber, table, emptyState, loading, badge, withBusy } from "./common.js";

const list = document.getElementById("report-list");
const more = document.getElementById("more");
const count = document.getElementById("count");
const select = document.getElementById("state");

let rows = [];
let next = null;

const name = (v, fallback) => (v === null || v === undefined ? fallback : v);
const REASONS = { spam: "Spam", abuse: "Abuse", other: "Other" };

function render() {
  clear(list);
  list.removeAttribute("aria-busy");
  if (rows.length === 0) {
    const open = select.value === "open";
    list.appendChild(
      emptyState(open ? "No open reports" : "No reports to show", open ? "When someone reports an account, it shows up here." : "Try another filter.", "reports"),
    );
  } else {
    const body = rows.map((r) => [
      el("a", { href: "report.html?id=" + encodeURIComponent(r.id) }, formatTime(r.createdAt)),
      REASONS[r.reason] || r.reason,
      r.reportedUsername === null || r.reportedUsername === undefined
        ? "deleted account"
        : el("a", { href: "account.html?id=" + encodeURIComponent(r.reportedAccountID) }, r.reportedUsername),
      name(r.reporterUsername, "deleted"),
      String(r.messageCount),
      r.hasNote ? "Yes" : "No",
      r.handledAt ? badge("Handled", "ok") : badge("Open", "warn"),
    ]);
    list.appendChild(table("Reports", ["Reported", "Reason", "Reported account", "Reporter", "Shared messages", "Note", "State"], body));
  }
  count.textContent = rows.length === 0 ? "" : "Showing " + formatNumber(rows.length) + (next === null ? "" : " so far");
  more.hidden = next === null;
}

async function load(append) {
  const params = new URLSearchParams({ state: select.value });
  if (append && next) params.set("after", next);
  try {
    const data = await api("GET", "/admin/api/reports?" + params.toString());
    rows = append ? rows.concat(data.reports || []) : data.reports || [];
    next = data.next || null;
    render();
  } catch (err) {
    if (append) notice(err.message, true);
    else showError(list, err, () => load(false));
  }
}

select.addEventListener("change", () => {
  notice("");
  clear(list).appendChild(loading());
  more.hidden = true;
  load(false);
});
more.addEventListener("click", () => withBusy(more, () => load(true)));

await ready;
await load(false);
