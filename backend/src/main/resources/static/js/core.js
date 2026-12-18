/* ══════════════════════════════════════
   STATE
══════════════════════════════════════ */
const state = {
  worlds: [],
  events: [],
  epochs: [],
  undated: [],
  items: [],
  auth: { loggedIn: false, isAdmin: false, userId: null, username: null, colorHex: null, mustChangePassword: false },
  ui: {
    activeWorldId: null,
    activeTags: new Set(),
    activeChars: new Set(),
    activeTypes: new Set(),
    tagsCollapsed: true,
    charsCollapsed: true,
    compact: false,
    currentPage: 'timeline',
    detailId: null,
    detailSource: null,
    sortKey: null,
    sortDir: 1,
    activeItemTags: new Set(),
    searchText: '',
    minPrice: 0,
    maxPrice: Infinity,
    dragId: null,
    dragSource: null,
    itemPage: 0,
    wikiActiveWorldId: null,
    wikiSearchText: '',
    wikiSearchTimer: null,
    wikiEditId: null,
    wikiPendingImages: [],
    wikiExistingImages: [],
    wikiTypeFilter: new Set(),
    wikiFilterPanelOpen: false,
    wikiView: 'hierarchy',
    wikiCollapsedTypes: new Set(),
    wikiCollapsedNodes: new Set(),
    wikiEditParentId: null,
    collapsedEpochs: new Set(),
    epochDraftColor: '#c8a84b',
  },
  wikiTitles: [],
  wikiAllEntries: [],
  wikiFullGraph: null,
  ideas: {
    list:          [],
    tagFilter:     new Set(),
    sortByVotes:   false,
    compact:       false,
    onlyMine:      false,
    detailId:      null,
    commentsExpanded: false,
  },
  map: {
    pois:              [],
    poiTypes:          [],
    activeTool:        'interact',
    ruler:             null,
    rulerStep:         0,
    rulerStart:        null,
    bgUrl:             null,
    bgScale:           1.0,
    zoom:              1.0,
    panX:              0,
    panY:              0,
    editPoiId:         null,
    pendingX:          null,
    pendingY:          null,
    selectedGesinnung: null,
  },
};

// Modal edit state
let editId       = null;
let editSource   = null; // 'tl'|'undated'|'item'|'item-del'|'tl-del'|'undated-del'|'drop'|'world'|'world-del'|'login'|'ep'|'ep-del'
let editItemId   = null;
let editWorldId  = null;
let editEpochId  = null;
let dropEventId  = null;   // undated event id being dropped
let dropAfterEventId = null; // predecessor event id (null = top)
let undatedMode  = false;
let mouseDownX   = 0;
let mouseDownY   = 0;
let didDrag      = false;

/* ══════════════════════════════════════
   API WRAPPER
══════════════════════════════════════ */
async function api(method, path, body) {
  const res = await fetch('/api' + path, {
    method,
    headers: body ? { 'Content-Type': 'application/json' } : {},
    body: body ? JSON.stringify(body) : undefined,
    credentials: 'include'
  });
  if (res.status === 401) { showLoginModal(); throw new Error('Unauthorized'); }
  if (!res.ok) { const err = await res.json().catch(() => ({})); throw new Error(err.error || 'Request failed'); }
  if (res.status === 204) return null;
  return res.json();
}

async function apiUpload(path, formData) {
  const res = await fetch('/api' + path, {
    method: 'POST',
    body: formData,
    credentials: 'include'
  });
  if (res.status === 401) { showLoginModal(); throw new Error('Unauthorized'); }
  if (!res.ok) { const err = await res.json().catch(() => ({})); throw new Error(err.error || 'Upload failed'); }
  return res.json();
}

/* ══════════════════════════════════════
   THEME / NAV
══════════════════════════════════════ */
function applyThemeFromStorage() {
  const saved = localStorage.getItem('theme') || 'dark';
  document.documentElement.dataset.theme = saved;
  const btn = document.getElementById('theme-btn');
  if (btn) btn.textContent = saved === 'dark' ? '\u263E' : '\u2600\uFE0E';
}

function toggleTheme() {
  const next = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
  document.documentElement.dataset.theme = next;
  localStorage.setItem('theme', next);
  const btn = document.getElementById('theme-btn');
  if (btn) btn.textContent = next === 'dark' ? '\u263E' : '\u2600\uFE0E';
}

/* ══════════════════════════════════════
   URL ROUTING
══════════════════════════════════════ */

/**
 * Builds a pathname string for the given world, section, and optional sub-ID.
 * @param {number|null} worldId
 * @param {string} section  'timeline' | 'wiki' | 'map' | 'items'
 * @param {number|null} [subId]
 * @returns {string}
 */
function buildUrl(worldId, section, subId) {
  if (!worldId || section === 'items') return '/';
  const base = `/world/${worldId}/${section}`;
  return subId ? `${base}/${subId}` : base;
}

/**
 * Parses window.location.pathname into a routing descriptor used by navigateToUrl().
 *
 * Supported patterns:
 *   /ideas              → { page: 'ideas',    worldId: null, subId: null }
 *   /ideas/{id}         → { page: 'ideas',    worldId: null, subId: id }
 *   /world/{w}/timeline/{id} → { page: 'timeline', worldId: w, subId: id }
 *   /world/{w}/wiki/{id}     → { page: 'wiki',     worldId: w, subId: id }
 *   /world/{w}/map           → { page: 'map',      worldId: w, subId: null }
 *   anything else            → { page: 'items',    worldId: null, subId: null }
 *
 * @returns {{ page: string, worldId: number|null, subId: number|null }}
 */
function parseUrl() {
  // Ideas deep links: /ideas or /ideas/{id}
  const mi = window.location.pathname.match(/^\/ideas(?:\/(\d+))?/);
  if (mi) return { page: 'ideas', worldId: null, subId: mi[1] ? parseInt(mi[1], 10) : null };

  // World-scoped pages: timeline, wiki, map
  const m = window.location.pathname.match(/^\/world\/(\d+)\/(timeline|wiki|map)(?:\/(\d+))?/);
  if (m) {
    return {
      page:    m[2],
      worldId: parseInt(m[1], 10),
      subId:   m[3] ? parseInt(m[3], 10) : null,
    };
  }

  // Default: Marktplatz (items)
  return { page: 'items', worldId: null, subId: null };
}

/**
 * Pushes a new entry onto the browser history stack.
 * @param {string} path
 */
function pushUrl(path) {
  history.pushState(null, '', path);
}

/**
 * Navigates the app to the state described by a parsed URL.
 * Sets world/page state directly (does not go through selectWorld) to avoid
 * double-pushes. When push=true, updates the browser URL.
 *
 * @param {{ page: string, worldId: number|null, subId: number|null }} parsed
 * @param {boolean} push  true when user-initiated; false on startup / popstate
 */
async function navigateToUrl({ page, worldId, subId }, push) {
  console.debug('[navigateToUrl] →', { page, worldId, subId, push });

  if (page === 'items') {
    if (push) pushUrl('/');
    showPage('items');
    console.debug('[navigateToUrl] ← items');
    return;
  }

  // Ideas page is world-agnostic — handle before the world-resolution logic below.
  if (page === 'ideas') {
    // Only logged-in users may access the Ideenkammer.
    if (!state.auth.loggedIn) {
      if (push) pushUrl('/');
      showPage('items');
      console.debug('[navigateToUrl] ← ideas, not logged in, fallback to items');
      return;
    }
    // push=false on startup and popstate — the URL is already correct in those cases.
    if (push) pushUrl(subId ? `/ideas/${subId}` : '/ideas');
    showPage('ideas');            // sets up the DOM: page visibility, nav active state
    closeIdeaDetail(false);       // reset panel state without pushing URL (already set above)
    await initIdeasPage();        // loads ideas list; must finish before opening a detail panel
    if (subId) await openIdeaDetail(subId, false); // false = URL was already set above
    renderTopNavWorlds();
    console.debug('[navigateToUrl] ← ideas');
    return;
  }

  const world = worldId ? state.worlds.find(w => w.id === worldId) : null;

  // Guests can only navigate to worlds the server already returned (guestCanRead filter).
  if (!state.auth.loggedIn && !world) {
    if (push) pushUrl('/');
    showPage('items');
    console.debug('[navigateToUrl] ← guest, no accessible world, fallback to items');
    return;
  }

  if (!world) {
    if (push) pushUrl('/');
    showPage('items');
    console.debug('[navigateToUrl] ← unknown world, fallback to items');
    return;
  }

  // Update world state without triggering selectWorld's own URL push
  const worldChanged = state.ui.activeWorldId !== worldId;
  const storedEpochCollapse = localStorage.getItem('collapsedEpochs_' + worldId);
  if (worldChanged) {
    state.ui.activeWorldId     = worldId;
    state.ui.wikiActiveWorldId = worldId;
    localStorage.setItem('activeWorldId', worldId);
    state.events  = [];
    state.undated = [];
    state.epochs  = [];
    state.ui.activeTags  = new Set();
    state.ui.activeChars = new Set();
    state.ui.activeTypes = new Set();
    state.ui.collapsedEpochs = new Set(storedEpochCollapse ? JSON.parse(storedEpochCollapse) : []);
  }

  // Redirect to first enabled section if the requested page is disabled for this world
  if (!isSectionEnabled(world, page)) {
    const fallback = firstEnabledSection(world);
    if (fallback && fallback !== page) {
      console.debug('[navigateToUrl] page disabled, redirecting to', fallback);
      return navigateToUrl({ page: fallback, worldId, subId: null }, push);
    }
    // All sections disabled — fall through and show nothing
  }

  if (page === 'timeline') {
    if (worldChanged || !state.events.length) {
      try {
        const [ev, und, eps] = await Promise.all([
          api('GET', `/worlds/${worldId}/events`),
          api('GET', `/worlds/${worldId}/events/unpositioned`),
          api('GET', `/worlds/${worldId}/epochs`),
        ]);
        // Stale-check: bail if another navigation changed the world while we were loading
        if (state.ui.activeWorldId !== worldId) return;
        state.events  = ev  || [];
        state.undated = und || [];
        state.epochs  = eps || [];
        if (!storedEpochCollapse) {
          state.ui.collapsedEpochs = defaultCollapsedEpochs(state.events, state.epochs);
        }
      } catch (e) { console.error('[navigateToUrl] load events failed', e); }
    }
    if (state.ui.activeWorldId !== worldId) return;
    if (push) pushUrl(buildUrl(worldId, 'timeline', subId));
    showPage('timeline');
    renderTimeline();
    if (subId) {
      const inTl      = state.events.find(e => e.id === subId);
      const inUndated = !inTl && state.undated.find(e => e.id === subId);
      if (inTl)           { populateDetail(subId, 'tl');      openDetailPanel(); }
      else if (inUndated) { populateDetail(subId, 'undated'); openDetailPanel(); }
    }

  } else if (page === 'wiki') {
    if (push) pushUrl(buildUrl(worldId, 'wiki', subId));
    showPage('wiki');
    if (subId) await loadWikiArticle(subId, true);

  } else if (page === 'map') {
    if (push) pushUrl(buildUrl(worldId, 'map'));
    showPage('map');
  }

  renderTopNavWorlds();
  console.debug('[navigateToUrl] ← done', page);
}

function showPage(p) {
  if (p === 'config' && !state.auth.isAdmin)  return;
  if (p === 'users'  && !state.auth.isAdmin)  return;
  if (p === 'ideas'  && !state.auth.loggedIn) return;
  state.ui.currentPage = p;
  document.querySelectorAll('.page').forEach(x => x.classList.remove('active'));
  document.querySelectorAll('.nav-link').forEach(x => x.classList.remove('active'));
  const pageEl = document.getElementById('page-' + p);
  if (pageEl) pageEl.classList.add('active');

  if (p === 'items') {
    const navEl = document.getElementById('nav-items');
    if (navEl) navEl.classList.add('active');
  } else if (p === 'ideas') {
    const navEl = document.getElementById('nav-ideas');
    if (navEl) navEl.classList.add('active');
  } else if (state.ui.activeWorldId) {
    const navEl = document.getElementById('nav-world-' + state.ui.activeWorldId);
    if (navEl) navEl.classList.add('active');
  }

  // Sync mobile bottom tab bar
  document.querySelectorAll('.mob-tab').forEach(t => t.classList.remove('active'));
  const mobTab = document.querySelector(`#mobile-bottom-nav [data-page="${p}"]`);
  if (mobTab) mobTab.classList.add('active');

  if (p !== 'timeline') closeDetail();
  if (p !== 'ideas') closeIdeaDetail();
  if (p === 'items')  renderItems();
  if (p === 'users')  renderUsers();
  if (p === 'wiki')   initWikiPage();
  if (p === 'config') renderConfigWorlds();
  if (p === 'map')    initMapPage();
  // initIdeasPage is NOT called here — callers of showPage('ideas') invoke it themselves
  // so they can await it before opening a detail panel (needed for deep link support).

  renderSectionTabs();
  updateMobHeaderTitle(p);
}

/**
 * Updates the mobile header title to "Astral Library – <section>".
 * World-scoped pages show the active world name; top-level pages show their own label.
 */
function updateMobHeaderTitle(p) {
  const el = document.getElementById('mob-header-title');
  if (!el) return;
  const worldName = (state.worlds.find(w => w.id === state.ui.activeWorldId) || {}).name;
  const labels = { items: 'Marktplatz', ideas: 'Ideenkammer', users: 'Benutzer', config: 'Einstellungen' };
  const section = labels[p] || worldName || '';
  el.textContent = section ? `Astral Library - ${section}` : 'Astral Library';
}

/* ══════════════════════════════════════
   AUTH VISIBILITY
══════════════════════════════════════ */

/** Returns true if the current user (logged-in or guest) may create/edit content in the active world. */
function canEditActiveWorld() {
  if (state.auth.isAdmin) return true;
  const w = state.worlds.find(w => w.id === state.ui.activeWorldId);
  if (state.auth.loggedIn) return w?.userCanEdit !== false;
  return w?.guestCanEdit === true;
}

/** Returns true if the current user may delete content in the active world. */
function canDeleteActiveWorld() {
  if (state.auth.isAdmin) return true;
  const w = state.worlds.find(w => w.id === state.ui.activeWorldId);
  if (state.auth.loggedIn) return w?.userCanDelete !== false;
  return w?.guestCanDelete === true;
}

function applyAuthUI() {
  const { loggedIn, isAdmin, username } = state.auth;
  const activeWorld = state.worlds.find(w => w.id === state.ui.activeWorldId);
  const canEditWorld   = isAdmin || (loggedIn ? activeWorld?.userCanEdit   !== false : activeWorld?.guestCanEdit   === true);
  const canDeleteWorld = isAdmin || (loggedIn ? activeWorld?.userCanDelete !== false : activeWorld?.guestCanDelete === true);

  document.querySelectorAll('.admin-only').forEach(el => {
    el.style.display = isAdmin ? '' : 'none';
  });
  document.querySelectorAll('.user-action-only').forEach(el => {
    el.style.display = loggedIn ? '' : 'none';
  });
  document.querySelectorAll('.world-edit-only').forEach(el => {
    el.style.display = canEditWorld ? '' : 'none';
  });
  document.querySelectorAll('.world-delete-only').forEach(el => {
    el.style.display = canDeleteWorld ? '' : 'none';
  });

  const btnLogin = document.getElementById('btn-login');
  const navUser  = document.getElementById('nav-user');
  if (btnLogin) btnLogin.style.display = loggedIn ? 'none' : '';
  if (navUser) {
    navUser.style.display = loggedIn ? '' : 'none';
    navUser.textContent   = username || '';
  }
  syncDrawerUserBtn();
}

// keep old name as alias so nothing else breaks
function updateAdminVisibility() { applyAuthUI(); }

/**
 * Triggers a browser download of the wiki export ZIP for the given world.
 * Uses a temporary anchor element to initiate the download without a fetch call.
 * @param {number} worldId  ID of the world to export
 */
function exportWorldWiki(worldId) {
  console.debug('[exportWorldWiki] →', worldId);
  const a = document.createElement('a');
  a.href = `/api/export/worlds/${worldId}/wiki`;
  a.download = '';
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  console.debug('[exportWorldWiki] ← download triggered');
}

/**
 * Triggers a browser download of the full items export as a Markdown file.
 * Uses a temporary anchor element to initiate the download without a fetch call.
 */
function exportItems() {
  console.debug('[exportItems] →');
  const a = document.createElement('a');
  a.href = '/api/export/items';
  a.download = '';
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  console.debug('[exportItems] ← download triggered');
}

/* ══════════════════════════════════════
   AUTH — LOGIN / LOGOUT
══════════════════════════════════════ */

/**
 * Opens the shared modal configured for login.
 */
function showLoginModal() {
  editSource = 'login';
  document.getElementById('m-title').textContent = 'Anmelden';
  showForms(false, false, false, false, false, true);
  setSaveBtn('Anmelden', false);
  document.getElementById('fl-u').value = '';
  document.getElementById('fl-p').value = '';
  const errEl = document.getElementById('fl-err');
  if (errEl) errEl.style.display = 'none';
  const rememberEl = document.getElementById('fl-remember');
  if (rememberEl) rememberEl.checked = false;
  openModal();
}

/** Closes the login modal. */
function hideLoginModal() {
  closeModal();
}

/**
 * Authenticates against the API and updates auth state.
 * On success, reloads to Marktplatz (or shows the password-change overlay for forced resets).
 * @param {string} username
 * @param {string} password
 */
async function doLogin(username, password, rememberMe = false) {
  console.debug('[doLogin] →', username, 'rememberMe:', rememberMe);
  try {
    const result = await api('POST', '/login', { username, password, rememberMe });
    state.auth = {
      loggedIn: true,
      isAdmin: result.admin || false,
      userId: result.userId || null,
      username: result.username || null,
      colorHex: result.colorHex || null,
      mustChangePassword: result.mustChangePassword || false,
    };
    if (result.mustChangePassword) {
      hideLoginModal();
      applyAuthUI();
      showPasswordChangeOverlay();
      console.debug('[doLogin] ← must change password');
      return;
    }
    console.debug('[doLogin] ← ok, redirecting');
    location.href = '/';
  } catch (e) {
    const errEl = document.getElementById('fl-err');
    if (errEl) { errEl.textContent = 'Anmeldung fehlgeschlagen: ' + e.message; errEl.style.display = 'block'; }
    console.error('[doLogin] failed', e);
    throw e;
  }
}

/**
 * Logs out the current user, clears all local state, and navigates to Marktplatz.
 */
async function doLogout() {
  console.debug('[doLogout] →');
  try {
    await api('POST', '/logout');
  } catch (e) {
    // ignore logout errors
  }
  state.auth = { loggedIn: false, isAdmin: false, userId: null, username: null, colorHex: null, mustChangePassword: false };
  syncDrawerUserBtn();
  state.events = [];
  state.undated = [];
  state.ui.activeWorldId = null;
  state.ui.wikiActiveWorldId = null;
  state.wikiTitles = [];
  state.wikiAllEntries = [];
  state.wikiFullGraph = null;
  const articlePanel = document.getElementById('wiki-article-panel');
  if (articlePanel) {
    articlePanel.style.display = 'none';
    const content = document.getElementById('wiki-article-content');
    if (content) content.innerHTML = '';
  }
  const editorPanel = document.getElementById('wiki-editor-panel');
  if (editorPanel) editorPanel.style.display = 'none';
  closeIdeaDetail();
  try {
    state.worlds = await api('GET', '/worlds') || [];
  } catch (e) {
    state.worlds = [];
  }
  applyAuthUI();
  renderTopNavWorlds();
  pushUrl('/');
  renderItems();
  showPage('items');
  console.debug('[doLogout] ← done');
}

/**
 * Syncs the mobile drawer user button label and action to the current auth state.
 */
function syncDrawerUserBtn() {
  const btn = document.getElementById('mob-drawer-user-btn');
  if (!btn) return;
  if (state.auth.loggedIn) {
    btn.textContent = `👤 ${state.auth.username} · Abmelden`;
    btn.onclick = doLogout;
  } else {
    btn.textContent = '👤 Anmelden';
    btn.onclick = () => { showLoginModal(); closeDrawer(); };
  }
}

/**
 * Opens the mobile slide-in drawer and updates user info display.
 */
function openDrawer() {
  console.debug('[openDrawer] →');
  document.getElementById('mobile-drawer').classList.add('open');
  const backdrop = document.getElementById('mob-sheet-backdrop');
  backdrop.classList.add('open');
  backdrop.onclick = closeDrawer;
  syncDrawerUserBtn();
  console.debug('[openDrawer] ← done');
}

/**
 * Closes the mobile slide-in drawer.
 */
function closeDrawer() {
  console.debug('[closeDrawer] →');
  document.getElementById('mobile-drawer').classList.remove('open');
  document.getElementById('mob-sheet-backdrop').classList.remove('open');
  console.debug('[closeDrawer] ← done');
}

/**
 * Dismisses the desktop-preferred notice for a page, revealing its full content.
 * @param {string} pageId - The page id suffix (e.g. 'map', 'ideas', 'wiki')
 */
function mobOverridePage(pageId) {
  console.debug('[mobOverridePage] →', pageId);
  const el = document.getElementById('page-' + pageId);
  if (el) el.classList.add('mob-override');
  console.debug('[mobOverridePage] ← done');
}

function renderConfigWorlds() {
  const el = document.getElementById('config-worlds-body');
  if (!el) return;
  if (!state.worlds.length) {
    el.innerHTML = '<tr><td colspan="3" style="text-align:center;font-style:italic;color:var(--t3);padding:16px">Keine Welten vorhanden</td></tr>';
    return;
  }
  el.innerHTML = state.worlds.map(w => `
    <tr>
      <td>${escHtml(w.name)}</td>
      <td>${escHtml(w.description || '—')}</td>
      <td>
        <div class="act-btns">
          <button class="act-btn" onclick="openEditWorldModal(${w.id},event)" title="Bearbeiten">✎</button>
          <button class="act-btn" onclick="exportWorldWiki(${w.id})" title="Wiki exportieren" style="font-size:1.1rem">⤓</button>
          <button class="act-btn del" onclick="openDeleteWorldConfirm(${w.id},event)" title="Löschen">✕</button>
        </div>
      </td>
    </tr>
  `).join('');
}

function renderTopNavWorlds() {
  const linksEl = document.getElementById('nav-links');
  if (!linksEl) return;
  const marktplatz  = document.getElementById('nav-items');
  const ideenkammer = document.getElementById('nav-ideas');
  linksEl.innerHTML = '';
  if (marktplatz)  linksEl.appendChild(marktplatz);
  if (ideenkammer) linksEl.appendChild(ideenkammer);
  state.worlds.forEach(w => {
    const btn = document.createElement('button');
    btn.className = 'nav-link' + (w.id === state.ui.activeWorldId ? ' active' : '');
    btn.id = 'nav-world-' + w.id;
    btn.textContent = w.name;
    btn.onclick = () => selectWorld(w.id);
    linksEl.appendChild(btn);
  });

  // Populate mobile drawer world hierarchy (each world with its enabled sections)
  const mobWorldsEl = document.getElementById('mob-drawer-worlds');
  if (mobWorldsEl) {
    mobWorldsEl.replaceChildren();
    (state.worlds || []).forEach(w => {
      const isActive = w.id === state.ui.activeWorldId;

      const worldRow = document.createElement('button');
      worldRow.className = 'mob-drawer-world-row' + (isActive ? ' active' : '');
      worldRow.textContent = '🌍 ' + w.name;
      worldRow.onclick = () => { selectWorld(w.id); closeDrawer(); };
      mobWorldsEl.appendChild(worldRow);

      const sections = [
        { key: 'timeline', prop: 'chronicleEnabled', icon: '📜', label: 'Timeline' },
        { key: 'map',      prop: 'mapEnabled',        icon: '🗺️', label: 'Karte' },
        { key: 'wiki',     prop: 'wikiEnabled',       icon: '📖', label: 'Wiki'     },
      ];
      sections.forEach(s => {
        if (w[s.prop] === false) return;
        const sub = document.createElement('button');
        sub.className = 'mob-drawer-world-sub' + (isActive && state.ui.currentPage === s.key ? ' active' : '');
        sub.textContent = s.icon + ' ' + s.label;
        sub.onclick = () => { navigateToUrl({ page: s.key, worldId: w.id, subId: null }, true); closeDrawer(); };
        mobWorldsEl.appendChild(sub);
      });
    });
  }
}

/**
 * Returns true if the given section ('timeline'|'wiki'|'map') is enabled for the world object.
 * @param {object} world  A world object from state.worlds (may be undefined)
 * @param {string} section
 * @returns {boolean}
 */
function isSectionEnabled(world, section) {
  if (!world) return true; // no world selected — don't restrict
  if (section === 'timeline') return world.chronicleEnabled !== false;
  if (section === 'wiki')     return world.wikiEnabled      !== false;
  if (section === 'map')      return world.mapEnabled        !== false;
  return true;
}

/**
 * Returns the first enabled section for the given world, or null if none are enabled.
 * @param {object} world
 * @returns {string|null}
 */
function firstEnabledSection(world) {
  for (const s of ['timeline', 'wiki', 'map']) {
    if (isSectionEnabled(world, s)) return s;
  }
  return null;
}

function renderSectionTabs() {
  const tabs = document.getElementById('section-tabs');
  if (!tabs) return;
  const isWorldPage = ['timeline', 'wiki', 'map'].includes(state.ui.currentPage);
  tabs.style.display = (state.ui.activeWorldId && isWorldPage) ? '' : 'none';
  const world       = state.worlds.find(w => w.id === state.ui.activeWorldId);
  const tabTimeline = document.getElementById('tab-timeline');
  const tabWiki     = document.getElementById('tab-wiki');
  const tabMap      = document.getElementById('tab-map');
  if (tabTimeline) {
    tabTimeline.style.display = isSectionEnabled(world, 'timeline') ? '' : 'none';
    tabTimeline.classList.toggle('active', state.ui.currentPage === 'timeline');
  }
  if (tabWiki) {
    tabWiki.style.display = isSectionEnabled(world, 'wiki') ? '' : 'none';
    tabWiki.classList.toggle('active', state.ui.currentPage === 'wiki');
  }
  if (tabMap) {
    tabMap.style.display = isSectionEnabled(world, 'map') ? '' : 'none';
    tabMap.classList.toggle('active', state.ui.currentPage === 'map');
  }
}

function selectSection(section) {
  const world = state.worlds.find(w => w.id === state.ui.activeWorldId);
  if (!isSectionEnabled(world, section)) return;
  pushUrl(buildUrl(state.ui.activeWorldId, section));
  showPage(section);
}

/**
 * Navigates to the Ideenkammer and updates the browser URL to /ideas.
 * Analogous to selectSection() for timeline/wiki/map tabs.
 * Called from the nav button; data loading is handled by initIdeasPage() (fire-and-forget).
 * navigateToUrl() uses a separate awaited path for deep links — see that function for details.
 */
function selectIdeas() {
  if (!state.auth.loggedIn) return;
  pushUrl('/ideas');
  showPage('ideas');
  initIdeasPage(); // unawaited — the board renders when data arrives, same as before
}

// keep old name as alias (used in world create/delete handlers below)
function renderTimelineWorldTabs() { renderTopNavWorlds(); }

async function selectWorld(worldId) {
  state.ui.activeWorldId     = worldId;
  state.ui.wikiActiveWorldId = worldId;
  localStorage.setItem('activeWorldId', worldId);
  state.events  = [];
  state.epochs  = [];
  state.undated = [];
  state.ui.activeTags      = new Set();
  state.ui.activeChars     = new Set();
  state.ui.activeTypes     = new Set();
  state.ui.epochDraftColor = '#c8a84b';
  const storedEpochCollapse = localStorage.getItem('collapsedEpochs_' + worldId);
  state.ui.collapsedEpochs = new Set(storedEpochCollapse ? JSON.parse(storedEpochCollapse) : []);

  const world = state.worlds.find(w => w.id === worldId);
  // Always land on the first visible section tab for this world
  const section = firstEnabledSection(world) || 'timeline';

  pushUrl(buildUrl(worldId, section));

  // Switch the visible page (showPage is not called here to avoid double data loads)
  document.querySelectorAll('.page').forEach(x => x.classList.remove('active'));
  document.querySelectorAll('.nav-link').forEach(x => x.classList.remove('active'));
  const pageEl = document.getElementById('page-' + section);
  if (pageEl) pageEl.classList.add('active');
  state.ui.currentPage = section;
  closeIdeaDetail();
  renderTopNavWorlds();
  renderSectionTabs();
  applyAuthUI();

  if (section === 'timeline') {
    try {
      const [events, undated, epochs] = await Promise.all([
        api('GET', `/worlds/${worldId}/events`),
        api('GET', `/worlds/${worldId}/events/unpositioned`),
        api('GET', `/worlds/${worldId}/epochs`),
      ]);
      // Stale-check: another navigation may have changed the active world while we were loading
      if (state.ui.activeWorldId !== worldId) return;
      state.events  = events;
      state.undated = undated;
      state.epochs  = epochs || [];
      if (!storedEpochCollapse) {
        state.ui.collapsedEpochs = defaultCollapsedEpochs(state.events, state.epochs);
      }
    } catch (e) { console.error('Failed to load world events', e); }
    if (state.ui.activeWorldId !== worldId) return;
    renderTimeline();
  } else if (section === 'wiki') {
    await initWikiPage();
  } else if (section === 'map') {
    await initMapPage();
  }
}


/** Sort numbered worlds first, then compare names. */
function worldComparator(a, b) {
  const seqA = a.sortOrder || 0;
  const seqB = b.sortOrder || 0;
  const pa = seqA === 0 ? Infinity : seqA;
  const pb = seqB === 0 ? Infinity : seqB;
  if (pa !== pb) return pa - pb;
  return a.name.toLowerCase().localeCompare(b.name.toLowerCase());
}

/** Parse the optional positive world order. */
function parseSeq(raw) {
  const seqRaw = raw.trim();
  const seqVal = parseInt(seqRaw, 10);
  return seqRaw !== '' && seqVal > 0 ? seqVal : 0;
}
