/**
 * RapidResQ Web Client & Global UI Utility Layer
 * Manages JWT/Bearer session state, REST API calls, toast notifications,
 * and common navigation bar rendering.
 */

const RapidResQ = (() => {
  const API_BASE = '/api';
  const TOKEN_KEY = 'rrq_token';
  const USER_KEY = 'rrq_user';
  const THEME_KEY = 'rrq_theme';
  const LANG_KEY = 'rrq_lang';
  const CONTRAST_KEY = 'rrq_contrast';

  // -------------------------------------------------------------
  // Theme: Mission-Control dark by default, user-toggleable
  // -------------------------------------------------------------
  function initTheme() {
    const saved = localStorage.getItem(THEME_KEY) || 'dark';
    document.documentElement.setAttribute('data-theme', saved);
  }
  initTheme();

  function toggleTheme() {
    const next = document.documentElement.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
    document.documentElement.setAttribute('data-theme', next);
    localStorage.setItem(THEME_KEY, next);
    const btn = document.querySelector('.theme-toggle');
    if (btn) btn.textContent = next === 'dark' ? '☀️' : '🌙';
  }

  // -------------------------------------------------------------
  // Language: English and Bangla for shared navigation and key labels
  // -------------------------------------------------------------
  const I18N = {
    en: {
      'nav.skip': 'Skip to main content',
      'nav.overview': 'Overview', 'nav.map': '🗺️ Live Map', 'nav.shelters': '🏠 Shelters',
      'nav.missing': '🧭 Missing Persons', 'nav.ops': 'Live Operations',
      'nav.report': '🚨 Report Emergency', 'nav.sos': '🆘 SOS', 'nav.units': 'Response Units',
      'nav.signals': '📨 My Signals', 'nav.relief': 'Relief Campaigns',
      'nav.command': '⚙️ Command Center', 'nav.teamops': '🛰️ Team Ops',
      'nav.sosqueue': '🆘 SOS Queue', 'nav.dispatch': '🎯 Dispatch',
      'nav.program': '🧑‍🤝‍🧑 Volunteer Program', 'nav.reports': 'Situation Reports',
      'nav.signin': 'Sign In', 'nav.getstarted': 'Get Started', 'nav.signout': 'Sign Out',
      'nav.language': 'Change language', 'nav.contrast': 'High contrast mode',
      'nav.theme': 'Toggle light / dark theme', 'nav.alerts': 'Notifications',
      'alert.title': '🔔 My notifications', 'alert.markall': 'Mark all read',
      'alert.settings': 'Settings', 'alert.empty': 'No alerts yet. New alerts show here and stay in your history.',
      'offline.banner': '📴 You are offline. You can still read cached pages. A report is kept on this device and sent when the connection returns.',
      'offline.saved': '📴 Your report is saved on this device. It will be sent when the connection returns.',
      'hero.tag': 'NATIONAL EMERGENCY RESPONSE PLATFORM • BANGLADESH',
      'hero.title': 'Real-Time Disaster Triage & Community Response Grid',
      'hero.subtitle': 'Empowering citizens, volunteers, and national rescue units with crowdsourced incident verification, smart triage prioritization, automated 999 escalation, and post-disaster rehabilitation drives.',
      'cta.report': '🚨 Report An Emergency', 'cta.dashboard': '📊 Live Operations Dashboard',
      'cta.relief': '❤️ Relief Campaigns',
      'kpi.active': 'Active Emergencies', 'kpi.escalations': '999 Escalations',
      'kpi.units': 'Deployed Units', 'kpi.funds': 'Relief Funds Raised'
    },
    bn: {
      'nav.skip': 'মূল বিষয়বস্তুতে যান',
      'nav.overview': 'ওভারভিউ', 'nav.map': '🗺️ লাইভ ম্যাপ', 'nav.shelters': '🏠 আশ্রয়কেন্দ্র',
      'nav.missing': '🧭 নিখোঁজ ব্যক্তি', 'nav.ops': 'লাইভ অপারেশন',
      'nav.report': '🚨 জরুরি রিপোর্ট করুন', 'nav.sos': '🆘 এসওএস', 'nav.units': 'উদ্ধার দল',
      'nav.signals': '📨 আমার সংকেত', 'nav.relief': 'ত্রাণ কার্যক্রম',
      'nav.command': '⚙️ কমান্ড সেন্টার', 'nav.teamops': '🛰️ টিম অপারেশন',
      'nav.sosqueue': '🆘 এসওএস সারি', 'nav.dispatch': '🎯 ডিসপ্যাচ',
      'nav.program': '🧑‍🤝‍🧑 স্বেচ্ছাসেবক কর্মসূচি', 'nav.reports': 'পরিস্থিতি প্রতিবেদন',
      'nav.signin': 'সাইন ইন', 'nav.getstarted': 'শুরু করুন', 'nav.signout': 'সাইন আউট',
      'nav.language': 'ভাষা বদলান', 'nav.contrast': 'উচ্চ কনট্রাস্ট মোড',
      'nav.theme': 'লাইট ও ডার্ক থিম বদলান', 'nav.alerts': 'বিজ্ঞপ্তি',
      'alert.title': '🔔 আমার বিজ্ঞপ্তি', 'alert.markall': 'সব পড়া হয়েছে',
      'alert.settings': 'সেটিংস', 'alert.empty': 'এখনও কোনো বিজ্ঞপ্তি নেই। নতুন বিজ্ঞপ্তি এখানে থাকবে।',
      'offline.banner': '📴 আপনি অফলাইনে আছেন। সংরক্ষিত পেজ পড়তে পারবেন। রিপোর্ট ফোনে রাখা হবে এবং সংযোগ ফিরলে পাঠানো হবে।',
      'offline.saved': '📴 আপনার রিপোর্ট ফোনে সংরক্ষিত হয়েছে। সংযোগ ফিরলে পাঠানো হবে।',
      'hero.tag': 'জাতীয় জরুরি প্রতিক্রিয়া প্ল্যাটফর্ম • বাংলাদেশ',
      'hero.title': 'রিয়েল-টাইম দুর্যোগ ট্রায়াজ ও কমিউনিটি রেসপন্স গ্রিড',
      'hero.subtitle': 'নাগরিক, স্বেচ্ছাসেবক ও উদ্ধার দলকে সংযুক্ত করে কোটডাউন যাচাই, স্মার্ট অগ্রাধিকার, স্বয়ংক্রিয় ৯৯৯ এস্কেলেশন এবং দুর্যোগ-পরবর্তী পুনর্বাসন সহায়তা।',
      'cta.report': '🚨 জরুরি রিপোর্ট করুন', 'cta.dashboard': '📊 লাইভ অপারেশন ড্যাশবোর্ড',
      'cta.relief': '❤️ ত্রাণ কার্যক্রম',
      'kpi.active': 'সক্রিয় জরুরি অবস্থা', 'kpi.escalations': '৯৯৯ এস্কেলেশন',
      'kpi.units': 'মোতায়েন দল', 'kpi.funds': 'সংগৃহীত ত্রাণ তহবিল'
    }
  };

  function currentLang() {
    return localStorage.getItem(LANG_KEY) === 'bn' ? 'bn' : 'en';
  }

  function t(key) {
    const lang = currentLang();
    return (I18N[lang] && I18N[lang][key]) || I18N.en[key] || key;
  }

  function applyLanguage() {
    document.documentElement.lang = currentLang();
    document.querySelectorAll('[data-i18n]').forEach(el => {
      const key = el.getAttribute('data-i18n');
      if (I18N[currentLang()] && I18N[currentLang()][key] != null) el.textContent = t(key);
    });
    document.querySelectorAll('[data-i18n-placeholder]').forEach(el => {
      el.setAttribute('placeholder', t(el.getAttribute('data-i18n-placeholder')));
    });
  }

  function toggleLanguage() {
    localStorage.setItem(LANG_KEY, currentLang() === 'bn' ? 'en' : 'bn');
    window.location.reload();
  }

  // -------------------------------------------------------------
  // High-contrast mode, skip link and offline helpers
  // -------------------------------------------------------------
  function applyContrast() {
    const high = localStorage.getItem(CONTRAST_KEY) === 'high';
    document.documentElement.setAttribute('data-contrast', high ? 'high' : 'normal');
    const btn = document.getElementById('rrq-contrast-btn');
    if (btn) btn.setAttribute('aria-pressed', high ? 'true' : 'false');
  }

  function toggleContrast() {
    const next = localStorage.getItem(CONTRAST_KEY) === 'high' ? 'normal' : 'high';
    localStorage.setItem(CONTRAST_KEY, next);
    applyContrast();
    showToast(next === 'high' ? 'High contrast mode is on.' : 'High contrast mode is off.', 'info');
  }

  function initAccessibility() {
    applyContrast();

    if (!document.getElementById('rrq-skip-link')) {
      const skip = document.createElement('a');
      skip.id = 'rrq-skip-link';
      skip.className = 'skip-link';
      skip.href = '#main-content';
      skip.textContent = t('nav.skip');
      document.body.insertBefore(skip, document.body.firstChild);
    }

    const main = document.querySelector('main');
    if (main && !main.id) main.id = 'main-content';

    if (!document.getElementById('rrq-offline-bar')) {
      const bar = document.createElement('div');
      bar.id = 'rrq-offline-bar';
      bar.className = 'offline-bar';
      bar.setAttribute('role', 'status');
      bar.textContent = t('offline.banner');
      bar.hidden = navigator.onLine !== false;
      document.body.appendChild(bar);
      window.addEventListener('offline', () => { bar.hidden = false; });
      window.addEventListener('online', () => {
        bar.hidden = true;
        flushOutbox();
      });
    }

    applyLanguage();
    registerServiceWorker();
    // Send anything left from an earlier offline session.
    if (navigator.onLine !== false) flushOutbox();
  }

  function registerServiceWorker() {
    if (!('serviceWorker' in navigator)) return;
    if (location.protocol !== 'https:' && location.hostname !== 'localhost' && location.hostname !== '127.0.0.1') return;
    window.addEventListener('load', () => {
      navigator.serviceWorker.register('/sw.js').catch(() => {
        // Offline shell is optional; the app still works online.
      });
    });
  }

  // -------------------------------------------------------------
  // Offline outbox: incident reports wait on the device until a connection returns
  // -------------------------------------------------------------
  const OUTBOX_DB = 'rrq_offline';
  const OUTBOX_STORE = 'incident_reports';

  function openOutbox() {
    return new Promise((resolve, reject) => {
      if (!('indexedDB' in window)) { reject(new Error('This browser cannot store offline reports.')); return; }
      const request = indexedDB.open(OUTBOX_DB, 1);
      request.onupgradeneeded = () => {
        const db = request.result;
        if (!db.objectStoreNames.contains(OUTBOX_STORE)) {
          db.createObjectStore(OUTBOX_STORE, { keyPath: 'id', autoIncrement: true });
        }
      };
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error || new Error('Could not open offline storage.'));
    });
  }

  async function queueIncidentReport(payload) {
    const db = await openOutbox();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(OUTBOX_STORE, 'readwrite');
      tx.objectStore(OUTBOX_STORE).add({ payload, queuedAt: Date.now() });
      tx.oncomplete = () => { db.close(); resolve(true); };
      tx.onerror = () => { db.close(); reject(tx.error || new Error('Could not store the report.')); };
    });
  }

  async function getQueuedReports() {
    const db = await openOutbox();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(OUTBOX_STORE, 'readonly');
      const req = tx.objectStore(OUTBOX_STORE).getAll();
      req.onsuccess = () => { db.close(); resolve(req.result || []); };
      req.onerror = () => { db.close(); reject(req.error || new Error('Could not read offline reports.')); };
    });
  }

  async function removeQueuedReport(id) {
    const db = await openOutbox();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(OUTBOX_STORE, 'readwrite');
      tx.objectStore(OUTBOX_STORE).delete(id);
      tx.oncomplete = () => { db.close(); resolve(true); };
      tx.onerror = () => { db.close(); reject(tx.error || new Error('Could not remove the stored report.')); };
    });
  }

  async function flushOutbox() {
    if (navigator.onLine === false) return 0;
    let queued;
    try { queued = await getQueuedReports(); } catch (e) { return 0; }
    if (!queued.length) return 0;

    let sent = 0;
    for (const item of queued) {
      try {
        await apiFetch('/incidents', { method: 'POST', body: item.payload });
        await removeQueuedReport(item.id);
        sent++;
      } catch (err) {
        // A validation or auth error will not fix itself, so stop and keep the rest.
        break;
      }
    }
    if (sent > 0) showToast(`Sent ${sent} saved report${sent === 1 ? '' : 's'} from this device.`, 'success');
    return sent;
  }

  // Cursor-follow spotlight on cards (Mission-Control glow)
  function initSpotlight() {
    document.addEventListener('mousemove', (e) => {
      const card = e.target.closest ? e.target.closest('.card, .kpi-card') : null;
      if (!card) return;
      const rect = card.getBoundingClientRect();
      card.style.setProperty('--mx', `${e.clientX - rect.left}px`);
      card.style.setProperty('--my', `${e.clientY - rect.top}px`);
    }, { passive: true });
  }
  if (document.readyState !== 'loading') initSpotlight();
  else document.addEventListener('DOMContentLoaded', initSpotlight);

  // -------------------------------------------------------------
  // Session & Authentication Management
  // -------------------------------------------------------------
  function getToken() {
    return localStorage.getItem(TOKEN_KEY);
  }

  function setSession(token, user) {
    if (token) localStorage.setItem(TOKEN_KEY, token);
    if (user) localStorage.setItem(USER_KEY, JSON.stringify(user));
  }

  function getUser() {
    const raw = localStorage.getItem(USER_KEY);
    try {
      return raw ? JSON.parse(raw) : null;
    } catch (e) {
      return null;
    }
  }

  function clearSession() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  }

  function isAuthenticated() {
    return !!getToken() && !!getUser();
  }

  function hasRole(role) {
    const user = getUser();
    return user && user.role === role;
  }

  // -------------------------------------------------------------
  // HTTP Fetch Wrapper with Auth Header
  // -------------------------------------------------------------
  async function apiFetch(endpoint, options = {}) {
    const headers = options.headers || {};
    const token = getToken();

    if (token && !headers['Authorization']) {
      headers['Authorization'] = token.startsWith('Bearer ') ? token : `Bearer ${token}`;
    }

    if (options.body && typeof options.body === 'object' && !(options.body instanceof FormData)) {
      headers['Content-Type'] = 'application/json';
      options.body = JSON.stringify(options.body);
    }

    options.headers = headers;

    try {
      const response = await fetch(`${API_BASE}${endpoint}`, options);
      const data = await response.json().catch(() => null);

      if (!response.ok) {
        const errorMsg = data && (data.message || data.error) ? (data.message || data.error) : `Error: ${response.statusText}`;
        throw new Error(errorMsg);
      }

      return data;
    } catch (err) {
      console.error(`API Error [${endpoint}]:`, err);
      throw err;
    }
  }

  // -------------------------------------------------------------
  // API Endpoints
  // -------------------------------------------------------------
  const api = {
    // Auth
    async login(username, password) {
      const res = await apiFetch('/auth/login', {
        method: 'POST',
        body: { username, password }
      });
      setSession(res.token, {
        username: res.username,
        role: res.role,
        trustScore: res.trustScore
      });
      return res;
    },

    async register(username, password, role, volunteerTeamType) {
      const body = { username, password, role };
      if (volunteerTeamType) body.volunteerTeamType = volunteerTeamType;
      const res = await apiFetch('/auth/register', {
        method: 'POST',
        body
      });
      setSession(res.token, {
        username: res.username,
        role: res.role,
        trustScore: res.trustScore
      });
      return res;
    },

    async getMe() {
      return await apiFetch('/auth/me');
    },

    async logout() {
      try {
        await apiFetch('/auth/logout', { method: 'POST' });
      } catch (ignored) {}
      clearSession();
      window.location.href = '/index.html';
    },

    // Quick demo auto-login
    async quickLogin(username, password) {
      try {
        await this.login(username, password);
        showToast(`Logged in as ${username}`, 'success');
        setTimeout(() => window.location.reload(), 300);
      } catch (err) {
        showToast(`Demo login failed: ${err.message}`, 'error');
      }
    },

    // Incidents
    async getIncidents() {
      return await apiFetch('/incidents');
    },

    async getIncident(id) {
      return await apiFetch(`/incidents/${id}`);
    },

    async reportIncident(payload) {
      return await apiFetch('/incidents', {
        method: 'POST',
        body: payload
      });
    },

    async confirmIncident(id) {
      return await apiFetch(`/incidents/${id}/confirm`, {
        method: 'POST'
      });
    },

    async assignTeam(id) {
      return await apiFetch(`/incidents/${id}/assign-team`, {
        method: 'POST'
      });
    },

    async getDispatchRecommendations(id) {
      return await apiFetch(`/incidents/${id}/dispatch-recommendations`);
    },

    async reassignIncident(id, teamId) {
      return await apiFetch(`/admin/incidents/${id}/reassign`, {
        method: 'POST',
        body: { teamId }
      });
    },

    async resolveIncident(id) {
      return await apiFetch(`/incidents/${id}/resolve`, {
        method: 'POST'
      });
    },

    async markFalseAlarm(id) {
      return await apiFetch(`/incidents/${id}/false-alarm`, {
        method: 'POST'
      });
    },

    // Teams
    async getTeams() {
      return await apiFetch('/teams');
    },

    async getTeam(id) {
      return await apiFetch(`/teams/${id}`);
    },

    // SOS emergency requests
    async createSos(payload) {
      return await apiFetch('/sos', { method: 'POST', body: payload });
    },

    async getSos(id) {
      return await apiFetch(`/sos/${id}`);
    },

    async getMySos() {
      return await apiFetch('/sos/my-requests');
    },

    async getActiveSos() {
      return await apiFetch('/sos/active');
    },

    async getAllSos() {
      return await apiFetch('/sos/all');
    },

    async updateSosStatus(id, payload) {
      return await apiFetch(`/sos/${id}/status`, { method: 'PATCH', body: payload });
    },

    async cancelSos(id) {
      return await apiFetch(`/sos/${id}/cancel`, { method: 'POST' });
    },

    // Missing persons & family reunification
    async getMissingPersons({ page = 0, size = 12, status = '', q = '' } = {}) {
      const p = new URLSearchParams({ page, size });
      if (status) p.set('status', status);
      if (q) p.set('q', q);
      return await apiFetch(`/missing-persons?${p.toString()}`);
    },

    async getMissingPerson(id) {
      return await apiFetch(`/missing-persons/${id}`);
    },

    async reportMissingPerson(payload) {
      return await apiFetch('/missing-persons', { method: 'POST', body: payload });
    },

    async updateMissingPersonStatus(id, payload) {
      return await apiFetch(`/missing-persons/${id}/status`, { method: 'PATCH', body: payload });
    },

    async getVerifiedSightings(id) {
      return await apiFetch(`/missing-persons/${id}/sightings`);
    },

    async addSighting(id, payload) {
      return await apiFetch(`/missing-persons/${id}/sightings`, { method: 'POST', body: payload });
    },

    async addClaim(id, payload) {
      return await apiFetch(`/missing-persons/${id}/claims`, { method: 'POST', body: payload });
    },

    async getClaims(id) {
      return await apiFetch(`/missing-persons/${id}/claims`);
    },

    async getAdminMissingPerson(id) {
      return await apiFetch(`/missing-persons/admin/${id}`);
    },

    async getAdminMissingPersons({ page = 0, size = 20, status = '', q = '' } = {}) {
      const p = new URLSearchParams({ page, size });
      if (status) p.set('status', status);
      if (q) p.set('q', q);
      return await apiFetch(`/missing-persons/admin/all?${p.toString()}`);
    },

    async getStaffSightings(id) {
      return await apiFetch(`/missing-persons/admin/${id}/sightings`);
    },

    async decideSighting(personId, sightingId, state) {
      return await apiFetch(`/missing-persons/admin/${personId}/sightings/${sightingId}`,
        { method: 'PATCH', body: { state } });
    },

    async decideClaim(personId, claimId, payload) {
      return await apiFetch(`/missing-persons/admin/${personId}/claims/${claimId}`,
        { method: 'PATCH', body: payload });
    },

    // Relief & Donations
    async getReliefNeeds() {
      return await apiFetch('/donations/needs');
    },

    async donate(needId, donationData) {
      return await apiFetch(`/donations/needs/${needId}/contribute`, {
        method: 'POST',
        body: donationData
      });
    },

    async getDonorRegistry() {
      return await apiFetch('/admin/donors');
    },

    // Admin & Analytics
    async getAdminUsers() {
      return await apiFetch('/admin/users');
    },

    async updateUserRole(username, role) {
      return await apiFetch(`/admin/users/${username}/role`, {
        method: 'PUT',
        body: { role }
      });
    },

    async updateUserTrust(username, trustScore) {
      return await apiFetch(`/admin/users/${username}/trust`, {
        method: 'PUT',
        body: { trustScore: parseInt(trustScore) }
      });
    },

    async toggleUserStatus(username) {
      return await apiFetch(`/admin/users/${username}/status`, {
        method: 'PUT'
      });
    },

    async overridePriority(incidentId, priority) {
      return await apiFetch(`/admin/incidents/${incidentId}/priority`, {
        method: 'PUT',
        body: { priority: parseFloat(priority) }
      });
    },

    async reassignTeam(incidentId, teamId) {
      return await apiFetch(`/admin/incidents/${incidentId}/reassign`, {
        method: 'POST',
        body: { teamId }
      });
    },

    async forceResolve(incidentId) {
      return await apiFetch(`/admin/incidents/${incidentId}/force-resolve`, {
        method: 'POST'
      });
    },

    async getEscalationLogs() {
      return await apiFetch('/admin/escalation-logs');
    },

    async getAuditLogs() {
      return await apiFetch('/admin/audit-logs');
    },

    async getAnalytics() {
      return await apiFetch('/admin/analytics');
    },

    async getPublicStats() {
      return await apiFetch('/public/stats');
    },

    // Live situation map (public, no sign-in needed)
    async getMapData() {
      return await apiFetch('/public/incidents/map');
    },

    // AI authenticity check (admin or response team)
    async getAiVerification(incidentId) {
      return await apiFetch(`/ops/incidents/${incidentId}/ai-verify`);
    },

    // Role-aware dashboard payload
    async getMyDashboard() {
      return await apiFetch('/dashboard/me');
    },

    // Analytics series (staff only)
    async getInsights(days = 14) {
      return await apiFetch(`/analytics/insights?days=${encodeURIComponent(days)}`);
    },

    // Relief inventory (staff only)
    async getInventorySummary() {
      return await apiFetch('/inventory/summary');
    },

    async getWarehouses(includeInactive = false) {
      return await apiFetch(`/inventory/warehouses?includeInactive=${includeInactive}`);
    },

    async getWarehouseItems(warehouseId) {
      return await apiFetch(`/inventory/warehouses/${encodeURIComponent(warehouseId)}/items`);
    },

    async createWarehouse(payload) {
      return await apiFetch('/inventory/warehouses', { method: 'POST', body: payload });
    },

    async createInventoryItem(warehouseId, payload) {
      return await apiFetch(`/inventory/warehouses/${encodeURIComponent(warehouseId)}/items`, {
        method: 'POST', body: payload
      });
    },

    async adjustStock(itemId, delta, note) {
      return await apiFetch(`/inventory/items/${encodeURIComponent(itemId)}/stock`, {
        method: 'PATCH', body: { delta, note }
      });
    },

    async getLowStockItems() {
      return await apiFetch('/inventory/items/low-stock');
    },

    async distributeStock(payload) {
      return await apiFetch('/inventory/distributions', { method: 'POST', body: payload });
    },

    async getDistributions(warehouseId) {
      const qs = warehouseId ? `?warehouseId=${encodeURIComponent(warehouseId)}` : '';
      return await apiFetch('/inventory/distributions' + qs);
    },

    // Shelters, hospitals and safe areas
    async getSafeLocations(params = {}) {
      const q = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => {
        if (v !== undefined && v !== null && v !== '') q.set(k, String(v));
      });
      const qs = q.toString();
      return await apiFetch('/safe-locations' + (qs ? `?${qs}` : ''));
    },

    async getAllSafeLocations(params = {}) {
      const q = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => {
        if (v !== undefined && v !== null && v !== '') q.set(k, String(v));
      });
      const qs = q.toString();
      return await apiFetch('/safe-locations/admin/all' + (qs ? `?${qs}` : ''));
    },

    async createSafeLocation(payload) {
      return await apiFetch('/safe-locations', { method: 'POST', body: payload });
    },

    async updateSafeLocation(id, payload) {
      return await apiFetch(`/safe-locations/${encodeURIComponent(id)}`, { method: 'PUT', body: payload });
    },

    async setSafeLocationActive(id, active) {
      return await apiFetch(`/safe-locations/${encodeURIComponent(id)}/active`, {
        method: 'PATCH',
        body: { active }
      });
    },

    // Live alerts
    async getRecentAlerts() {
      return await apiFetch('/alerts/recent');
    },

    async sendTestAlert() {
      return await apiFetch('/alerts/test', { method: 'POST' });
    },

    // Per-user notification history and settings
    async getNotifications(params = {}) {
      const q = new URLSearchParams({ limit: String(params.limit || 50) });
      if (params.unread) q.set('unread', 'true');
      if (params.category) q.set('category', params.category);
      return await apiFetch(`/notifications?${q.toString()}`);
    },

    async getUnreadNotificationCount() {
      return await apiFetch('/notifications/unread-count');
    },

    async markNotificationRead(id) {
      return await apiFetch(`/notifications/${encodeURIComponent(id)}/read`, { method: 'POST' });
    },

    async markAllNotificationsRead() {
      return await apiFetch('/notifications/read-all', { method: 'POST' });
    },

    async getNotificationPreferences() {
      return await apiFetch('/notifications/preferences');
    },

    async updateNotificationPreferences(payload) {
      return await apiFetch('/notifications/preferences', { method: 'PUT', body: payload });
    },

    // --- Operations (admin) & volunteer portal ---
    async getVolunteerRegistry() {
      return await apiFetch('/ops/volunteers');
    },

    async sendVolunteerSignal(payload) {
      return await apiFetch('/ops/volunteers/signal', {
        method: 'POST',
        body: payload
      });
    },

    async runVerificationCheck(incidentId, method, passed, notes) {
      return await apiFetch(`/ops/incidents/${incidentId}/verify`, {
        method: 'POST',
        body: { method, passed, notes }
      });
    },

    async getVerificationChecks(incidentId) {
      return await apiFetch(`/ops/incidents/${incidentId}/verify`);
    },

    async getMissionReports() {
      return await apiFetch('/ops/mission-reports');
    },

    async broadcastVolunteers(message, teamTypes) {
      return await apiFetch('/ops/volunteers/broadcast', {
        method: 'POST',
        body: { message, teamTypes }
      });
    },

    async teamAction(teamId, action, payload = {}) {
      return await apiFetch(`/ops/teams/${teamId}/${action}`, {
        method: 'POST',
        body: payload
      });
    },

    async getVolunteerInbox() {
      return await apiFetch('/volunteer/inbox');
    },

    async ackSignal(signalId) {
      return await apiFetch(`/volunteer/inbox/${signalId}/ack`, {
        method: 'POST'
      });
    }
  };

  // -------------------------------------------------------------
  // Toast Notifications
  // -------------------------------------------------------------
  function showToast(message, type = 'info') {
    let container = document.getElementById('rrq-toast-container');
    if (!container) {
      container = document.createElement('div');
      container.id = 'rrq-toast-container';
      container.className = 'toast-container';
      container.setAttribute('role', 'status');
      container.setAttribute('aria-live', 'polite');
      document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.className = `toast toast-${type}`;
    
    let icon = 'ℹ️';
    if (type === 'success') icon = '✅';
    if (type === 'error') icon = '❌';
    if (type === 'warning') icon = '⚠️';

    toast.innerHTML = `
      <div style="display:flex; align-items:center; gap:0.5rem;">
        <span>${icon}</span>
        <span>${message}</span>
      </div>
      <button style="background:none; border:none; cursor:pointer; color:#94A3B8; font-size:1.1rem;" onclick="this.parentElement.remove()">&times;</button>
    `;

    container.appendChild(toast);
    setTimeout(() => {
      if (toast.parentElement) toast.remove();
    }, 4500);
  }

  // -------------------------------------------------------------
  // Formatters & UI Badges
  // -------------------------------------------------------------
  function getDisasterIcon(type) {
    switch (type) {
      case 'FIRE': return '🔥';
      case 'FLOOD': return '🌊';
      case 'ACCIDENT': return '🚗';
      case 'EARTHQUAKE': return '🌋';
      default: return '⚠️';
    }
  }

  function getDisasterLabel(type) {
    switch (type) {
      case 'FIRE': return 'Fire Outbreak';
      case 'FLOOD': return 'Water Flood';
      case 'ACCIDENT': return 'Transport Accident';
      case 'EARTHQUAKE': return 'Earthquake Tremor';
      default: return type;
    }
  }

  function formatSeverityBadge(severity) {
    const s = (severity || 'LOW').toUpperCase();
    let badgeClass = 'badge-low';
    if (s === 'CRITICAL') badgeClass = 'badge-critical';
    else if (s === 'HIGH') badgeClass = 'badge-high';
    else if (s === 'MODERATE') badgeClass = 'badge-moderate';
    return `<span class="badge ${badgeClass}">${s}</span>`;
  }

  function formatStatusBadge(status) {
    const s = (status || 'REPORTED').toUpperCase();
    let badgeClass = 'badge-status-reported';
    if (s === 'VERIFIED') badgeClass = 'badge-status-verified';
    else if (s === 'IN_PROGRESS') badgeClass = 'badge-status-progress';
    else if (s === 'RESOLVED') badgeClass = 'badge-status-resolved';
    return `<span class="badge ${badgeClass}">${s.replace('_', ' ')}</span>`;
  }

  function formatCurrency(amount) {
    return '৳' + Number(amount || 0).toLocaleString('en-US');
  }

  function formatDate(isoStr) {
    if (!isoStr) return 'N/A';
    try {
      const d = new Date(isoStr);
      return d.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' });
    } catch (e) {
      return isoStr;
    }
  }

  // -------------------------------------------------------------
  // Universal Navbar & Demo Bar Injector
  // -------------------------------------------------------------
  function renderNavbar(activePage = 'home') {
    const navPlaceholder = document.getElementById('navbar-placeholder');
    if (!navPlaceholder) return;

    const user = getUser();
    const userRole = user ? user.role : null;

    let authSection = '';
    if (user) {
      authSection = `
        <div style="display:flex; align-items:center; gap:0.75rem;">
          <div style="text-align:right;">
            <div style="font-weight:700; font-size:0.85rem; color:var(--primary);">${user.username}</div>
            <div style="font-size:0.75rem; color:var(--text-muted); display:flex; align-items:center; gap:0.25rem;">
              <span class="badge" style="background:#E2E8F0; padding:1px 6px; font-size:0.65rem;">${user.role}</span>
              <span>• Trust: ${user.trustScore}%</span>
            </div>
          </div>
          <button class="alert-bell" id="rrq-alert-bell" type="button"
                  aria-label="${t('nav.alerts')}" aria-expanded="false" aria-controls="rrq-alert-panel"
                  title="${t('nav.alerts')}">🔔<span class="alert-count" id="rrq-alert-count" hidden>0</span></button>
          <button class="btn btn-outline btn-sm" onclick="RapidResQ.api.logout()" data-i18n="nav.signout">Sign Out</button>
          <button class="a11y-btn" id="rrq-lang-btn" type="button" onclick="RapidResQ.toggleLanguage()"
                  aria-label="${t('nav.language')}" title="${t('nav.language')}">${currentLang() === 'bn' ? 'EN' : 'বাংলা'}</button>
          <button class="a11y-btn" id="rrq-contrast-btn" type="button" onclick="RapidResQ.toggleContrast()"
                  aria-label="${t('nav.contrast')}" title="${t('nav.contrast')}" aria-pressed="false">◐</button>
          <button class="theme-toggle" onclick="RapidResQ.toggleTheme()" aria-label="${t('nav.theme')}" title="${t('nav.theme')}">${document.documentElement.getAttribute('data-theme') === 'dark' ? '☀️' : '🌙'}</button>
        </div>
      `;
    } else {
      authSection = `
        <a href="/login.html" class="btn btn-outline btn-sm" data-i18n="nav.signin">Sign In</a>
        <a href="/register.html" class="btn btn-primary btn-sm" data-i18n="nav.getstarted">Get Started</a>
        <button class="a11y-btn" id="rrq-lang-btn" type="button" onclick="RapidResQ.toggleLanguage()"
                aria-label="${t('nav.language')}" title="${t('nav.language')}">${currentLang() === 'bn' ? 'EN' : 'বাংলা'}</button>
        <button class="a11y-btn" id="rrq-contrast-btn" type="button" onclick="RapidResQ.toggleContrast()"
                aria-label="${t('nav.contrast')}" title="${t('nav.contrast')}" aria-pressed="false">◐</button>
        <button class="theme-toggle" onclick="RapidResQ.toggleTheme()" aria-label="${t('nav.theme')}" title="${t('nav.theme')}">${document.documentElement.getAttribute('data-theme') === 'dark' ? '☀️' : '🌙'}</button>
      `;
    }

    const isLocalDemo = ['localhost', '127.0.0.1', '::1'].includes(window.location.hostname);
    const demoBar = isLocalDemo ? `
      <div class="demo-role-bar">
        <span style="font-weight:700; color:var(--text-muted); display:flex; align-items:center; gap:0.35rem;">
          <span class="beacon"></span> 1-Click Demo Login:
        </span>
        <button class="role-tag-btn" onclick="RapidResQ.api.quickLogin('admin', 'admin123')">Admin (100% Trust)</button>
        <button class="role-tag-btn" onclick="RapidResQ.api.quickLogin('citizen1', 'pass123')">Citizen (75% Trust)</button>
        <button class="role-tag-btn" onclick="RapidResQ.api.quickLogin('volunteer1', 'pass123')">Volunteer (85% Trust)</button>
        <button class="role-tag-btn" onclick="RapidResQ.api.quickLogin('team1', 'pass123')">Response Team</button>
      </div>
    ` : '';

    const navHtml = `
      ${demoBar}
      <nav class="navbar" aria-label="Main navigation">
        <div class="nav-container">
          <a href="/index.html" class="nav-brand">
            <span class="brand-badge">🛡️</span>
            <span style="display:flex; flex-direction:column; line-height:1.15;">
              <span style="font-weight:800; letter-spacing:-0.01em;">RapidResQ</span>
              <span style="font-size:0.6rem; font-weight:600; color:var(--text-muted); letter-spacing:0.08em; text-transform:uppercase;">Rapid Disaster Response System</span>
            </span>
            <span style="font-size:0.65rem; font-weight:700; color:var(--accent-red); background:var(--accent-red-soft); padding:2px 8px; border-radius:999px; letter-spacing:0.06em;">BD</span>
          </a>

          <ul class="nav-links">
            <li><a href="/index.html" class="nav-link ${activePage === 'home' ? 'active' : ''}" data-i18n="nav.overview">Overview</a></li>
            <li><a href="/map.html" class="nav-link ${activePage === 'map' ? 'active' : ''}" data-i18n="nav.map">🗺️ Live Map</a></li>
            <li><a href="/shelters.html" class="nav-link ${activePage === 'shelters' ? 'active' : ''}" data-i18n="nav.shelters">🏠 Shelters</a></li>
            <li><a href="/missing-persons.html" class="nav-link ${activePage === 'missing-persons' ? 'active' : ''}" data-i18n="nav.missing">🧭 Missing Persons</a></li>
            <li><a href="/dashboard.html" class="nav-link ${activePage === 'dashboard' ? 'active' : ''}" data-i18n="nav.ops">Live Operations</a></li>
            <li><a href="/report-incident.html" class="nav-link ${activePage === 'report' ? 'active' : ''}" style="color:var(--accent-red); font-weight:700;" data-i18n="nav.report">🚨 Report Emergency</a></li>
            <li><a href="/sos.html" class="nav-link ${activePage === 'sos' ? 'active' : ''}" style="color:var(--accent-red); font-weight:800;" data-i18n="nav.sos">🆘 SOS</a></li>
            <li><a href="/teams.html" class="nav-link ${activePage === 'teams' ? 'active' : ''}" data-i18n="nav.units">Response Units</a></li>
            ${userRole === 'VOLUNTEER' ? `<li><a href="/volunteer-portal.html" class="nav-link ${activePage === 'volunteer' ? 'active' : ''}" style="color:var(--emerald); font-weight:700;" data-i18n="nav.signals">📨 My Signals</a></li>` : ''}
            <li><a href="/donations.html" class="nav-link ${activePage === 'donations' ? 'active' : ''}" data-i18n="nav.relief">Relief Campaigns</a></li>
            ${userRole === 'ADMIN' ? `<li><a href="/admin.html" class="nav-link ${activePage === 'admin' ? 'active' : ''}" style="color:#7C3AED; font-weight:700;" data-i18n="nav.command">⚙️ Command Center</a></li>` : ''}
            ${userRole === 'ADMIN' ? `<li><a href="/shelter-admin.html" class="nav-link ${activePage === 'shelter-admin' ? 'active' : ''}" style="color:#059669; font-weight:700;">🏥 Shelter Desk</a></li>` : ''}
            ${userRole === 'ADMIN' ? `<li><a href="/ops-console.html" class="nav-link ${activePage === 'ops' ? 'active' : ''}" style="color:#0E7490; font-weight:700;" data-i18n="nav.teamops">🛰️ Team Ops</a></li>` : ''}
            ${(userRole === 'ADMIN' || userRole === 'RESPONSE_TEAM') ? `<li><a href="/sos-console.html" class="nav-link ${activePage === 'sos-console' ? 'active' : ''}" style="color:var(--accent-red); font-weight:700;" data-i18n="nav.sosqueue">🆘 SOS Queue</a></li>` : ''}
            ${(userRole === 'ADMIN' || userRole === 'RESPONSE_TEAM') ? `<li><a href="/dispatch.html" class="nav-link ${activePage === 'dispatch' ? 'active' : ''}" style="color:#2563EB; font-weight:700;" data-i18n="nav.dispatch">🎯 Dispatch</a></li>` : ''}
            ${(userRole === 'ADMIN' || userRole === 'RESPONSE_TEAM') ? `<li><a href="/inventory.html" class="nav-link ${activePage === 'inventory' ? 'active' : ''}" style="color:#B45309; font-weight:700;">📦 Inventory</a></li>` : ''}
            ${(userRole === 'ADMIN' || userRole === 'RESPONSE_TEAM') ? `<li><a href="/analytics.html" class="nav-link ${activePage === 'analytics' ? 'active' : ''}" style="color:#7C3AED; font-weight:700;">📈 Analytics</a></li>` : ''}
            ${userRole === 'RESPONSE_TEAM' ? `<li><a href="/team-portal.html" class="nav-link ${activePage === 'team-portal' ? 'active' : ''}" style="color:#2563EB; font-weight:700;" data-i18n="nav.program">🧑‍🤝‍🧑 Volunteer Program</a></li>` : ''}
            <li><a href="/mission-reports.html" class="nav-link ${activePage === 'reports' ? 'active' : ''}" data-i18n="nav.reports">Situation Reports</a></li>
          </ul>

          <div class="nav-actions">
            ${authSection}
            <div class="alert-panel" id="rrq-alert-panel" role="region" aria-label="${t('nav.alerts')}" hidden>
              <div class="alert-panel-head">
                <span data-i18n="alert.title">🔔 My notifications</span>
                <span class="alert-head-actions">
                  <button type="button" class="alert-enable" onclick="RapidResQ.markAllAlertsRead()" data-i18n="alert.markall">Mark all read</button>
                  <button type="button" class="alert-enable" onclick="RapidResQ.toggleAlertSettings()" data-i18n="alert.settings">Settings</button>
                </span>
              </div>
              <div class="alert-settings" id="rrq-alert-settings" hidden></div>
              <div id="rrq-alert-list" aria-live="polite"><div class="alert-empty">No alerts yet.</div></div>
            </div>
          </div>
        </div>
      </nav>
    `;

    navPlaceholder.innerHTML = navHtml;
    applyContrast();
    applyLanguage();
    if (user) startAlerts();
  }

  // -------------------------------------------------------------
  // Notifications: stored history, live stream and per-user settings
  // -------------------------------------------------------------
  let alertSource = null;
  let notificationItems = [];
  let notificationPrefs = null;

  function startAlerts() {
    if (alertSource) return;
    const token = getToken();
    if (!token) return;

    alertSource = new EventSource(`/api/alerts/stream?token=${encodeURIComponent(token)}`);
    alertSource.addEventListener('alert', (e) => {
      try {
        receiveAlert(JSON.parse(e.data), true);
      } catch (err) { /* ignore malformed frame */ }
    });
    alertSource.onerror = () => {
      // EventSource reconnects on its own; nothing else to do here.
    };

    const bell = document.getElementById('rrq-alert-bell');
    if (bell) {
      bell.addEventListener('click', (e) => {
        e.stopPropagation();
        const panel = document.getElementById('rrq-alert-panel');
        if (panel) {
          panel.hidden = !panel.hidden;
          bell.setAttribute('aria-expanded', panel.hidden ? 'false' : 'true');
          if (!panel.hidden) loadNotifications();
        }
      });
      document.addEventListener('keydown', (e) => {
        if (e.key !== 'Escape') return;
        const panel = document.getElementById('rrq-alert-panel');
        if (panel && !panel.hidden) {
          panel.hidden = true;
          bell.setAttribute('aria-expanded', 'false');
          bell.focus();
        }
      });
    }
    document.addEventListener('click', (e) => {
      const panel = document.getElementById('rrq-alert-panel');
      if (panel && !panel.hidden && !panel.contains(e.target) && e.target.id !== 'rrq-alert-bell') {
        panel.hidden = true;
      }
    });

    loadNotifications();
    loadNotificationPreferences();
  }

  async function loadNotifications() {
    try {
      const [items, count] = await Promise.all([
        api.getNotifications({ limit: 50 }),
        api.getUnreadNotificationCount()
      ]);
      notificationItems = items || [];
      setAlertBadge(count && typeof count.unread === 'number' ? count.unread : 0);
      renderAlertPanel();
    } catch (err) { /* stay quiet when offline */ }
  }

  function setAlertBadge(count) {
    const badge = document.getElementById('rrq-alert-count');
    if (!badge) return;
    badge.textContent = count > 9 ? '9+' : String(count);
    badge.hidden = count <= 0;
  }

  function receiveAlert(alert, isLive) {
    notificationItems.unshift({
      id: alert.id,
      type: alert.type,
      category: alert.category,
      title: alert.title,
      message: alert.message,
      severity: alert.severity,
      referenceId: alert.incidentId,
      read: false,
      createdAt: alert.createdAt
    });
    while (notificationItems.length > 100) notificationItems.pop();
    renderAlertPanel();
    // The live frame carries the alert id, not the stored notification id. Reload
    // the history shortly after so read actions use the real row id.
    if (isLive) scheduleNotificationRefresh();

    if (isLive && alert.title) {
      showToast(`${alert.title}: ${alert.message}`, alert.severity === 'WARNING' || alert.severity === 'CRITICAL' ? 'warning' : 'info');
      const badge = document.getElementById('rrq-alert-count');
      const current = badge ? (parseInt(badge.textContent, 10) || 0) : 0;
      setAlertBadge(current + 1);
      if (!notificationPrefs || notificationPrefs.desktopEnabled) {
        showDesktopNotification(alert.title, alert.message);
      }
    }
  }

  function renderAlertPanel() {
    const list = document.getElementById('rrq-alert-list');
    if (!list) return;
    if (!notificationItems.length) {
      list.innerHTML = `<div class="alert-empty">${t('alert.empty')}</div>`;
      return;
    }
    list.innerHTML = notificationItems.map(a => `
      <div class="alert-item alert-${(a.severity || 'INFO').toLowerCase()} ${a.read ? 'alert-read' : 'alert-unread'}"
           ${a.read ? '' : `role="button" title="Mark as read" onclick="RapidResQ.markAlertRead('${a.id}')"`}>
        <div class="alert-item-title">${a.title || 'Alert'}${a.read ? '' : ' <span class="alert-dot"></span>'}</div>
        <div class="alert-item-msg">${a.message || ''}</div>
        <div class="alert-item-time">${formatDate(a.createdAt)}</div>
      </div>`).join('');
  }

  let notificationRefreshTimer = null;

  function scheduleNotificationRefresh() {
    if (notificationRefreshTimer) clearTimeout(notificationRefreshTimer);
    notificationRefreshTimer = setTimeout(() => {
      notificationRefreshTimer = null;
      loadNotifications();
    }, 500);
  }

  async function markAlertRead(id) {
    const item = notificationItems.find(n => n.id === id);
    if (!item || item.read) return;
    if (String(id).startsWith('ALR-')) {
      // A live row that is not stored yet: reload to get its history id.
      loadNotifications();
      return;
    }
    try {
      await api.markNotificationRead(id);
      item.read = true;
      renderAlertPanel();
      const badge = document.getElementById('rrq-alert-count');
      const current = badge ? (parseInt(badge.textContent, 10) || 0) : 0;
      setAlertBadge(Math.max(0, current - 1));
    } catch (err) {
      showToast('Could not update this notification.', 'warning');
    }
  }

  async function markAllAlertsRead() {
    try {
      await api.markAllNotificationsRead();
      notificationItems.forEach(n => { n.read = true; });
      renderAlertPanel();
      setAlertBadge(0);
    } catch (err) {
      showToast('Could not mark all notifications as read.', 'warning');
    }
  }

  async function loadNotificationPreferences() {
    try {
      notificationPrefs = await api.getNotificationPreferences();
    } catch (err) {
      notificationPrefs = null;
    }
  }

  function toggleAlertSettings() {
    const box = document.getElementById('rrq-alert-settings');
    if (!box) return;
    box.hidden = !box.hidden;
    if (!box.hidden) renderAlertSettings();
  }

  function renderAlertSettings() {
    const box = document.getElementById('rrq-alert-settings');
    if (!box) return;
    if (!notificationPrefs) {
      box.innerHTML = '<div class="alert-empty">Settings are unavailable right now.</div>';
      return;
    }
    const check = (id, label, value) => `
      <label class="alert-setting-row">
        <input type="checkbox" id="${id}" ${value ? 'checked' : ''}> <span>${label}</span>
      </label>`;
    box.innerHTML = `
      <div class="alert-setting-title">Alert settings</div>
      ${check('rrq-pref-inapp', 'Show alerts in this panel and keep history', notificationPrefs.inAppEnabled)}
      ${check('rrq-pref-desktop', 'Desktop pop-up alerts', notificationPrefs.desktopEnabled)}
      ${check('rrq-pref-incident', 'Incident and dispatch alerts', notificationPrefs.incidentAlerts)}
      ${check('rrq-pref-sos', 'SOS alerts', notificationPrefs.sosAlerts)}
      ${check('rrq-pref-missing', 'Missing person and reunification alerts', notificationPrefs.missingPersonAlerts)}
      <label class="alert-setting-row">
        <span>Lowest severity</span>
        <select id="rrq-pref-severity">
          ${['INFO', 'SUCCESS', 'WARNING', 'CRITICAL'].map(s => `<option value="${s}" ${notificationPrefs.minSeverity === s ? 'selected' : ''}>${s}</option>`).join('')}
        </select>
      </label>
      <div class="alert-setting-actions">
        <button type="button" class="alert-enable" onclick="RapidResQ.enableDesktopAlerts()">Enable pop-ups</button>
        <button type="button" class="alert-save" onclick="RapidResQ.saveAlertSettings()">Save settings</button>
      </div>`;
  }

  async function saveAlertSettings() {
    const value = id => !!document.getElementById(id)?.checked;
    const severity = document.getElementById('rrq-pref-severity')?.value || 'INFO';
    try {
      notificationPrefs = await api.updateNotificationPreferences({
        inAppEnabled: value('rrq-pref-inapp'),
        desktopEnabled: value('rrq-pref-desktop'),
        incidentAlerts: value('rrq-pref-incident'),
        sosAlerts: value('rrq-pref-sos'),
        missingPersonAlerts: value('rrq-pref-missing'),
        minSeverity: severity
      });
      showToast('Alert settings saved.', 'success');
      loadNotifications();
    } catch (err) {
      showToast('Could not save alert settings.', 'warning');
    }
  }

  function showDesktopNotification(title, body) {
    if (!('Notification' in window) || Notification.permission !== 'granted') return;
    try { new Notification(`RapidResQ — ${title}`, { body, icon: '/favicon.ico' }); } catch (e) { /* some browsers block page-level notifications */ }
  }

  async function enableDesktopAlerts() {
    if (!('Notification' in window)) {
      showToast('This browser does not support desktop alerts.', 'warning');
      return;
    }
    const permission = await Notification.requestPermission();
    if (permission === 'granted') {
      showToast('Desktop alerts are on for this device.', 'success');
      new Notification('RapidResQ alerts are on', { body: 'You will get a desktop alert for every critical update.' });
    } else {
      showToast('Desktop alerts stay off. You can change this in the browser settings.', 'warning');
    }
  }

  // -------------------------------------------------------------
  // Route Guards
  // -------------------------------------------------------------
  function requireAuth() {
    if (!isAuthenticated()) {
      showToast('Please login to access this section.', 'warning');
      setTimeout(() => {
        window.location.href = `/login.html?redirect=${encodeURIComponent(window.location.pathname)}`;
      }, 500);
      return false;
    }
    return true;
  }

  function requireAdmin() {
    if (!requireAuth()) return false;
    const user = getUser();
    if (!user || user.role !== 'ADMIN') {
      alert('Access Denied: Administrator role required.');
      window.location.href = '/dashboard.html';
      return false;
    }
    return true;
  }

  // Runs after the page markup exists: skip link, offline bar, saved language.
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initAccessibility);
  } else {
    initAccessibility();
  }

  return {
    api,
    getToken,
    getUser,
    isAuthenticated,
    hasRole,
    toggleTheme,
    showToast,
    getDisasterIcon,
    getDisasterLabel,
    formatSeverityBadge,
    formatStatusBadge,
    formatCurrency,
    formatDate,
    renderNavbar,
    requireAuth,
    requireAdmin,
    enableDesktopAlerts,
    startAlerts,
    toggleLanguage,
    toggleContrast,
    applyLanguage,
    queueIncidentReport,
    flushOutbox,
    getQueuedReports,
    loadNotifications,
    markAlertRead,
    markAllAlertsRead,
    toggleAlertSettings,
    saveAlertSettings
  };
})();
