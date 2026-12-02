import { api, el, clear, ready, notice, showError, formatTime, formatDuration, formatNumber, table, panel, badge, definitionList, setActions } from "./common.js";

const root = document.getElementById("overview");

function card(label, value, off) {
  return el("div", { className: "card" }, el("div", { className: "label" }, label), el("div", { className: off ? "value off" : "value" }, value));
}

function render(o) {
  clear(root);
  root.removeAttribute("aria-busy");
  const c = o.counts || {};
  const push = o.push || {};
  const calls = o.calls || {};
  const healthy = o.database === "ok";
  root.appendChild(
    el(
      "div",
      { className: "cards" },
      card("Accounts", formatNumber(c.accounts)),
      card("Devices", formatNumber(c.devices)),
      card("Conversations", formatNumber(c.conversations)),
      card("Messages today", formatNumber(c.messagesToday)),
      card("Live connections", formatNumber(o.connections)),
      card("Pushes sent", push.enabled ? formatNumber(push.sent) : "Off", !push.enabled),
      card("Pushes failed", push.enabled ? formatNumber(push.failed) : "Off", !push.enabled),
      card("Call relays", calls.enabled ? formatNumber((calls.relays || []).length) : "Off", !calls.enabled),
    ),
  );
  root.appendChild(
    panel(
      "Server",
      definitionList([
        ["Health", badge(healthy ? "Working" : "Database not answering", healthy ? "ok" : "bad")],
        ["Version", o.version || "unknown"],
        ["Go version", o.goVersion || "unknown"],
        ["Started", formatTime(o.startedAt)],
        ["Uptime", formatDuration(o.uptimeSeconds || 0)],
      ]),
    ),
  );
  const relays = el("section", { className: "panel" }, el("h2", {}, "Call relays"));
  if (!calls.enabled) {
    relays.appendChild(el("p", { className: "muted" }, "Calls are off on this server."));
  } else if ((calls.relays || []).length === 0) {
    relays.appendChild(el("p", { className: "muted" }, "No call relays are set up."));
  } else {
    const rows = calls.relays.map((r) => [
      r.host,
      r.region || "—",
      badge(r.healthy ? "Working" : "Not answering", r.healthy ? "ok" : "bad"),
      r.healthy && typeof r.rttMs === "number" ? r.rttMs + " ms" : "—",
    ]);
    relays.appendChild(table("Call relays", ["Host", "Region", "State", "Reply time"], rows));
  }
  root.appendChild(relays);
  root.appendChild(el("p", { className: "muted" }, "Updated " + new Date().toLocaleTimeString() + ". This page refreshes every 30 seconds."));
}

async function load(background) {
  try {
    render(await api("GET", "/admin/api/overview", undefined, { background }));
    notice("");
  } catch (err) {
    if (background && root.children.length > 0 && !root.querySelector(".state")) {
      notice(err.message || "Could not refresh.", true);
    } else {
      showError(root, err, () => load(false));
    }
  }
}

await ready;
const refresh = el("button", { type: "button", className: "secondary" }, "Refresh");
refresh.addEventListener("click", () => load(false));
setActions(refresh);
await load(false);
window.setInterval(() => {
  if (document.visibilityState === "visible") load(true);
}, 30000);
document.addEventListener("visibilitychange", () => {
  if (document.visibilityState === "visible") load(true);
});
