// CamShield admin dashboard
// Plain JavaScript (ES modules) + Firebase + Leaflet. No build step needed.

import { firebaseConfig } from "./firebase-config.js";
import { initializeApp } from "https://www.gstatic.com/firebasejs/10.14.1/firebase-app.js";
import {
  getAuth, onAuthStateChanged, signInWithEmailAndPassword, signOut,
} from "https://www.gstatic.com/firebasejs/10.14.1/firebase-auth.js";
import {
  getFirestore, collection, doc, query, orderBy, limit, onSnapshot,
  addDoc, updateDoc, deleteDoc, setDoc, getDoc, serverTimestamp, Timestamp,
} from "https://www.gstatic.com/firebasejs/10.14.1/firebase-firestore.js";

// ---------------------------------------------------------------------------
// Setup
// ---------------------------------------------------------------------------
const $ = (id) => document.getElementById(id);

if (!firebaseConfig.apiKey || firebaseConfig.apiKey === "PASTE_HERE") {
  $("setup-warning").classList.remove("hidden");
  throw new Error("Firebase config missing: edit js/firebase-config.js");
}

const fb = initializeApp(firebaseConfig);
const auth = getAuth(fb);
const db = getFirestore(fb);

const ONLINE_MS = 2 * 60 * 1000;          // device counts as online if seen in the last 2 min
const CODE_TTL_MS = 10 * 60 * 1000;       // pairing codes expire after 10 min
const DEFAULT_VIEW = { center: [24.8149, 46.7114], zoom: 12 }; // Imam Mohammad Ibn Saud Islamic University, Riyadh

const COLORS = { red: "#EF4444", green: "#22C55E", gray: "#71717A" };

const state = { zones: [], devices: [], events: [] };
let unsubscribers = [];

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------
function esc(value) {
  return String(value ?? "").replace(/[&<>"']/g, (c) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  }[c]));
}

function toDate(ts) {
  if (!ts) return null;
  if (typeof ts.toDate === "function") return ts.toDate();
  return null;
}

function fmtTime(ts) {
  const d = toDate(ts);
  return d ? d.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }) : "—";
}

function fmtDateTime(ts) {
  const d = toDate(ts);
  return d ? d.toLocaleString([], { month: "short", day: "numeric", hour: "2-digit", minute: "2-digit" }) : "—";
}

function fmtAgo(ts) {
  const d = toDate(ts);
  if (!d) return "Never";
  const s = Math.round((Date.now() - d.getTime()) / 1000);
  if (s < 60) return "Just now";
  if (s < 3600) return `${Math.round(s / 60)} min ago`;
  if (s < 86400) return `${Math.round(s / 3600)} h ago`;
  return fmtDateTime(ts);
}

function isOnline(device) {
  const d = toDate(device.lastSeen);
  return !!d && Date.now() - d.getTime() < ONLINE_MS;
}

function cameraPill(device) {
  if (!isOnline(device)) return `<span class="pill pill-gray"><span class="dot dot-gray"></span>Offline</span>`;
  return device.cameraLocked
    ? `<span class="pill pill-red"><span class="dot dot-red"></span>Locked</span>`
    : `<span class="pill pill-green"><span class="dot dot-green"></span>Unlocked</span>`;
}

function describeEvent(e) {
  switch (e.type) {
    case "ENTER": return { what: `entered ${esc(e.zoneName)}`, result: "Camera locked", cls: "red-text" };
    case "EXIT": return { what: `left ${esc(e.zoneName)}`, result: "Camera unlocked", cls: "green-text" };
    case "FAKE_LOCATION": return { what: "used a fake GPS app", result: "Camera locked", cls: "red-text" };
    case "PAIRED": return { what: "linked a new phone", result: "Device enrolled", cls: "muted" };
    default: return { what: esc(e.type), result: "", cls: "muted" };
  }
}

function pointsOf(layer) {
  const ring = layer.getLatLngs()[0] || [];
  return ring.map((ll) => ({ lat: +ll.lat.toFixed(7), lng: +ll.lng.toFixed(7) }));
}

// ---------------------------------------------------------------------------
// Auth
// ---------------------------------------------------------------------------
$("login-form").addEventListener("submit", async (ev) => {
  ev.preventDefault();
  const err = $("login-error");
  err.classList.add("hidden");
  try {
    await signInWithEmailAndPassword(auth, $("login-email").value.trim(), $("login-password").value);
  } catch (e) {
    err.textContent = "Wrong email or password.";
    err.classList.remove("hidden");
    console.error(e);
  }
});

$("logout").addEventListener("click", () => signOut(auth));

onAuthStateChanged(auth, async (user) => {
  // An account is an administrator only if admins/{uid} exists (created in the Firebase console).
  // Phones sign in anonymously and are never administrators.
  let isAdmin = false;
  if (user && !user.isAnonymous) {
    try {
      isAdmin = (await getDoc(doc(db, "admins", user.uid))).exists();
    } catch (e) {
      console.error(e);
    }
    if (!isAdmin) {
      const err = $("login-error");
      err.textContent = "This account is not an administrator.";
      err.classList.remove("hidden");
      await signOut(auth);
      return;
    }
  }
  $("login-view").classList.toggle("hidden", isAdmin);
  $("app-view").classList.toggle("hidden", !isAdmin);
  if (isAdmin) {
    $("signed-in-as").textContent = `Signed in as ${user.email}`;
    startListening();
    route();
  } else {
    stopListening();
  }
});

// ---------------------------------------------------------------------------
// Live data from Firestore
// ---------------------------------------------------------------------------
function startListening() {
  stopListening();
  unsubscribers.push(onSnapshot(collection(db, "zones"), (snap) => {
    state.zones = snap.docs.map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => String(a.name).localeCompare(String(b.name)));
    renderAll();
  }, (e) => console.error("zones", e)));

  unsubscribers.push(onSnapshot(collection(db, "devices"), (snap) => {
    state.devices = snap.docs.map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => String(a.employeeName).localeCompare(String(b.employeeName)));
    renderAll();
  }, (e) => console.error("devices", e)));

  unsubscribers.push(onSnapshot(query(collection(db, "events"), orderBy("at", "desc"), limit(200)), (snap) => {
    state.events = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    renderAll();
  }, (e) => console.error("events", e)));

  // Refresh "x min ago" and online/offline every 30 s
  const timer = setInterval(renderAll, 30_000);
  unsubscribers.push(() => clearInterval(timer));
}

function stopListening() {
  unsubscribers.forEach((u) => u());
  unsubscribers = [];
}

function renderAll() {
  renderStats();
  renderOverviewZones();
  renderOverviewEvents();
  renderDevicesTable();
  renderEventsTable();
  renderZonesList();
  renderOverviewMap();
  renderZonesMap();
}

// ---------------------------------------------------------------------------
// Routing (#overview, #zones, #devices, #events, #enroll)
// ---------------------------------------------------------------------------
const PAGES = ["overview", "zones", "devices", "events", "enroll"];
window.addEventListener("hashchange", route);

function route() {
  const page = PAGES.includes(location.hash.slice(1)) ? location.hash.slice(1) : "overview";
  PAGES.forEach((p) => $(`page-${p}`).classList.toggle("hidden", p !== page));
  document.querySelectorAll(".topbar nav a").forEach((a) => a.classList.toggle("active", a.dataset.page === page));
  if (page === "overview") ensureOverviewMap();
  if (page === "zones") ensureZonesMap();
  if (page !== "zones") cancelZoneEdit();
  setTimeout(() => { maps.overview?.invalidateSize(); maps.zones?.invalidateSize(); }, 0);
}

// ---------------------------------------------------------------------------
// Overview
// ---------------------------------------------------------------------------
function renderStats() {
  const active = state.zones.filter((z) => z.isActive).length;
  const online = state.devices.filter(isOnline);
  $("stat-zones").textContent = active;
  $("stat-zones-total").textContent = `of ${state.zones.length}`;
  $("stat-devices").textContent = state.devices.length;
  $("stat-online").textContent = `${online.length} online`;
  $("stat-locked").textContent = online.filter((d) => d.cameraLocked).length;
  $("stat-unlocked").textContent = online.filter((d) => !d.cameraLocked).length;
}

function devicesInside(zoneId) {
  return state.devices.filter((d) => isOnline(d) && d.zoneId === zoneId).length;
}

function renderOverviewZones() {
  const el = $("overview-zones");
  if (!state.zones.length) {
    el.innerHTML = `<div class="empty">No zones yet. <a href="#zones">Draw your first zone</a>.</div>`;
    return;
  }
  el.innerHTML = state.zones.map((z) => {
    const n = devicesInside(z.id);
    return `<div class="list-item">
      <div class="list-row"><span class="list-title">${esc(z.name)}</span>
        ${z.isActive ? `<span class="pill pill-red">Active</span>` : `<span class="pill pill-gray">Inactive</span>`}</div>
      <div class="list-sub">${(z.points || []).length} points · ${z.isActive ? (n ? `${n} device${n > 1 ? "s" : ""} inside` : "no devices inside") : "not enforced"}</div>
    </div>`;
  }).join("");
}

function renderOverviewEvents() {
  const el = $("overview-events");
  const list = state.events.slice(0, 8);
  if (!list.length) { el.innerHTML = `<div class="empty">No events yet.</div>`; return; }
  el.innerHTML = list.map((e) => {
    const d = describeEvent(e);
    return `<div class="event"><time>${fmtTime(e.at)}</time><div>
      <div class="what"><b>${esc(e.employeeName || "Device")}</b> ${d.what}</div>
      <div class="result ${d.cls}">${d.result}</div></div></div>`;
  }).join("");
}

// ---------------------------------------------------------------------------
// Devices & events tables
// ---------------------------------------------------------------------------
function renderDevicesTable() {
  const el = $("devices-table");
  if (!state.devices.length) {
    el.innerHTML = `<tr><td colspan="6" class="muted">No devices yet. <a href="#enroll">Enroll a device</a>.</td></tr>`;
    return;
  }
  el.innerHTML = state.devices.map((d) => `<tr>
    <td class="strong">${esc(d.employeeName || "—")}</td>
    <td class="muted">${esc(d.model || "—")}</td>
    <td>${cameraPill(d)}</td>
    <td>${isOnline(d) && d.zoneName ? esc(d.zoneName) : `<span class="muted">None</span>`}</td>
    <td class="muted">${fmtAgo(d.lastSeen)}</td>
    <td><button class="btn btn-danger btn-sm" data-remove-device="${esc(d.id)}" type="button">Remove</button></td>
  </tr>`).join("");
}

$("devices-table").addEventListener("click", async (ev) => {
  const id = ev.target.closest("[data-remove-device]")?.dataset.removeDevice;
  if (!id) return;
  const device = state.devices.find((d) => d.id === id);
  if (!confirm(`Remove ${device?.employeeName || "this device"} from CamShield?`)) return;
  await deleteDoc(doc(db, "devices", id));
});

function renderEventsTable() {
  const el = $("events-table");
  if (!state.events.length) { el.innerHTML = `<tr><td colspan="5" class="muted">No events yet.</td></tr>`; return; }
  el.innerHTML = state.events.map((e) => {
    const d = describeEvent(e);
    return `<tr>
      <td class="muted">${fmtDateTime(e.at)}</td>
      <td class="strong">${esc(e.employeeName || "—")}</td>
      <td>${d.what}</td>
      <td>${esc(e.zoneName || "—")}</td>
      <td class="${d.cls}">${d.result}</td>
    </tr>`;
  }).join("");
}

// ---------------------------------------------------------------------------
// Maps
// ---------------------------------------------------------------------------
const maps = { overview: null, zones: null };
const layers = { overviewZones: null, overviewDevices: null, zones: null };
const fitted = { overview: false, zones: false };
const polygonById = {};

function makeMap(elementId) {
  const map = L.map(elementId, { zoomControl: true }).setView(DEFAULT_VIEW.center, DEFAULT_VIEW.zoom);
  L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxNativeZoom: 19,
    maxZoom: 20,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
  }).addTo(map);
  return map;
}

function zoneStyle(z) {
  return z.isActive
    ? { color: COLORS.red, weight: 3, fillColor: COLORS.red, fillOpacity: 0.18 }
    : { color: COLORS.gray, weight: 2.5, dashArray: "8 6", fillColor: COLORS.gray, fillOpacity: 0.08 };
}

function drawZones(group, { skipId } = {}) {
  group.clearLayers();
  const out = {};
  state.zones.forEach((z) => {
    if (z.id === skipId || !Array.isArray(z.points) || z.points.length < 3) return;
    const poly = L.polygon(z.points.map((p) => [p.lat, p.lng]), zoneStyle(z));
    poly.bindTooltip(esc(z.name) + (z.isActive ? "" : " · inactive"), {
      permanent: true, direction: "center", className: `zone-label${z.isActive ? "" : " off"}`,
    });
    poly.addTo(group);
    out[z.id] = poly;
  });
  return out;
}

function fitTo(map, key) {
  if (fitted[key]) return;
  const pts = [];
  state.zones.forEach((z) => (z.points || []).forEach((p) => pts.push([p.lat, p.lng])));
  if (!pts.length) state.devices.forEach((d) => { if (typeof d.lat === "number") pts.push([d.lat, d.lng]); });
  if (!pts.length) return;
  map.fitBounds(L.latLngBounds(pts).pad(0.3), { maxZoom: 18 });
  fitted[key] = true;
}

function ensureOverviewMap() {
  if (maps.overview) return;
  maps.overview = makeMap("overview-map");
  layers.overviewZones = L.layerGroup().addTo(maps.overview);
  layers.overviewDevices = L.layerGroup().addTo(maps.overview);
  renderOverviewMap();
}

function renderOverviewMap() {
  if (!maps.overview) return;
  drawZones(layers.overviewZones);
  layers.overviewDevices.clearLayers();
  state.devices.forEach((d) => {
    if (typeof d.lat !== "number" || typeof d.lng !== "number") return;
    const online = isOnline(d);
    const color = !online ? COLORS.gray : d.cameraLocked ? COLORS.red : COLORS.green;
    if (online && d.cameraLocked) {
      L.circleMarker([d.lat, d.lng], { radius: 18, stroke: false, fillColor: color, fillOpacity: 0.2 }).addTo(layers.overviewDevices);
    }
    L.circleMarker([d.lat, d.lng], { radius: 8, color: "#0B0C0F", weight: 3, fillColor: color, fillOpacity: 1 })
      .bindTooltip(esc(d.employeeName || "Device"), { permanent: true, direction: "right", offset: [10, 0], className: "device-label" })
      .addTo(layers.overviewDevices);
  });
  fitTo(maps.overview, "overview");
}

// ---------------------------------------------------------------------------
// Zones page: list + draw / edit
// ---------------------------------------------------------------------------
let editing = null; // { mode: "new" | "edit", id?, layer, drawer? }

function ensureZonesMap() {
  if (maps.zones) return;
  maps.zones = makeMap("zones-map");
  layers.zones = L.layerGroup().addTo(maps.zones);

  maps.zones.on(L.Draw.Event.CREATED, (ev) => {
    $("draw-hint").classList.add("hidden");
    const layer = ev.layer;
    layer.setStyle({ color: COLORS.red, weight: 3, fillColor: COLORS.red, fillOpacity: 0.25 });
    layer.addTo(maps.zones);
    layer.editing.enable();                 // drag points to adjust
    layer.on("edit", () => showPoints(layer));
    editing = { mode: "new", layer };
    openZoneForm("New zone", "", true);
    showPoints(layer);
  });

  renderZonesMap();
}

function renderZonesMap() {
  if (!maps.zones) return;
  Object.keys(polygonById).forEach((k) => delete polygonById[k]);
  Object.assign(polygonById, drawZones(layers.zones, { skipId: editing?.id }));
  fitTo(maps.zones, "zones");
}

function renderZonesList() {
  const el = $("zones-list");
  if (!state.zones.length) {
    el.innerHTML = `<div class="empty">No zones yet. Click “+ New zone” and draw on the map.</div>`;
    return;
  }
  el.innerHTML = state.zones.map((z) => `<div class="list-item${editing?.id === z.id ? " selected" : ""}">
    <div class="list-row"><span class="list-title">${esc(z.name)}</span>
      ${z.isActive ? `<span class="pill pill-red">Active</span>` : `<span class="pill pill-gray">Inactive</span>`}</div>
    <div class="list-sub">${(z.points || []).length} points · ${devicesInside(z.id)} device(s) inside</div>
    <div class="zone-actions">
      <button class="btn btn-ghost" data-zone-action="show" data-id="${esc(z.id)}" type="button">Show</button>
      <button class="btn btn-ghost" data-zone-action="edit" data-id="${esc(z.id)}" type="button">Edit</button>
      <button class="btn btn-ghost" data-zone-action="toggle" data-id="${esc(z.id)}" type="button">${z.isActive ? "Turn off" : "Turn on"}</button>
      <button class="btn btn-danger" data-zone-action="delete" data-id="${esc(z.id)}" type="button">Delete</button>
    </div>
  </div>`).join("");
}

$("zones-list").addEventListener("click", async (ev) => {
  const btn = ev.target.closest("[data-zone-action]");
  if (!btn) return;
  const zone = state.zones.find((z) => z.id === btn.dataset.id);
  if (!zone) return;
  const action = btn.dataset.zoneAction;

  if (action === "show") {
    const poly = polygonById[zone.id];
    if (poly) maps.zones.fitBounds(poly.getBounds().pad(0.4), { maxZoom: 19 });
  }
  if (action === "edit") startEditZone(zone);
  if (action === "toggle") await updateDoc(doc(db, "zones", zone.id), { isActive: !zone.isActive, updatedAt: serverTimestamp() });
  if (action === "delete") {
    if (!confirm(`Delete the zone “${zone.name}”? Devices inside it will be unlocked.`)) return;
    if (editing?.id === zone.id) cancelZoneEdit();
    await deleteDoc(doc(db, "zones", zone.id));
  }
});

$("new-zone").addEventListener("click", () => {
  cancelZoneEdit();
  ensureZonesMap();
  const drawer = new L.Draw.Polygon(maps.zones, {
    allowIntersection: false,
    showArea: false,
    shapeOptions: { color: COLORS.red, weight: 3, fillColor: COLORS.red, fillOpacity: 0.25 },
  });
  drawer.enable();
  editing = { mode: "drawing", drawer };
  $("draw-hint").classList.remove("hidden");
});

function startEditZone(zone) {
  cancelZoneEdit();
  const layer = L.polygon(zone.points.map((p) => [p.lat, p.lng]),
    { color: COLORS.red, weight: 3, fillColor: COLORS.red, fillOpacity: 0.25 }).addTo(maps.zones);
  editing = { mode: "edit", id: zone.id, layer };
  renderZonesMap();      // hides the original while editing
  renderZonesList();
  layer.editing.enable();
  layer.on("edit", () => showPoints(layer));
  maps.zones.fitBounds(layer.getBounds().pad(0.4), { maxZoom: 19 });
  openZoneForm("Edit zone", zone.name, !!zone.isActive);
  showPoints(layer);
}

function openZoneForm(title, name, active) {
  $("zone-form-title").textContent = title;
  $("zone-name").value = name;
  $("zone-active").checked = active;
  $("zone-error").classList.add("hidden");
  $("zone-form").classList.remove("hidden");
  $("zone-name").focus();
}

function showPoints(layer) {
  const pts = pointsOf(layer);
  $("zone-points-info").textContent = `${pts.length} points · drag a point on the map to adjust`;
  $("zone-points").innerHTML = pts.map((p, i) =>
    `<div><b>${String.fromCharCode(65 + (i % 26))}</b><span>${p.lat.toFixed(5)}, ${p.lng.toFixed(5)}</span></div>`).join("");
}

function cancelZoneEdit() {
  if (editing?.drawer) editing.drawer.disable();
  if (editing?.layer) {
    editing.layer.editing?.disable();
    maps.zones?.removeLayer(editing.layer);
  }
  const wasEditing = !!editing;
  editing = null;
  $("draw-hint").classList.add("hidden");
  $("zone-form").classList.add("hidden");
  if (wasEditing) { renderZonesMap(); renderZonesList(); }
}

$("zone-cancel").addEventListener("click", cancelZoneEdit);

$("zone-form").addEventListener("submit", async (ev) => {
  ev.preventDefault();
  if (!editing?.layer) return;
  const name = $("zone-name").value.trim();
  const points = pointsOf(editing.layer);
  const err = $("zone-error");
  if (!name) { err.textContent = "Give the zone a name."; err.classList.remove("hidden"); return; }
  if (points.length < 3) { err.textContent = "A zone needs at least 3 points."; err.classList.remove("hidden"); return; }

  const data = { name, isActive: $("zone-active").checked, points, updatedAt: serverTimestamp() };
  try {
    if (editing.mode === "edit") {
      await updateDoc(doc(db, "zones", editing.id), data);
    } else {
      await addDoc(collection(db, "zones"), { ...data, createdAt: serverTimestamp() });
    }
    cancelZoneEdit();
  } catch (e) {
    console.error(e);
    err.textContent = "Couldn't save. Check your connection and Firestore rules.";
    err.classList.remove("hidden");
  }
});

// ---------------------------------------------------------------------------
// Enroll: one-time pairing code
// ---------------------------------------------------------------------------
let codeWatch = null;
let codeTimer = null;

$("enroll-form").addEventListener("submit", async (ev) => {
  ev.preventDefault();
  const btn = ev.submitter;
  if (btn) btn.disabled = true;
  try {
    const employeeName = $("emp-name").value.trim();
    const code = await createPairingCode({
      employeeName,
      employeeId: $("emp-id").value.trim(),
      protection: {
        keepLocationOn: $("p-location").checked,
        lockOnMock: $("p-mock").checked,
        blockUninstall: $("p-uninstall").checked,
      },
    });
    showCode(code, employeeName);
  } catch (e) {
    console.error(e);
    $("code-box").innerHTML = `<div class="error">Couldn't create a code. Check your connection and Firestore rules.</div>`;
  } finally {
    if (btn) btn.disabled = false;
  }
});

async function createPairingCode(info) {
  for (let attempt = 0; attempt < 5; attempt++) {
    const code = String(Math.floor(100000 + Math.random() * 900000));
    const ref = doc(db, "pairingCodes", code);
    if ((await getDoc(ref)).exists()) continue;
    await setDoc(ref, {
      ...info,
      used: false,
      createdAt: serverTimestamp(),
      expiresAt: Timestamp.fromMillis(Date.now() + CODE_TTL_MS),
    });
    return code;
  }
  throw new Error("Could not find a free code");
}

function showCode(code, name) {
  codeWatch?.();
  clearInterval(codeTimer);
  const expires = Date.now() + CODE_TTL_MS;
  const digits = code.split("").map((d, i) => (i === 3 ? `<span class="gap"></span>` : "") + `<span>${d}</span>`).join("");
  $("code-box").innerHTML = `
    <div class="muted">Pairing code for <b style="color:var(--text)">${esc(name)}</b></div>
    <div class="code" aria-label="Pairing code ${code.split("").join(" ")}">${digits}</div>
    <div id="code-status" class="live"><span class="dot dot-green"></span><span id="code-status-text">Waiting for the phone…</span></div>`;

  const tick = () => {
    const left = Math.max(0, expires - Date.now());
    const m = Math.floor(left / 60000);
    const s = String(Math.floor((left % 60000) / 1000)).padStart(2, "0");
    const t = $("code-status-text");
    if (!t) return;
    if (left === 0) {
      t.textContent = "Expired. Create a new code.";
      clearInterval(codeTimer);
    } else {
      t.textContent = `Waiting for the phone… expires in ${m}:${s}`;
    }
  };
  tick();
  codeTimer = setInterval(tick, 1000);

  codeWatch = onSnapshot(doc(db, "pairingCodes", code), (snap) => {
    if (!snap.exists() || !snap.data().used) return;
    clearInterval(codeTimer);
    codeWatch?.();
    $("code-status").innerHTML = `<span class="dot dot-green"></span><span class="green-text">Linked to ${esc(name)} ✓ <a href="#devices">See devices</a></span>`;
    $("enroll-form").reset();
  });
}
