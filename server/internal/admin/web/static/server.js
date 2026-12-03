import { api, el, clear, ready, showError, definitionList, onOff, panel } from "./common.js";

const root = document.getElementById("server");

const WORDS = { url: "URL", id: "ID", ip: "IP", dns: "DNS", smtp: "SMTP", turn: "TURN", ios: "iOS", relays: "call servers", relay: "call server" };
const VALUES = { e2ee: "End-to-end encrypted" };

// humanize turns "trustProxy" or "max_devices" into "Trust proxy".
function humanize(key) {
  const words = key
    .replace(/([a-z0-9])([A-Z])/g, "$1 $2")
    .replace(/[_-]+/g, " ")
    .toLowerCase()
    .split(" ")
    .map((w) => WORDS[w] || w);
  const text = words.join(" ");
  return text.charAt(0).toUpperCase() + text.slice(1);
}

function isPlain(v) {
  return v === null || typeof v !== "object";
}

// value shows any JSON value as words, never as raw JSON.
function value(v) {
  if (v === null || v === undefined || v === "") return "—";
  if (typeof v === "boolean") return onOff(v);
  if (Array.isArray(v)) {
    if (v.length === 0) return "None";
    if (v.every(isPlain)) return v.map((x) => (typeof x === "boolean" ? onOff(x) : String(x))).join(", ");
    return el("ul", {}, v.map((x) => el("li", {}, value(x))));
  }
  if (typeof v === "object") return facts(v);
  return VALUES[v] || String(v);
}

function facts(obj) {
  return definitionList(Object.entries(obj).map(([k, v]) => [humanize(k), value(v)]));
}

function section(title, obj) {
  root.appendChild(panel(title, obj && typeof obj === "object" && Object.keys(obj).length > 0 ? facts(obj) : el("p", { className: "muted" }, "Nothing to show.")));
}

async function load() {
  try {
    const s = await api("GET", "/admin/api/server");
    clear(root);
    root.removeAttribute("aria-busy");
    const settings = s.settings || {};
    const labKey = Object.keys(settings).find((k) => /lab/i.test(k));
    const banner = document.getElementById("lab-banner");
    clear(banner);
    if (labKey && settings[labKey] === true) {
      banner.appendChild(
        el(
          "div",
          { className: "banner", role: "alert" },
          el("strong", {}, "Lab mode is on. "),
          "Anyone with shell access can sign in as anyone. Turn it off.",
        ),
      );
    }
    root.appendChild(el("p", { className: "muted intro" }, "Read-only. Edit the policy file and restart to change it."));
    section("Settings", settings);
    section("Policy", s.policy);
    section("Server information", s.info);
  } catch (err) {
    showError(root, err, load);
  }
}

await ready;
await load();
