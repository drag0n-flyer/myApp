import { api, el, clear, ready, fail, notice, showError, formatTime, definitionList, table, panel, emptyState, badge, confirmDialog, withBusy, focusOn } from "./common.js";

const root = document.getElementById("account");
const id = new URLSearchParams(window.location.search).get("id");

const REASONS = [
  ["user_request", "The user asked"],
  ["abuse", "Abuse"],
  ["other", "Other"],
];
const PLATFORMS = { iphone: "iPhone", mac: "Mac", android: "Android" };

async function signOutDevice(acc, dev, button) {
  const ok = await confirmDialog(
    "Sign out " + dev.name + " from " + acc.username + "? That device is signed out now and has to sign in again.",
    null,
    { title: "Sign out this device", confirmLabel: "Sign out device", danger: true },
  );
  if (!ok) return;
  await withBusy(button, async () => {
    try {
      await api("POST", "/admin/api/accounts/" + encodeURIComponent(acc.id) + "/devices/" + encodeURIComponent(dev.id) + "/revoke");
      notice("Device signed out.");
      await load();
      focusOn(document.getElementById("devices-title"));
    } catch (err) {
      fail(err);
    }
  });
}

async function deleteAccount(acc, button) {
  const select = el("select", { id: "delete-reason" }, REASONS.map(([v, l]) => el("option", { value: v }, l)));
  const extra = el("div", { className: "field" }, el("label", { for: "delete-reason" }, "Reason"), select);
  const ok = await confirmDialog(
    "This deletes the account " + acc.username + " and all its devices. It cannot be undone.",
    acc.username,
    { title: "Delete account", confirmLabel: "Delete account", extra, danger: true },
  );
  if (!ok) return;
  await withBusy(button, async () => {
    try {
      await api("POST", "/admin/api/accounts/" + encodeURIComponent(acc.id) + "/delete", {
        confirmUsername: acc.username,
        reason: select.value,
      });
      window.location.href = "accounts.html?deleted=1";
    } catch (err) {
      fail(err);
    }
  });
}

async function suspendAccount(acc, button) {
  const select = el("select", { id: "suspend-reason" }, REASONS.map(([v, l]) => el("option", { value: v }, l)));
  const extra = el("div", { className: "field" }, el("label", { for: "suspend-reason" }, "Reason"), select);
  const ok = await confirmDialog(
    acc.username + " will not be able to use this server until you lift the suspension. Nothing is deleted: devices, keys and chats stay, and messages wait for them. Devices that are connected now are disconnected.",
    null,
    { title: "Suspend account", confirmLabel: "Suspend account", extra, danger: true },
  );
  if (!ok) return;
  await withBusy(button, async () => {
    try {
      await api("POST", "/admin/api/accounts/" + encodeURIComponent(acc.id) + "/suspend", { reason: select.value });
      notice("Account suspended.");
      await load();
      window.scrollTo(0, 0);
      focusOn(root.querySelector(".suspended-notice h2"));
    } catch (err) {
      fail(err);
    }
  });
}

async function liftSuspension(acc, button) {
  const ok = await confirmDialog(
    acc.username + " will be able to use this server again, on the same devices, with no new sign-in.",
    null,
    { title: "Lift suspension", confirmLabel: "Lift suspension" },
  );
  if (!ok) return;
  await withBusy(button, async () => {
    try {
      await api("POST", "/admin/api/accounts/" + encodeURIComponent(acc.id) + "/unsuspend", {});
      notice("Suspension lifted.");
      await load();
      window.scrollTo(0, 0);
      focusOn(root.querySelector("h2"));
    } catch (err) {
      fail(err);
    }
  });
}

function render(acc) {
  clear(root);
  root.removeAttribute("aria-busy");
  document.title = acc.username + " - Server admin";
  const heading = document.querySelector(".topbar h1");
  if (heading) heading.textContent = acc.username;
  const devices = acc.devices || [];
  if (acc.suspended) {
    const lift = el("button", { type: "button", className: "primary" }, "Lift suspension");
    lift.addEventListener("click", () => liftSuspension(acc, lift));
    root.appendChild(
      el(
        "section",
        { className: "panel suspended-notice", role: "status" },
        el("h2", {}, "Suspended since " + formatTime(acc.suspendedAt)),
        el("p", {}, "This account cannot use the server. Its devices, keys and chats are kept."),
        el("div", { className: "actions start" }, lift),
      ),
    );
  }
  root.appendChild(
    panel(
      "Details",
      definitionList([
        ["Username", acc.suspended ? el("span", {}, acc.username, " ", badge("Suspended", "warn")) : acc.username],
        ["Display name", acc.displayName],
        ["Email", acc.email],
        ["Created", formatTime(acc.createdAt)],
        ["Devices", String(devices.length)],
      ]),
    ),
  );
  const devPanel = el("section", { className: "panel flush" }, el("h2", { className: "panel-title", id: "devices-title" }, "Devices"));
  if (devices.length === 0) {
    devPanel.appendChild(emptyState("No devices", "This account is not signed in anywhere.", "server"));
  } else {
    const body = devices.map((d) => {
      const b = el("button", { type: "button", className: "secondary", "aria-label": "Sign out this device: " + d.name }, "Sign out");
      b.addEventListener("click", () => signOutDevice(acc, d, b));
      return [d.name, badge(PLATFORMS[d.platform] || d.platform), formatTime(d.createdAt), formatTime(d.lastSeenAt), b];
    });
    devPanel.appendChild(table("Devices", ["Name", "Type", "Added", "Last seen", "Action"], body));
  }
  root.appendChild(devPanel);
  if (!acc.suspended) {
    const sus = el("button", { type: "button", className: "secondary" }, "Suspend account");
    sus.addEventListener("click", () => suspendAccount(acc, sus));
    root.appendChild(
      el(
        "section",
        { className: "panel" },
        el("h2", {}, "Suspend account"),
        el("p", { className: "muted" }, "Stops this account from using the server. Nothing is deleted, and you can lift it later."),
        el("div", { className: "actions start" }, sus),
      ),
    );
  }
  const del = el("button", { type: "button", className: "danger" }, "Delete account");
  del.addEventListener("click", () => deleteAccount(acc, del));
  root.appendChild(
    el(
      "section",
      { className: "panel danger-zone" },
      el("h2", {}, "Delete account"),
      el("p", { className: "muted" }, "Deleting an account removes it and its devices for good. You will be asked to type the username."),
      el("div", { className: "actions start" }, del),
    ),
  );
}

async function load() {
  try {
    render(await api("GET", "/admin/api/accounts/" + encodeURIComponent(id)));
  } catch (err) {
    showError(root, err.status === 404 ? Object.assign(err, { message: "That account does not exist." }) : err, load);
  }
}

await ready;
if (!id) {
  clear(root);
  notice("No account was chosen. Go back to the account search.", true);
} else {
  await load();
}
