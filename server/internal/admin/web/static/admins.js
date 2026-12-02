import { api, el, clear, ready, fail, notice, showError, formatTime, table, confirmDialog, emptyState, badge, withBusy, formError, setActions, field } from "./common.js";

const list = document.getElementById("admin-list");
const form = document.getElementById("add-form");
const dialog = document.getElementById("add-dialog");

let me = null;
let rows = [];

function path(a, suffix) {
  return "/admin/api/admins/" + encodeURIComponent(a.id) + (suffix || "");
}

function checkPassword(password, confirm) {
  if ([...password].length < 12) return "The password must be at least 12 characters.";
  if (confirm !== undefined && password !== confirm) return "The two passwords are not the same.";
  return null;
}

async function toggle(a, button) {
  const disabling = !a.disabled;
  if (disabling) {
    const ok = await confirmDialog(
      "Disable " + a.username + "? They are signed out now and cannot sign in until you enable them again.",
      null,
      { title: "Disable admin", confirmLabel: "Disable", danger: true },
    );
    if (!ok) return;
  }
  await withBusy(button, async () => {
    try {
      await api("POST", path(a, disabling ? "/disable" : "/enable"));
      notice(a.username + (disabling ? " is disabled." : " is enabled."));
      await reload();
    } catch (err) {
      fail(err);
    }
  });
}

async function resetPassword(a, own) {
  const pw = field("New password", "password", "new-password", { hint: "At least 12 characters." });
  const again = field("Confirm new password", "password", "new-password");
  const ok = await confirmDialog(
    own
      ? "Choose a new password. You will be signed out everywhere and must sign in again."
      : "Choose a new password for " + a.username + ". They are signed out everywhere.",
    null,
    {
      title: own ? "Change your password" : "Reset password for " + a.username,
      confirmLabel: "Change password",
      extra: el("div", {}, pw.node, again.node),
      validate: () => checkPassword(pw.input.value, again.input.value),
      focus: pw.input,
    },
  );
  if (!ok) return;
  try {
    await api("POST", path(a, "/password"), { password: pw.input.value });
    if (own) {
      window.location.href = "login.html?changed=1";
      return;
    }
    notice("Password changed for " + a.username + ".");
  } catch (err) {
    fail(err);
  }
}

async function remove(a, button) {
  const ok = await confirmDialog(
    "Remove " + a.username + "? They are signed out now and cannot sign in again. This cannot be undone.",
    null,
    { title: "Remove admin", confirmLabel: "Remove", danger: true },
  );
  if (!ok) return;
  await withBusy(button, async () => {
    try {
      await api("DELETE", path(a));
      notice(a.username + " is removed.");
      await reload();
    } catch (err) {
      fail(err);
    }
  });
}

// turnOnTwoStep walks through the setup: secret and QR code, then a code.
async function turnOnTwoStep() {
  const pw = field("Your password", "password", "current-password");
  const askPassword = await confirmDialog("Enter your password to start setting up two-step sign-in.", null, {
    title: "Turn on two-step sign-in",
    confirmLabel: "Continue",
    extra: pw.node,
    validate: () => (pw.input.value === "" ? "Enter your password." : null),
    focus: pw.input,
  });
  if (!askPassword) return;
  let start;
  try {
    start = await api("POST", "/admin/api/me/totp/start", { password: pw.input.value });
  } catch (err) {
    fail(err);
    return;
  }
  const code = field("Code from the app", "text", "one-time-code", { inputMode: "numeric", pattern: "[0-9 ]*" });
  const qr = el("img", {
    src: "/admin/api/me/totp/qr?t=" + Date.now(),
    alt: "QR code for your authenticator app",
    width: "256",
    height: "256",
  });
  const extra = el(
    "div",
    {},
    qr,
    el("p", { className: "muted" }, "Or type this key into the app by hand:"),
    el("p", {}, el("code", {}, start.secret)),
    code.node,
  );
  const ok = await confirmDialog(
    "Scan the picture with an authenticator app, then enter the 6-digit code it shows. If you lose the app, another person with command-line access can turn this off for you.",
    null,
    {
      title: "Turn on two-step sign-in",
      confirmLabel: "Turn on",
      extra,
      validate: () => (/^[0-9]{6}$/.test(code.input.value.replace(/\s+/g, "")) ? null : "Enter the 6-digit code."),
      focus: code.input,
    },
  );
  if (!ok) return;
  try {
    await api("POST", "/admin/api/me/totp/enable", { code: code.input.value.replace(/\s+/g, "") });
    notice("Two-step sign-in is on.");
    await reload();
  } catch (err) {
    fail(err);
  }
}

async function turnOffTwoStep() {
  const pw = field("Your password", "password", "current-password");
  const code = field("Current code from the app", "text", "one-time-code", { inputMode: "numeric", pattern: "[0-9 ]*" });
  const ok = await confirmDialog("Enter your password and a current code to turn two-step sign-in off.", null, {
    title: "Turn off two-step sign-in",
    confirmLabel: "Turn off",
    danger: true,
    extra: el("div", {}, pw.node, code.node),
    validate: () => (pw.input.value === "" || code.input.value.trim() === "" ? "Enter your password and the current code." : null),
    focus: pw.input,
  });
  if (!ok) return;
  try {
    await api("POST", "/admin/api/me/totp/disable", { password: pw.input.value, code: code.input.value.replace(/\s+/g, "") });
    notice("Two-step sign-in is off.");
    await reload();
  } catch (err) {
    fail(err);
  }
}

function button(label, aria, onClick, className) {
  const b = el("button", { type: "button", className: className || "secondary", "aria-label": aria }, label);
  b.addEventListener("click", () => onClick(b));
  return b;
}

function actions(a) {
  if (me && a.username === me) {
    return el(
      "div",
      { className: "actions-cell" },
      button("Change password", "Change your password", () => resetPassword(a, true)),
      a.twoStep
        ? button("Turn off two-step", "Turn off two-step sign-in", turnOffTwoStep)
        : button("Turn on two-step", "Turn on two-step sign-in", turnOnTwoStep),
    );
  }
  return el(
    "div",
    { className: "actions-cell" },
    button(a.disabled ? "Enable" : "Disable", (a.disabled ? "Enable " : "Disable ") + a.username, (b) => toggle(a, b)),
    button("Reset password", "Reset password for " + a.username, () => resetPassword(a, false)),
    button("Remove", "Remove " + a.username, (b) => remove(a, b), "danger-outline"),
  );
}

function render() {
  clear(list);
  list.removeAttribute("aria-busy");
  if (rows.length === 0) {
    list.appendChild(emptyState("No admins", "Add an admin to give someone access to this dashboard.", "admins"));
    return;
  }
  const body = rows.map((a) => [
    el("span", {}, a.username, me && a.username === me ? " " : "", me && a.username === me ? badge("You", "ok") : null, me && a.username === me ? el("span", { className: "visually-hidden" }, "(you)") : null),
    a.disabled ? badge("Disabled", "bad") : badge("Active", "ok"),
    a.twoStep ? badge("On", "ok") : badge("Off"),
    formatTime(a.createdAt),
    formatTime(a.lastLoginAt),
    actions(a),
  ]);
  list.appendChild(table("Admins", ["Username", "State", "Two-step sign-in", "Added", "Last signed in", "Actions"], body));
}

async function reload() {
  try {
    const data = await api("GET", "/admin/api/admins");
    rows = data.admins || [];
    render();
  } catch (err) {
    showError(list, err, reload);
  }
}

document.getElementById("add-cancel").addEventListener("click", () => dialog.close());
dialog.addEventListener("click", (e) => {
  if (e.target === dialog) dialog.close();
});

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  const username = document.getElementById("new-username").value.trim().toLowerCase();
  const password = document.getElementById("new-password").value;
  const confirm = document.getElementById("new-confirm").value;
  if (!/^[a-z0-9._-]{3,32}$/.test(username)) {
    formError(form, "The username must be 3 to 32 characters: letters, digits, dot, underscore or hyphen.");
    return;
  }
  const problem = checkPassword(password, confirm);
  if (problem) {
    formError(form, problem);
    return;
  }
  formError(form, "");
  await withBusy(document.getElementById("add-admin"), async () => {
    try {
      await api("POST", "/admin/api/admins", { username, password });
      form.reset();
      dialog.close();
      notice("Added " + username + ".");
      await reload();
    } catch (err) {
      formError(form, err.message || "Something went wrong.");
    }
  });
});

const session = await ready;
me = session.username || null;
const add = el("button", { type: "button" }, "Add admin");
add.addEventListener("click", () => {
  form.reset();
  formError(form, "");
  dialog.showModal();
  document.getElementById("new-username").focus();
});
setActions(add);
await reload();
