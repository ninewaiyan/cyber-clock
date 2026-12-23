/* ==========================================================================
   CyberClock // SOC console frontend
   - Live world clock wall (Intl timezones + DST, local zone detection)
   - Live backend telemetry (/api/health, /api/info, /api/zones)
   - Hash router, responsive sidebar, copy helpers
   No dependencies, no inline scripts, no inline styles.
   ========================================================================== */
(() => {
  'use strict';

  const API = {
    health: new URL('api/health', document.baseURI).toString(),
    info: new URL('api/info', document.baseURI).toString(),
    zones: new URL('api/zones', document.baseURI).toString(),
  };

  const ROUTES = {
    overview: { title: 'Overview' },
    'world-clock': { title: 'World Clock' },
    'server-status': { title: 'Server Status' },
    'system-info': { title: 'System Information' },
    setup: { title: 'Setup' },
    about: { title: 'About CyberClock' },
  };

  const ZONE_ALIASES = {
    'Asia/Rangoon': 'Asia/Yangon',
    'Asia/Calcutta': 'Asia/Kolkata',
    'Asia/Katmandu': 'Asia/Kathmandu',
    'Asia/Saigon': 'Asia/Ho_Chi_Minh',
    'Europe/Kiev': 'Europe/Kyiv',
    'Etc/UTC': 'UTC',
    'Etc/GMT': 'UTC',
    'Etc/Universal': 'UTC',
    GMT: 'UTC',
    UTC: 'UTC',
    Universal: 'UTC',
    Zulu: 'UTC',
  };

  const CITY_ALIASES = {
    'Asia/Rangoon': 'Yangon',
    'Asia/Calcutta': 'Kolkata',
    'Asia/Katmandu': 'Kathmandu',
    'Asia/Saigon': 'Ho Chi Minh City',
    'Europe/Kiev': 'Kyiv',
  };

  const REFRESH_INTERVAL_MS = 15000;
  const CLOCK_FORMAT_KEY = 'cyberclock.clockFormat';
  const GAUGE_CIRCUMFERENCE = 2 * Math.PI * 48;
  const DAY_MS = 86400000;

  const state = {
    localZone: detectLocalZone(),
    clockFormat: readClockFormat(),
    info: null,
    health: null,
    catalog: null,
    zonesSignature: '',
    clockNodes: [],
    endpointStatus: { info: false, health: false, zones: false },
    bindings: {},
    refreshing: false,
    pendingRefresh: false,
    currentRoute: 'overview',
    rawJson: '',
    uptimeBase: null,
    formatterCache: new Map(),
    standardOffsetCache: new Map(),
  };

  let sidebar = null;
  let scrim = null;
  let menuToggle = null;
  let appMain = null;
  let desktopMq = null;
  let zoneNames = null;

  /* ------------------------------------------------------------------------
     Small helpers
     ------------------------------------------------------------------------ */

  const byId = (id) => document.getElementById(id);
  const all = (selector, root = document) => Array.from(root.querySelectorAll(selector));
  const pad2 = (value) => String(value).padStart(2, '0');
  const clamp = (value, min, max) => Math.min(max, Math.max(min, value));

  function setText(root, role, value) {
    all(`[data-role="${role}"]`, root).forEach((node) => {
      node.textContent = value;
    });
  }

  function setTextById(id, value) {
    const node = byId(id);
    if (node) node.textContent = value;
  }

  function setBindings(values) {
    Object.assign(state.bindings, values);
    all('[data-bind]').forEach((node) => {
      const key = node.dataset.bind;
      if (Object.prototype.hasOwnProperty.call(state.bindings, key)) {
        node.textContent = state.bindings[key];
      }
    });
  }

  function cloneTemplate(id) {
    const template = byId(id);
    return template.content.firstElementChild.cloneNode(true);
  }

  function announce(message) {
    const region = byId('toast-region');
    if (!region) return;
    region.textContent = '';
    window.setTimeout(() => {
      region.textContent = message;
    }, 10);
  }

  /* ------------------------------------------------------------------------
     Timezone engine
     ------------------------------------------------------------------------ */

  function detectLocalZone() {
    try {
      const zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
      return typeof zone === 'string' && zone ? zone : 'UTC';
    } catch (error) {
      return 'UTC';
    }
  }

  function readClockFormat() {
    try {
      return window.localStorage.getItem(CLOCK_FORMAT_KEY) === '12' ? '12' : '24';
    } catch (error) {
      return '24';
    }
  }

  function applyClockFormatToDom() {
    const is12 = state.clockFormat === '12';
    document.documentElement.classList.toggle('clock-12h', is12);
    all('[data-clock-format]').forEach((button) => {
      const active = button.dataset.clockFormat === state.clockFormat;
      button.classList.toggle('is-active', active);
      button.setAttribute('aria-pressed', String(active));
    });
  }

  function setClockFormat(format) {
    const next = format === '12' ? '12' : '24';
    if (state.clockFormat === next) return;
    state.clockFormat = next;
    try {
      window.localStorage.setItem(CLOCK_FORMAT_KEY, next);
    } catch (error) {
      // Private browsing or blocked storage: the preference stays in memory.
    }
    applyClockFormatToDom();
    tickClocks(new Date());
  }

  function initClockFormat() {
    applyClockFormatToDom();
    all('[data-clock-format]').forEach((button) => {
      button.addEventListener('click', () => setClockFormat(button.dataset.clockFormat));
    });
  }

  function canonicalZone(zone) {
    return ZONE_ALIASES[zone] || zone;
  }

  function sameZone(first, second) {
    return canonicalZone(first) === canonicalZone(second);
  }

  function isUtcZone(zone) {
    return canonicalZone(zone) === 'UTC';
  }

  function formattersFor(zone) {
    let formatters = state.formatterCache.get(zone);
    if (formatters) return formatters;
    const base = { timeZone: zone };
    formatters = {
      parts: new Intl.DateTimeFormat('en-US', {
        ...base,
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
        hourCycle: 'h23',
      }),
      date: new Intl.DateTimeFormat('en-GB', {
        ...base,
        weekday: 'long',
        day: '2-digit',
        month: 'long',
        year: 'numeric',
      }),
      short: new Intl.DateTimeFormat('en-US', {
        ...base,
        timeZoneName: 'short',
      }),
    };
    state.formatterCache.set(zone, formatters);
    return formatters;
  }

  function zonedParts(zone, date) {
    const raw = {};
    for (const part of formattersFor(zone).parts.formatToParts(date)) {
      raw[part.type] = part.value;
    }
    const hour = raw.hour === '24' ? '00' : raw.hour;
    return {
      year: raw.year,
      month: raw.month,
      day: raw.day,
      hour,
      minute: raw.minute,
      second: raw.second,
      dayKey: `${raw.year}-${raw.month}-${raw.day}`,
    };
  }

  function offsetMinutesFromParts(date, parts) {
    const utcSeconds = Math.floor(date.getTime() / 1000) * 1000;
    const wallAsUtc = Date.UTC(
      Number(parts.year),
      Number(parts.month) - 1,
      Number(parts.day),
      Number(parts.hour),
      Number(parts.minute),
      Number(parts.second)
    );
    return Math.round((wallAsUtc - utcSeconds) / 60000);
  }

  function zoneOffsetMinutes(zone, date) {
    return offsetMinutesFromParts(date, zonedParts(zone, date));
  }

  /**
   * Standard (winter) offset is the smaller of the January and July offsets.
   * Comparing the current offset to it tells us whether DST is active, which
   * in turn selects the configured standard or daylight abbreviation.
   */
  function standardOffsetMinutes(zone, year) {
    const key = `${canonicalZone(zone)}:${year}`;
    if (state.standardOffsetCache.has(key)) {
      return state.standardOffsetCache.get(key);
    }
    const january = zoneOffsetMinutes(zone, new Date(Date.UTC(year, 0, 15, 12)));
    const july = zoneOffsetMinutes(zone, new Date(Date.UTC(year, 6, 15, 12)));
    const value = Math.min(january, july);
    state.standardOffsetCache.set(key, value);
    return value;
  }

  function formatOffset(totalMinutes) {
    const sign = totalMinutes < 0 ? '-' : '+';
    const absolute = Math.abs(Math.round(totalMinutes));
    return `UTC${sign}${pad2(Math.floor(absolute / 60))}:${pad2(absolute % 60)}`;
  }

  function shortZoneName(zone, date) {
    const part = formattersFor(zone).short.formatToParts(date).find((item) => item.type === 'timeZoneName');
    return part ? part.value : '';
  }

  function zoneDisplayName(zone) {
    try {
      if (!zoneNames && typeof Intl.DisplayNames === 'function') {
        zoneNames = new Intl.DisplayNames(['en'], { type: 'timeZone' });
      }
      if (zoneNames) {
        const name = zoneNames.of(zone);
        if (name) return name;
      }
    } catch (error) {
      // Fall through to the IANA identifier.
    }
    return zone;
  }

  function cityFromZone(zone) {
    if (Object.prototype.hasOwnProperty.call(CITY_ALIASES, zone)) {
      return CITY_ALIASES[zone];
    }
    const parts = String(zone).split('/').filter(Boolean);
    const last = parts.length ? parts[parts.length - 1] : zone;
    if (zone.startsWith('Etc/') || !zone.includes('/')) {
      return last.replace(/_/g, ' ');
    }
    return last.replace(/_/g, ' ').replace(/\b[a-z]/g, (letter) => letter.toUpperCase());
  }

  function findZoneMeta(zone) {
    const zones = state.catalog && Array.isArray(state.catalog.zones) ? state.catalog.zones : [];
    return zones.find((item) => sameZone(item.zoneId, zone)) || null;
  }

  function snapshotForZone(zone, now) {
    const formatters = formattersFor(zone);
    const parts = zonedParts(zone, now);
    const offsetMinutes = offsetMinutesFromParts(now, parts);
    const year = Number(parts.year);
    const isDst = offsetMinutes > standardOffsetMinutes(zone, year);
    const meta = findZoneMeta(zone);

    let abbreviation;
    if (meta) {
      abbreviation = isDst
        ? meta.daylightAbbreviation || meta.standardAbbreviation
        : meta.standardAbbreviation;
    } else if (isUtcZone(zone)) {
      abbreviation = 'UTC';
    } else {
      abbreviation = shortZoneName(zone, now) || 'LOCAL';
    }

    const hour24 = Number(parts.hour);
    const hour12 = hour24 % 12 === 0 ? 12 : hour24 % 12;

    return {
      hm24: `${parts.hour}:${parts.minute}`,
      hm12: `${hour12}:${parts.minute}`,
      period: hour24 < 12 ? 'AM' : 'PM',
      sec: `:${parts.second}`,
      second: Number(parts.second),
      date: formatters.date.format(now),
      abbr: abbreviation,
      offset: formatOffset(offsetMinutes),
      dayKey: parts.dayKey,
      isDst,
      iso: now.toISOString(),
    };
  }

  function dayDifference(zoneDayKey, localDayKey) {
    const toUtc = (key) => {
      const [year, month, day] = key.split('-').map(Number);
      return Date.UTC(year, month - 1, day);
    };
    return Math.round((toUtc(zoneDayKey) - toUtc(localDayKey)) / DAY_MS);
  }

  function dayLabel(diff) {
    if (diff === 0) return 'SAME DAY';
    if (diff === 1) return 'TOMORROW';
    if (diff === -1) return 'YESTERDAY';
    return diff > 0 ? `+${diff} DAYS` : `${Math.abs(diff)} DAYS AGO`;
  }

  function tickClocks(now) {
    setTextById('topbar-utc', now.toISOString().slice(11, 19));

    const zones = new Set([state.localZone, 'UTC']);
    for (const node of state.clockNodes) {
      if (node.dataset.clockZone) zones.add(node.dataset.clockZone);
    }

    const snapshots = new Map();
    for (const zone of zones) {
      try {
        snapshots.set(zone, snapshotForZone(zone, now));
      } catch (error) {
        // Ignore a zone this browser's Intl data cannot resolve.
      }
    }

    const localSnapshot = snapshots.get(state.localZone);
    const localDayKey = localSnapshot ? localSnapshot.dayKey : now.toISOString().slice(0, 10);
    const show12 = state.clockFormat === '12';

    for (const node of state.clockNodes) {
      const snapshot = snapshots.get(node.dataset.clockZone);
      if (!snapshot) continue;

      setText(node, 'hm', show12 ? snapshot.hm12 : snapshot.hm24);
      setText(node, 'sec', snapshot.sec);
      setText(node, 'period', show12 ? snapshot.period : '');
      all('[data-role="period"]', node).forEach((periodNode) => {
        periodNode.hidden = !show12;
      });
      setText(node, 'date', snapshot.date);
      setText(node, 'abbr', snapshot.abbr);
      setText(node, 'offset', snapshot.offset);

      const timeNode = node.querySelector('[data-role="time"]');
      if (timeNode) timeNode.setAttribute('datetime', snapshot.iso);

      const abbrNode = node.querySelector('[data-role="abbr"]');
      if (abbrNode) {
        abbrNode.title = snapshot.isDst ? 'Daylight saving time is active' : 'Standard time';
      }

      const dayNode = node.querySelector('[data-role="day"]');
      if (dayNode && !dayNode.hidden) {
        const diff = dayDifference(snapshot.dayKey, localDayKey);
        dayNode.textContent = dayLabel(diff);
        dayNode.dataset.day = diff === 0 ? 'today' : diff > 0 ? 'next' : 'prev';
      }
    }

    tickUptime();
  }

  function startClockTicker() {
    const loop = () => {
      tickClocks(new Date());
      const delay = 1000 - (Date.now() % 1000) + 6;
      window.setTimeout(loop, delay);
    };
    loop();
  }

  /* ------------------------------------------------------------------------
     Formatting helpers
     ------------------------------------------------------------------------ */

  function toDate(value) {
    if (!value) return null;
    const date = value instanceof Date ? value : new Date(value);
    return Number.isNaN(date.getTime()) ? null : date;
  }

  function formatUptime(totalSeconds) {
    const seconds = Math.max(0, Math.floor(Number(totalSeconds) || 0));
    const days = Math.floor(seconds / 86400);
    const hours = Math.floor((seconds % 86400) / 3600);
    const minutes = Math.floor((seconds % 3600) / 60);
    const secs = seconds % 60;
    if (days > 0) return `${days}d ${pad2(hours)}h ${pad2(minutes)}m`;
    if (hours > 0) return `${hours}h ${pad2(minutes)}m ${pad2(secs)}s`;
    if (minutes > 0) return `${minutes}m ${pad2(secs)}s`;
    return `${secs}s`;
  }

  function formatBytes(bytes) {
    const value = Number(bytes);
    if (!Number.isFinite(value) || value < 0) return 'N/A';
    if (value >= 1073741824) return `${(value / 1073741824).toFixed(2)} GB`;
    if (value >= 1048576) return `${(value / 1048576).toFixed(1)} MB`;
    if (value >= 1024) return `${(value / 1024).toFixed(1)} KB`;
    return `${Math.round(value)} B`;
  }

  function formatPercent(value) {
    const number = Number(value);
    return Number.isFinite(number) && number >= 0 ? `${number.toFixed(1)}%` : 'N/A';
  }

  function formatCpuMillis(value) {
    const millis = Number(value);
    if (!Number.isFinite(millis) || millis < 0) return 'N/A';
    if (millis < 1000) return `${Math.round(millis)} ms`;
    if (millis < 60000) return `${(millis / 1000).toFixed(2)} s`;
    return `${Math.floor(millis / 60000)}m ${pad2(Math.round((millis % 60000) / 1000))}s`;
  }

  function formatDiskSummary(disk) {
    if (!disk) return 'Unavailable';
    return `${formatBytes(disk.usedBytes)} used of ${formatBytes(disk.totalBytes)} / ${formatBytes(disk.usableBytes)} available`;
  }

  function diskStorageKind(disk) {
    const type = String((disk && disk.storageType) || 'local').toLowerCase();
    return ['physical', 'virtual', 'network', 'host', 'local'].includes(type) ? type : 'local';
  }

  function diskStorageLabel(disk) {
    switch (diskStorageKind(disk)) {
      case 'physical': return 'PHYSICAL DISK';
      case 'virtual': return 'VIRTUAL DISK';
      case 'network': return 'NAS / NETWORK';
      case 'host': return 'HOST SHARE';
      default: return 'LOCAL';
    }
  }

  function formatUtcDateTime(value) {
    const date = toDate(value);
    if (!date) return value ? String(value) : '—';
    const formatted = new Intl.DateTimeFormat('en-GB', {
      timeZone: 'UTC',
      day: '2-digit',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23',
    }).format(date);
    return `${formatted} UTC`;
  }

  function formatUtcTime(value) {
    const date = toDate(value);
    if (!date) return '--:--:--';
    return new Intl.DateTimeFormat('en-GB', {
      timeZone: 'UTC',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23',
    }).format(date);
  }

  function formatUtcDateLong(value) {
    const date = toDate(value);
    if (!date) return '—';
    return new Intl.DateTimeFormat('en-GB', {
      timeZone: 'UTC',
      weekday: 'long',
      day: '2-digit',
      month: 'long',
      year: 'numeric',
    }).format(date);
  }

  function formatLocalDateTime(value) {
    const date = toDate(value);
    if (!date) return value ? String(value) : '—';
    return new Intl.DateTimeFormat(undefined, {
      year: 'numeric',
      month: 'short',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23',
      timeZoneName: 'short',
    }).format(date);
  }

  function tickUptime() {
    if (!state.uptimeBase) return;
    const elapsed = Math.max(0, Math.floor((performance.now() - state.uptimeBase.stamp) / 1000));
    const application = formatUptime(state.uptimeBase.app + elapsed);
    const server = formatUptime(state.uptimeBase.server + elapsed);
    all('[data-live-uptime="application"]').forEach((node) => {
      node.textContent = application;
    });
    all('[data-live-uptime="server"]').forEach((node) => {
      node.textContent = server;
    });
  }

  /* ------------------------------------------------------------------------
     Clock DOM rendering
     ------------------------------------------------------------------------ */

  function updateLocalZoneLabels() {
    all('[data-local-zone]').forEach((node) => {
      node.textContent = state.localZone;
    });
  }

  function renderClockWalls(catalog) {
    const zones = Array.isArray(catalog.zones) ? catalog.zones : [];
    const localMeta = findZoneMeta(state.localZone);

    all('[data-clock-wall]').forEach((wall) => {
      const localSlot = wall.querySelector('[data-slot="local"]');
      const utcSlot = wall.querySelector('[data-slot="utc"]');
      const grid = wall.querySelector('[data-slot="grid"]');

      if (localSlot) {
        const card = cloneTemplate('tpl-spotlight-clock');
        card.classList.add('is-local');
        card.dataset.clockZone = state.localZone;
        setText(card, 'label', 'LOCAL TIMEZONE');
        setText(card, 'badge', 'LOCAL TIMEZONE');
        setText(card, 'city', localMeta ? localMeta.city : cityFromZone(state.localZone));
        setText(
          card,
          'sub',
          localMeta ? localMeta.region : zoneDisplayName(state.localZone)
        );
        setText(card, 'zone', state.localZone);
        localSlot.replaceChildren(card);
      }

      if (utcSlot) {
        const card = cloneTemplate('tpl-spotlight-clock');
        card.classList.add('is-utc');
        card.dataset.clockZone = 'UTC';
        setText(card, 'label', 'GLOBAL REFERENCE');
        setText(card, 'badge', 'UTC REFERENCE');
        setText(card, 'city', 'UTC');
        setText(card, 'sub', 'Coordinated Universal Time');
        setText(card, 'zone', 'UTC');
        utcSlot.replaceChildren(card);
      }

      if (grid) {
        const cards = zones.map((zone) => {
          const card = cloneTemplate('tpl-zone-clock');
          const matchesLocal = sameZone(zone.zoneId, state.localZone);
          card.dataset.clockZone = zone.zoneId;
          setText(card, 'code', zone.code);
          setText(card, 'city', zone.city);
          setText(card, 'sub', zone.country);
          setText(card, 'zone', zone.zoneId);

          const badge = card.querySelector('[data-role="localBadge"]');
          const day = card.querySelector('[data-role="day"]');
          if (matchesLocal) {
            card.classList.add('is-local');
            if (badge) badge.hidden = false;
            if (day) day.hidden = true;
          }
          return card;
        });
        grid.replaceChildren(...cards);
      }
    });

    renderZoneTable(zones);
    refreshClockNodes();
  }

  function renderZoneTable(zones) {
    const body = byId('setup-zones-body');
    if (!body) return;
    body.replaceChildren();

    if (!zones.length) {
      const row = document.createElement('tr');
      const cell = document.createElement('td');
      cell.colSpan = 6;
      cell.className = 'table-empty';
      cell.textContent = 'No timezones available.';
      row.appendChild(cell);
      body.appendChild(row);
      return;
    }

    zones.forEach((zone) => {
      const matchesLocal = sameZone(zone.zoneId, state.localZone);
      const row = document.createElement('tr');
      row.dataset.clockZone = zone.zoneId;
      if (matchesLocal) row.classList.add('is-local');

      const codeCell = document.createElement('td');
      codeCell.className = 'cell-code';
      codeCell.textContent = zone.code;

      const cityCell = document.createElement('td');
      const cityLine = document.createElement('span');
      cityLine.className = 'cell-city';
      cityLine.textContent = zone.city;
      if (matchesLocal) {
        const chip = document.createElement('span');
        chip.className = 'table-local-chip';
        chip.textContent = 'LOCAL TIMEZONE';
        cityLine.appendChild(chip);
      }
      const countryLine = document.createElement('span');
      countryLine.className = 'cell-sub';
      countryLine.textContent = zone.country;
      cityCell.append(cityLine, countryLine);

      const zoneCell = document.createElement('td');
      zoneCell.className = 'cell-mono';
      zoneCell.textContent = zone.zoneId;

      const abbrCell = document.createElement('td');
      abbrCell.className = 'cell-abbr';
      const abbr = document.createElement('span');
      abbr.dataset.role = 'abbr';
      abbr.textContent = '—';
      const abbrNote = document.createElement('span');
      abbrNote.className = 'cell-sub';
      abbrNote.textContent = zone.standardAbbreviation === zone.daylightAbbreviation
        ? `${zone.standardAbbreviation} (no DST)`
        : `${zone.standardAbbreviation} / ${zone.daylightAbbreviation}`;
      abbrCell.append(abbr, abbrNote);

      const timeCell = document.createElement('td');
      timeCell.className = 'cell-time';
      const hm = document.createElement('span');
      hm.dataset.role = 'hm';
      hm.textContent = '--:--';
      const sec = document.createElement('span');
      sec.className = 'cell-sec';
      sec.dataset.role = 'sec';
      sec.textContent = ':--';
      const period = document.createElement('span');
      period.className = 'cell-period';
      period.dataset.role = 'period';
      period.textContent = '';
      period.hidden = state.clockFormat !== '12';
      timeCell.append(hm, sec, period);

      const offsetCell = document.createElement('td');
      offsetCell.className = 'cell-offset';
      const offset = document.createElement('span');
      offset.dataset.role = 'offset';
      offset.textContent = '—';
      offsetCell.appendChild(offset);

      row.append(codeCell, cityCell, zoneCell, abbrCell, timeCell, offsetCell);
      body.appendChild(row);
    });
  }

  function refreshClockNodes() {
    state.clockNodes = all('[data-clock-zone]');
  }

  /* ------------------------------------------------------------------------
     API data, bindings and visual updates
     ------------------------------------------------------------------------ */

  async function fetchJson(url) {
    const response = await fetch(url, {
      cache: 'no-store',
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
    });
    let body = null;
    try {
      body = await response.json();
    } catch (error) {
      body = null;
    }
    if (!response.ok) {
      const failure = new Error(`HTTP ${response.status}`);
      failure.status = response.status;
      throw failure;
    }
    if (body === null) {
      throw new Error('Invalid JSON response');
    }
    return body;
  }

  function failureReason(reason) {
    if (!reason) return 'unreachable';
    return reason.message || 'unreachable';
  }

  function buildInfoBindings(info) {
    const app = info.application || {};
    const deployment = info.deployment || {};
    const runtime = info.runtime || {};
    const os = info.operatingSystem || {};
    const host = info.host || {};
    const memory = info.memory || {};
    const uptime = info.uptime || {};
    const disks = Array.isArray(host.disks) ? host.disks : [];
    const rootDisk = disks.find((disk) => disk.mountPoint === '/') || disks[0] || null;

    const javaVersion = runtime.javaVersion || 'unknown';
    const versionParts = javaVersion.split('.');
    const javaMajor = versionParts[0] === '1' ? versionParts[1] : versionParts[0];
    const serverProduct = runtime.serverProduct || 'Application server';
    const loadAverage = Number(os.systemLoadAverage);
    const heapMax = Number(memory.heapMaxBytes);
    const nonHeapMax = Number(memory.nonHeapMaxBytes);
    const osName = os.name || 'OS';
    const osVersion = os.version || '';
    const physicalTotal = Number(host.physicalMemoryTotalBytes);
    const physicalFree = Number(host.physicalMemoryFreeBytes);
    const physicalUsed = Number(host.physicalMemoryUsedBytes);
    const swapTotal = Number(host.swapTotalBytes);
    const swapFree = Number(host.swapFreeBytes);
    const swapUsed = Number(host.swapUsedBytes);
    const hasPhysical = Number.isFinite(physicalTotal) && physicalTotal > 0;
    const hasSwap = Number.isFinite(swapTotal) && swapTotal > 0;
    const hostUptime = Number(host.hostUptimeSeconds);

    return {
      'app.name': app.name || 'CyberClock',
      'app.version': app.version || '—',
      'app.versionTag': app.version ? `v${app.version}` : '—',
      'app.displayVersion': app.displayVersion || 'CYBERCLOCK',
      'app.buildNumber': app.buildNumber ? `#${app.buildNumber}` : '—',
      'app.buildTimestampUtc': formatUtcDateTime(app.buildTimestamp),
      'app.buildTimestampLocal': formatLocalDateTime(app.buildTimestamp),
      'app.description': app.description || '—',
      'app.javaTarget': app.javaTarget || '—',
      'app.jakartaEe': app.jakartaEe || '—',

      'deployment.environment': deployment.environment || '—',
      'deployment.serverMode': deployment.serverMode || '—',
      'deployment.contextPath': deployment.contextPath || '—',
      'deployment.artifact': deployment.artifact || '—',
      'deployment.groupId': deployment.groupId || '—',
      'deployment.packaging': deployment.packaging || '—',

      'runtime.serverProduct': serverProduct,
      'runtime.serverVersion': runtime.serverVersion || 'unknown',
      'runtime.serverVendor': runtime.serverVendor || 'unknown',
      'runtime.serverInfo': runtime.serverInfo || '—',
      'runtime.javaVersion': javaVersion,
      'runtime.javaVersionLabel': `Java ${javaVersion}`,
      'runtime.javaVendor': runtime.javaVendor || '—',
      'runtime.javaRuntimeName': runtime.javaRuntimeName || '—',
      'runtime.jvmName': runtime.jvmName || '—',
      'runtime.jvmVersion': runtime.jvmVersion || '—',
      'runtime.jvmVendor': runtime.jvmVendor || '—',
      'runtime.servletVersion': runtime.servletVersion || '—',

      'os.name': osName,
      'os.version': osVersion || '—',
      'os.summary': `${osName} ${osVersion}`.trim(),
      'os.architecture': os.architecture || '—',
      'os.processors': String(os.availableProcessors ?? '—'),
      'os.loadAverage': Number.isFinite(loadAverage) && loadAverage >= 0 ? loadAverage.toFixed(2) : 'N/A',

      'host.physicalTotal': hasPhysical ? formatBytes(physicalTotal) : 'Unavailable',
      'host.physicalUsed': hasPhysical && physicalUsed >= 0 ? formatBytes(physicalUsed) : 'N/A',
      'host.physicalFree': hasPhysical && physicalFree >= 0 ? formatBytes(physicalFree) : 'N/A',
      'host.physicalPercent': hasPhysical ? formatPercent(host.physicalMemoryUsagePercent) : 'N/A',
      'host.swapTotal': hasSwap ? formatBytes(swapTotal) : 'Not configured',
      'host.swapUsed': hasSwap && swapUsed >= 0 ? formatBytes(swapUsed) : 'N/A',
      'host.swapFree': hasSwap && swapFree >= 0 ? formatBytes(swapFree) : 'N/A',
      'host.swapPercent': hasSwap ? formatPercent(host.swapUsagePercent) : 'N/A',
      'host.systemCpuPercent': formatPercent(host.systemCpuLoadPercent),
      'host.processCpuPercent': formatPercent(host.processCpuLoadPercent),
      'host.processCpuTime': formatCpuMillis(host.processCpuTimeMillis),
      'host.uptime': Number.isFinite(hostUptime) && hostUptime >= 0 ? formatUptime(hostUptime) : 'N/A',
      'host.diskCount': String(disks.length),
      'host.diskCountLabel': `${disks.length} FILESYSTEM${disks.length === 1 ? '' : 'S'}`,
      'host.rootDiskMount': rootDisk ? rootDisk.mountPoint : '/',
      'host.rootDiskPercent': rootDisk ? formatPercent(rootDisk.usagePercent) : 'N/A',
      'host.rootDiskSummary': formatDiskSummary(rootDisk),

      'memory.heapUsed': formatBytes(memory.heapUsedBytes),
      'memory.heapCommitted': formatBytes(memory.heapCommittedBytes),
      'memory.heapMax': Number.isFinite(heapMax) && heapMax > 0 ? formatBytes(heapMax) : 'Unbounded',
      'memory.heapPercent': formatPercent(memory.heapUsagePercent),
      'memory.nonHeapUsed': formatBytes(memory.nonHeapUsedBytes),
      'memory.nonHeapCommitted': formatBytes(memory.nonHeapCommittedBytes),
      'memory.nonHeapMax': Number.isFinite(nonHeapMax) && nonHeapMax > 0 ? formatBytes(nonHeapMax) : 'Unbounded',
      'memory.nonHeapPercent': formatPercent(memory.nonHeapUsagePercent),

      'uptime.server': formatUptime(uptime.serverUptimeSeconds),
      'uptime.application': formatUptime(uptime.applicationUptimeSeconds),
      'uptime.serverStartedAt': formatUtcDateTime(uptime.serverStartedAt),
      'uptime.applicationStartedAt': formatUtcDateTime(uptime.applicationStartedAt),

      'timestamp.utc': formatUtcDateTime(info.timestamp),
      'timestamp.local': formatLocalDateTime(info.timestamp),
      'serverClock.time': formatUtcTime(info.timestamp),
      'serverClock.date': formatUtcDateLong(info.timestamp),
      'serverClock.zoneLine': 'UTC+00:00 / Coordinated Universal Time',

      'sidebar.systemLine': `${serverProduct} / Java ${javaMajor}`,
    };
  }

  function buildCatalogBindings(catalog) {
    const zones = Array.isArray(catalog.zones) ? catalog.zones : [];
    const interval = Number(catalog.updateIntervalSeconds) > 0 ? Number(catalog.updateIntervalSeconds) : 1;
    return {
      'zones.count': String(catalog.count || zones.length),
      'zones.reference': catalog.reference || 'UTC',
      'zones.updateInterval': `${interval} second${interval === 1 ? '' : 's'}`,
      'zones.localDetection': catalog.localDetection || 'Intl.DateTimeFormat().resolvedOptions().timeZone',
      'zones.daylight': catalog.daylightSaving || 'Automatic (IANA tzdata via Intl)',
    };
  }

  function updateEndpointDisplays(info) {
    const contextPath = info.deployment && info.deployment.contextPath ? info.deployment.contextPath : '/';
    const base = contextPath === '/' ? '' : contextPath.replace(/\/+$/, '');
    const paths = {
      health: `${base}/api/health`,
      info: `${base}/api/info`,
      zones: `${base}/api/zones`,
      ui: `${base}/`,
    };
    all('[data-endpoint-display]').forEach((node) => {
      const value = paths[node.dataset.endpointDisplay];
      if (value) node.textContent = value;
    });
  }

  function setUsageBars(selector, rawValue, withThresholds = true) {
    const numeric = Number(rawValue);
    const value = Number.isFinite(numeric) && numeric > 0 ? clamp(numeric, 0, 100) : 0;
    all(selector).forEach((bar) => {
      bar.value = value;
      if (withThresholds) {
        bar.classList.toggle('is-high', value >= 85 && value < 95);
        bar.classList.toggle('is-critical', value >= 95);
      } else {
        bar.classList.remove('is-high', 'is-critical');
      }
    });
  }

  function updateMemoryVisuals(memory) {
    const heap = clamp(Number(memory.heapUsagePercent) || 0, 0, 100);
    const nonHeap = clamp(Number(memory.nonHeapUsagePercent) || 0, 0, 100);

    setUsageBars('[data-progress="heap"]', heap);
    // Non-heap usage is measured against committed memory when no maximum is
    // configured, so it runs near 100% by design and must not show a red alarm.
    setUsageBars('[data-progress="nonheap"]', nonHeap, false);
    all('[data-gauge="heap"]').forEach((circle) => {
      circle.setAttribute('stroke-dasharray', GAUGE_CIRCUMFERENCE.toFixed(2));
      circle.setAttribute('stroke-dashoffset', (GAUGE_CIRCUMFERENCE * (1 - heap / 100)).toFixed(2));
    });
    all('[data-gauge-box="heap"]').forEach((box) => {
      box.classList.toggle('is-high', heap >= 85 && heap < 95);
      box.classList.toggle('is-critical', heap >= 95);
    });
  }

  function updateHostVisuals(host) {
    const disks = Array.isArray(host.disks) ? host.disks : [];
    const rootDisk = disks.find((disk) => disk.mountPoint === '/') || disks[0] || null;
    setUsageBars('[data-progress="physicalMemory"]', host.physicalMemoryUsagePercent);
    setUsageBars('[data-progress="swap"]', host.swapUsagePercent);
    setUsageBars('[data-progress="systemCpu"]', host.systemCpuLoadPercent);
    setUsageBars('[data-progress="processCpu"]', host.processCpuLoadPercent);
    setUsageBars('[data-progress="rootDisk"]', rootDisk ? rootDisk.usagePercent : 0);
  }

  function renderDiskLists(host) {
    const disks = Array.isArray(host.disks) ? host.disks : [];
    ['server-disks', 'system-disks'].forEach((id) => {
      const container = byId(id);
      if (!container) return;
      container.replaceChildren();

      if (!disks.length) {
        const empty = document.createElement('p');
        empty.className = 'disk-empty';
        empty.textContent = 'Disk space information is not available on this JVM or platform.';
        container.appendChild(empty);
        return;
      }

      disks.forEach((disk) => {
        const row = document.createElement('div');
        row.className = 'disk-row';

        const head = document.createElement('div');
        head.className = 'disk-head';
        const mount = document.createElement('span');
        mount.className = 'disk-mount';
        mount.textContent = disk.mountPoint;
        const fileSystem = document.createElement('span');
        fileSystem.className = 'disk-fs';
        fileSystem.textContent = disk.fileSystem;
        const kind = document.createElement('span');
        kind.className = `disk-kind disk-kind--${diskStorageKind(disk)}`;
        kind.textContent = diskStorageLabel(disk);
        const percent = document.createElement('span');
        percent.className = 'disk-percent';
        percent.textContent = `${formatPercent(disk.usagePercent)} USED`;
        head.append(mount, fileSystem, kind, percent);

        const sourceLine = document.createElement('div');
        sourceLine.className = 'disk-source';
        const sourceValue = String(disk.source || '').trim();
        const modelValue = String(disk.model || '').trim();
        sourceLine.textContent = [sourceValue, modelValue].filter(Boolean).join(' · ') || 'backing device not reported';
        sourceLine.title = 'Backing device or remote export';

        const usage = clamp(Number(disk.usagePercent) || 0, 0, 100);
        const bar = document.createElement('progress');
        bar.className = 'usage-bar usage-bar--cyan';
        if (usage >= 95) bar.classList.add('is-critical');
        else if (usage >= 85) bar.classList.add('is-high');
        bar.max = 100;
        bar.value = usage;
        bar.setAttribute('aria-label', `Disk usage for ${disk.mountPoint}`);

        const meta = document.createElement('div');
        meta.className = 'disk-meta';
        const used = document.createElement('span');
        used.textContent = `${formatBytes(disk.usedBytes)} used`;
        const available = document.createElement('span');
        available.textContent = `${formatBytes(disk.usableBytes)} available`;
        const total = document.createElement('span');
        total.textContent = `${formatBytes(disk.totalBytes)} total`;
        meta.append(used, available, total);

        row.append(head, sourceLine, bar, meta);
        container.appendChild(row);
      });
    });
  }

  function applyInfo(info) {
    if (!info || typeof info !== 'object') return;
    state.info = info;
    setBindings(buildInfoBindings(info));
    updateEndpointDisplays(info);
    updateMemoryVisuals(info.memory || {});
    updateHostVisuals(info.host || {});
    renderDiskLists(info.host || {});

    state.rawJson = JSON.stringify(info, null, 2);
    const rawNode = byId('raw-info');
    if (rawNode) rawNode.textContent = state.rawJson;
    const copyJson = document.querySelector('[data-copy-json]');
    if (copyJson) copyJson.disabled = false;

    const uptime = info.uptime || {};
    state.uptimeBase = {
      app: Math.max(0, Number(uptime.applicationUptimeSeconds) || 0),
      server: Math.max(0, Number(uptime.serverUptimeSeconds) || 0),
      stamp: performance.now(),
    };

    updateDocumentTitle();
  }

  function applyHealth(health) {
    if (!health || typeof health !== 'object') return;
    state.health = health;
    setBindings({
      'health.status': health.status || '—',
      'health.version': health.version || '—',
      'health.service': health.service || '—',
      'health.uptime': formatUptime(health.uptimeSeconds),
    });
  }

  function applyCatalog(catalog) {
    if (!catalog || !Array.isArray(catalog.zones)) return;
    state.catalog = catalog;
    setBindings(buildCatalogBindings(catalog));
    updateLocalZoneLabels();

    const signature = `${JSON.stringify(catalog.zones)}|${state.localZone}`;
    if (signature !== state.zonesSignature) {
      state.zonesSignature = signature;
      renderClockWalls(catalog);
    }
    tickClocks(new Date());
  }

  /* ------------------------------------------------------------------------
     Availability + status UI
     ------------------------------------------------------------------------ */

  function setKpi(key, valueText, detailText, stateValue) {
    const card = document.querySelector(`[data-kpi-card="${key}"]`);
    const valueNode = document.querySelector(`[data-kpi="${key}"]`);
    const detailNode = document.querySelector(`[data-kpi-detail="${key}"]`);
    if (card) card.dataset.state = stateValue;
    if (valueNode) valueNode.textContent = valueText;
    if (detailNode) detailNode.textContent = detailText;
  }

  function updateSystemStatus(allOk, anyOk) {
    let statusState = 'offline';
    let label = 'SYSTEM OFFLINE';
    if (allOk) {
      statusState = 'online';
      label = 'SYSTEM ONLINE';
    } else if (anyOk) {
      statusState = 'degraded';
      label = 'SYSTEM DEGRADED';
    }
    all('[data-system-status]').forEach((node) => {
      node.dataset.state = statusState;
    });
    all('[data-system-status-text]').forEach((node) => {
      node.textContent = label;
    });
  }

  function updateAvailabilityUi(healthOk, health, anyOk) {
    if (healthOk) {
      const statusText = health.status || 'UP';
      const timeLabel = formatUtcTime(health.timestamp);
      const detail = `HTTP 200 / status ${statusText} / ${timeLabel} UTC`;
      setKpi('availability', statusText, detail, 'up');
      setKpi('status-availability', statusText, detail, 'up');

      const banner = byId('status-banner');
      if (banner) {
        banner.dataset.state = 'up';
        setTextById('status-banner-title', 'APPLICATION AVAILABLE');
        setTextById('status-banner-text', `Health endpoint responded 200 OK with status ${statusText} at ${timeLabel} UTC.`);
        setTextById('status-banner-code', statusText);
      }
      return;
    }

    setKpi('availability', 'DOWN', 'Health probe unreachable / retrying automatically', 'down');
    setKpi('status-availability', 'DOWN', 'Health probe unreachable / retrying automatically', 'down');

    const banner = byId('status-banner');
    if (!banner) return;
    if (anyOk) {
      banner.dataset.state = 'degraded';
      setTextById('status-banner-title', 'TELEMETRY PARTIALLY UNAVAILABLE');
      setTextById(
        'status-banner-text',
        'The health probe did not respond, but some runtime telemetry was refreshed. Retry or inspect the application server log.'
      );
      setTextById('status-banner-code', 'DEGRADED');
    } else {
      banner.dataset.state = 'down';
      setTextById('status-banner-title', 'APPLICATION UNREACHABLE');
      setTextById(
        'status-banner-text',
        'The health endpoint could not be reached. Confirm your application server is running and the WAR is deployed.'
      );
      setTextById('status-banner-code', 'DOWN');
    }
  }

  function showAlert(message) {
    const alert = byId('api-alert');
    const text = byId('api-alert-text');
    if (text) text.textContent = message;
    if (alert) alert.hidden = false;
  }

  function hideAlert() {
    const alert = byId('api-alert');
    if (alert) alert.hidden = true;
  }

  function setRefreshBusy(busy) {
    all('[data-refresh]').forEach((button) => {
      button.disabled = busy;
      button.classList.toggle('is-busy', busy);
    });
  }

  async function refreshAll(options = {}) {
    const manual = Boolean(options.manual);
    if (state.refreshing) {
      state.pendingRefresh = state.pendingRefresh || manual;
      return;
    }
    state.refreshing = true;
    if (manual) setRefreshBusy(true);

    try {
      const [infoResult, healthResult, zonesResult] = await Promise.allSettled([
        fetchJson(API.info),
        fetchJson(API.health),
        fetchJson(API.zones),
      ]);

      const ok = {
        info: infoResult.status === 'fulfilled',
        health: healthResult.status === 'fulfilled',
        zones: zonesResult.status === 'fulfilled',
      };
      state.endpointStatus = ok;

      const failures = [];
      if (ok.info) applyInfo(infoResult.value);
      else failures.push(`info (${failureReason(infoResult.reason)})`);

      if (ok.health) applyHealth(healthResult.value);
      else failures.push(`health (${failureReason(healthResult.reason)})`);

      if (ok.zones) applyCatalog(zonesResult.value);
      else failures.push(`zones (${failureReason(zonesResult.reason)})`);

      const okCount = [ok.info, ok.health, ok.zones].filter(Boolean).length;
      const health = ok.health ? healthResult.value : null;
      const healthOk = Boolean(health && health.available !== false && health.status === 'UP');

      updateSystemStatus(okCount === 3, okCount > 0);
      updateAvailabilityUi(healthOk, health, okCount > 0);

      if (failures.length) {
        const tail = state.info
          ? 'Showing the latest available telemetry.'
          : 'Confirm the application is deployed and reachable.';
        showAlert(`Some backend endpoints did not respond: ${failures.join(', ')}. ${tail}`);
        if (!ok.zones && !state.catalog) {
          all('.clock-loading').forEach((node) => {
            node.textContent = 'Timezone catalog unavailable. Use Retry once the server is reachable.';
          });
        }
      } else {
        hideAlert();
      }

      tickUptime();
      tickClocks(new Date());
    } catch (error) {
      state.endpointStatus = { info: false, health: false, zones: false };
      updateSystemStatus(false, false);
      updateAvailabilityUi(false, null, false);
      showAlert(`Unexpected error while reading backend telemetry: ${failureReason(error)}.`);
    } finally {
      state.refreshing = false;
      if (manual) setRefreshBusy(false);
      if (state.pendingRefresh) {
        state.pendingRefresh = false;
        refreshAll({ manual: true });
      }
    }
  }

  function startAutoRefresh() {
    window.setInterval(() => {
      if (!document.hidden) refreshAll({ manual: false });
    }, REFRESH_INTERVAL_MS);
    document.addEventListener('visibilitychange', () => {
      if (!document.hidden) refreshAll({ manual: false });
    });
  }

  /* ------------------------------------------------------------------------
     Clipboard helpers
     ------------------------------------------------------------------------ */

  async function copyText(text) {
    if (!text) return false;
    try {
      if (navigator.clipboard && window.isSecureContext) {
        await navigator.clipboard.writeText(text);
        return true;
      }
    } catch (error) {
      // Fall through to the legacy path.
    }
    try {
      const area = document.createElement('textarea');
      area.value = text;
      area.setAttribute('readonly', '');
      area.className = 'sr-only';
      document.body.appendChild(area);
      area.select();
      const copied = document.execCommand('copy');
      area.remove();
      return copied;
    } catch (error) {
      return false;
    }
  }

  function initCopyButtons() {
    all('[data-copy-target]').forEach((button) => {
      button.addEventListener('click', async () => {
        const target = byId(button.dataset.copyTarget);
        if (!target) return;
        const copied = await copyText(target.textContent.trim());
        if (!copied) {
          announce('Copy failed. Select the command and copy it manually.');
          return;
        }
        const previousLabel = button.getAttribute('aria-label');
        button.dataset.copied = 'true';
        button.setAttribute('aria-label', 'Copied');
        announce('Command copied to clipboard');
        window.setTimeout(() => {
          delete button.dataset.copied;
          if (previousLabel) button.setAttribute('aria-label', previousLabel);
        }, 1600);
      });
    });
  }

  function initCopyJson() {
    const button = document.querySelector('[data-copy-json]');
    if (!button) return;
    button.addEventListener('click', async () => {
      if (!state.rawJson) {
        announce('Telemetry is not loaded yet.');
        return;
      }
      const copied = await copyText(state.rawJson);
      const label = button.querySelector('[data-copy-label]');
      if (!copied) {
        announce('Copy failed. Select the JSON and copy it manually.');
        return;
      }
      button.dataset.copied = 'true';
      if (label) label.textContent = 'Copied';
      announce('System information JSON copied to clipboard');
      window.setTimeout(() => {
        delete button.dataset.copied;
        if (label) label.textContent = 'Copy JSON';
      }, 1600);
    });
  }

  /* ------------------------------------------------------------------------
     Router + sidebar
     ------------------------------------------------------------------------ */

  function updateDocumentTitle() {
    const route = ROUTES[state.currentRoute] || ROUTES.overview;
    const version = state.info && state.info.application && state.info.application.version
      ? ` v${state.info.application.version}`
      : '';
    document.title = `${route.title} // CyberClock${version}`;
  }

  function initRouter() {
    const apply = (fromHashChange) => {
      const raw = (window.location.hash || '#/overview').replace(/^#\/?/, '').replace(/\/+$/, '');
      const known = Object.prototype.hasOwnProperty.call(ROUTES, raw);
      const route = known ? raw : 'overview';
      if (!known) {
        try {
          window.history.replaceState(null, '', '#/overview');
        } catch (error) {
          window.location.hash = '#/overview';
        }
      }

      state.currentRoute = route;

      all('.view').forEach((view) => {
        view.hidden = view.dataset.view !== route;
      });
      all('[data-route]').forEach((link) => {
        const active = link.dataset.route === route;
        link.classList.toggle('is-active', active);
        if (active) link.setAttribute('aria-current', 'page');
        else link.removeAttribute('aria-current');
      });

      setTextById('topbar-page', ROUTES[route].title);
      updateDocumentTitle();

      if (fromHashChange) {
        closeSidebar();
        window.scrollTo({ top: 0, behavior: 'auto' });
        tickClocks(new Date());
      }
    };

    window.addEventListener('hashchange', () => apply(true));
    if (!window.location.hash) {
      try {
        window.history.replaceState(null, '', '#/overview');
      } catch (error) {
        // The default route still works without rewriting the address.
      }
    }
    apply(false);

    all('[data-route]').forEach((link) => {
      link.addEventListener('click', () => {
        if (isSidebarOpen()) closeSidebar();
      });
    });
  }

  function isSidebarOpen() {
    return Boolean(sidebar && sidebar.classList.contains('is-open'));
  }

  function openSidebar() {
    if (!sidebar || !scrim || !menuToggle) return;
    sidebar.classList.add('is-open');
    scrim.hidden = false;
    window.requestAnimationFrame(() => scrim.classList.add('is-visible'));
    sidebar.removeAttribute('inert');
    if (appMain) appMain.setAttribute('inert', '');
    menuToggle.setAttribute('aria-expanded', 'true');
    menuToggle.setAttribute('aria-label', 'Close navigation');
    document.body.classList.add('nav-open');
    const active = sidebar.querySelector('.nav-link.is-active') || sidebar.querySelector('.nav-link');
    if (active) active.focus({ preventScroll: true });
  }

  function closeSidebar() {
    if (!sidebar) return;
    sidebar.classList.remove('is-open');
    if (scrim) {
      scrim.classList.remove('is-visible');
      scrim.hidden = true;
    }
    if (appMain) appMain.removeAttribute('inert');
    if (menuToggle) {
      menuToggle.setAttribute('aria-expanded', 'false');
      menuToggle.setAttribute('aria-label', 'Open navigation');
    }
    document.body.classList.remove('nav-open');
    if (desktopMq && !desktopMq.matches) {
      sidebar.setAttribute('inert', '');
    }
  }

  function syncSidebarMode() {
    if (!sidebar) return;
    if (desktopMq && desktopMq.matches) {
      sidebar.classList.remove('is-open');
      sidebar.removeAttribute('inert');
      if (scrim) {
        scrim.classList.remove('is-visible');
        scrim.hidden = true;
      }
      if (appMain) appMain.removeAttribute('inert');
      if (menuToggle) {
        menuToggle.setAttribute('aria-expanded', 'false');
        menuToggle.setAttribute('aria-label', 'Open navigation');
      }
      document.body.classList.remove('nav-open');
    } else if (!isSidebarOpen()) {
      sidebar.setAttribute('inert', '');
    }
  }

  function initSidebar() {
    sidebar = byId('sidebar');
    scrim = byId('sidebar-scrim');
    menuToggle = byId('menu-toggle');
    appMain = byId('app-main');
    if (!sidebar || !scrim || !menuToggle) return;

    desktopMq = window.matchMedia('(min-width: 1080px)');
    if (typeof desktopMq.addEventListener === 'function') {
      desktopMq.addEventListener('change', syncSidebarMode);
    } else if (typeof desktopMq.addListener === 'function') {
      desktopMq.addListener(syncSidebarMode);
    }

    menuToggle.addEventListener('click', () => {
      if (isSidebarOpen()) {
        closeSidebar();
        menuToggle.focus();
      } else {
        openSidebar();
      }
    });

    scrim.addEventListener('click', () => {
      closeSidebar();
      menuToggle.focus();
    });

    document.addEventListener('keydown', (event) => {
      if (event.key === 'Escape' && isSidebarOpen()) {
        closeSidebar();
        menuToggle.focus();
      }
    });

    syncSidebarMode();
  }

  /* ------------------------------------------------------------------------
     Boot
     ------------------------------------------------------------------------ */

  function init() {
    updateLocalZoneLabels();
    initSidebar();
    initRouter();
    initClockFormat();
    initCopyButtons();
    initCopyJson();

    all('[data-refresh]').forEach((button) => {
      button.addEventListener('click', () => refreshAll({ manual: true }));
    });

    startClockTicker();
    refreshAll({ manual: false });
    startAutoRefresh();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
