/*
 * Travel OS India - native shim.
 *
 * The app shows the website's own files (assets/www) unchanged. This small script is injected before the page
 * starts, ONLY for the app's own address, and gives the page the few phone abilities a bare WebView lacks:
 *   - voice input        (window.SpeechRecognition / webkitSpeechRecognition  -> Android speech recogniser)
 *   - read aloud         (window.speechSynthesis / SpeechSynthesisUtterance   -> Android text-to-speech)
 *   - save a file        (<a download href="blob:..."> -> phone Downloads folder)
 *   - share a file/text  (navigator.share / navigator.canShare -> Android share sheet)
 *   - "installed" mode   (hides the website's "Install app" card)
 *   - system bar colours (status bar + navigation bar follow the page's own colours)
 *   - Back button        (window.__tosBack, called by the app when the phone's Back is pressed)
 * The page talks to the app through the object `TravelOSNative` (androidx.webkit WebMessageListener).
 * `window.__tosCaps` is written in front of this file by the app (what this phone supports).
 */
(function () {
  'use strict';
  var N = window.TravelOSNative;
  if (!N || window.__tosShim) return;
  window.__tosShim = true;
  var caps = window.__tosCaps || {};

  function send(o) { try { N.postMessage(JSON.stringify(o)); } catch (e) { /* app is closing */ } }

  /* Gives an object addEventListener/dispatchEvent plus on<name> properties, like the real browser classes. */
  function makeEvented(self, names) {
    var t = new EventTarget();
    names.forEach(function (n) { self['on' + n] = null; });
    self.addEventListener = t.addEventListener.bind(t);
    self.removeEventListener = t.removeEventListener.bind(t);
    self.dispatchEvent = t.dispatchEvent.bind(t);
  }
  function emit(self, type, props) {
    var ev = new Event(type);
    if (props) Object.keys(props).forEach(function (k) { ev[k] = props[k]; });
    var h = self['on' + type];
    if (typeof h === 'function') { try { h.call(self, ev); } catch (e) { console.error(e); } }
    self.dispatchEvent(ev);
  }

  /* ---------- 1. The app behaves like an installed app ---------- */
  var realMatchMedia = window.matchMedia ? window.matchMedia.bind(window) : null;
  if (realMatchMedia) {
    window.matchMedia = function (q) {
      if (/\(\s*display-mode\s*:\s*(standalone|fullscreen)\s*\)/i.test(String(q))) {
        var base = realMatchMedia('all');
        return new Proxy(base, {
          get: function (t, k) {
            if (k === 'matches') return true;
            if (k === 'media') return String(q);
            var v = t[k];
            return typeof v === 'function' ? v.bind(t) : v;
          }
        });
      }
      return realMatchMedia(q);
    };
  }

  /* ---------- 2. Voice input ---------- */
  var activeSR = null;

  function NativeSpeechRecognition() {
    makeEvented(this, ['start', 'end', 'error', 'result', 'nomatch', 'audiostart', 'audioend', 'soundstart', 'soundend', 'speechstart', 'speechend']);
    this.lang = '';
    this.continuous = false;
    this.interimResults = false;
    this.maxAlternatives = 1;
    this.grammars = null;
  }
  NativeSpeechRecognition.prototype.start = function () {
    if (activeSR && activeSR !== this) finishSR(activeSR);
    activeSR = this;
    send({
      op: 'sr.start',
      lang: this.lang || document.documentElement.lang || 'en-IN',
      interim: !!this.interimResults,
      continuous: !!this.continuous
    });
  };
  NativeSpeechRecognition.prototype.stop = function () { send({ op: 'sr.stop' }); };
  NativeSpeechRecognition.prototype.abort = function () { send({ op: 'sr.abort' }); };
  function finishSR(sr) { emit(sr, 'end'); if (activeSR === sr) activeSR = null; }

  if (caps.speech) {
    window.SpeechRecognition = NativeSpeechRecognition;
    window.webkitSpeechRecognition = NativeSpeechRecognition;
  }

  function onSpeechRecognition(m) {
    var sr = activeSR;
    if (!sr) return;
    if (m.e === 'start') { emit(sr, 'start'); emit(sr, 'audiostart'); }
    else if (m.e === 'speechstart') { emit(sr, 'soundstart'); emit(sr, 'speechstart'); }
    else if (m.e === 'result') {
      var alt = { transcript: String(m.text || ''), confidence: typeof m.conf === 'number' ? m.conf : 0.9 };
      var res = [alt]; res.isFinal = !!m.final; res.item = function (i) { return this[i]; };
      var list = [res]; list.item = function (i) { return this[i]; };
      emit(sr, 'result', { results: list, resultIndex: 0 });
    }
    else if (m.e === 'error') { emit(sr, 'error', { error: m.code || 'aborted', message: m.code || '' }); }
    else if (m.e === 'end') { emit(sr, 'speechend'); emit(sr, 'soundend'); emit(sr, 'audioend'); finishSR(sr); }
  }

  /* ---------- 3. Read aloud ---------- */
  var synth = null;

  function SpeechSynthesisUtterance(text) {
    makeEvented(this, ['start', 'end', 'error', 'pause', 'resume', 'boundary', 'mark']);
    this.text = text === undefined ? '' : String(text);
    this.lang = '';
    this.voice = null;
    this.rate = 1;
    this.pitch = 1;
    this.volume = 1;
  }

  if (caps.tts) {
    synth = (function () {
      var self = {};
      makeEvented(self, ['voiceschanged']);
      var voices = [];
      var queue = [];           /* utterances waiting their turn */
      var cur = null;           /* { u, id } being spoken now */
      var nextId = 1;

      function pump() {
        if (cur || !queue.length) return;
        var u = queue.shift();
        cur = { u: u, id: nextId++ };
        send({
          op: 'tts.speak', id: cur.id, text: u.text,
          lang: u.lang || document.documentElement.lang || 'en-IN',
          voice: u.voice && u.voice.name ? u.voice.name : '',
          rate: u.rate, pitch: u.pitch, volume: u.volume
        });
      }

      self.speak = function (u) { queue.push(u); pump(); };
      self.cancel = function () {
        var all = (cur ? [cur.u] : []).concat(queue);
        cur = null; queue = [];
        if (all.length) send({ op: 'tts.cancel' });
        all.forEach(function (u) { emit(u, 'error', { error: 'canceled' }); });
      };
      self.pause = function () { /* Android's engine cannot pause: not supported, like some browsers */ };
      self.resume = function () { };
      self.getVoices = function () { return voices.slice(); };
      Object.defineProperty(self, 'speaking', { get: function () { return !!cur; } });
      Object.defineProperty(self, 'pending', { get: function () { return queue.length > 0; } });
      Object.defineProperty(self, 'paused', { get: function () { return false; } });

      self._native = function (m) {
        if (m.e === 'voices') {
          voices = (m.voices || []).map(function (v) {
            return { name: v.name, lang: v.lang, default: !!v.def, localService: !!v.local, voiceURI: v.name };
          });
          emit(self, 'voiceschanged');
          return;
        }
        if (!cur || m.id !== cur.id) return;          /* a cancelled utterance finishing late */
        var u = cur.u;
        if (m.e === 'start') emit(u, 'start');
        else if (m.e === 'end') { cur = null; emit(u, 'end'); pump(); }
        else if (m.e === 'error') { cur = null; emit(u, 'error', { error: m.code || 'synthesis-failed' }); pump(); }
      };
      return self;
    })();

    window.SpeechSynthesisUtterance = SpeechSynthesisUtterance;
    Object.defineProperty(window, 'speechSynthesis', { value: synth, configurable: true, enumerable: true });
    document.addEventListener('DOMContentLoaded', function () { send({ op: 'tts.voices' }); });
  }

  /* ---------- messages from the app to the page ---------- */
  N.addEventListener('message', function (ev) {
    var m; try { m = JSON.parse(ev.data); } catch (e) { return; }
    if (!m) return;
    if (m.t === 'sr') onSpeechRecognition(m);
    else if (m.t === 'tts' && synth) synth._native(m);
  });

  /* ---------- 4. Saving files (the website makes a Blob and clicks <a download>) ---------- */
  var blobs = new Map();                       /* blob: address -> Blob, so we never need fetch() (blocked by the page's CSP) */
  var realCreate = URL.createObjectURL.bind(URL);
  var realRevoke = URL.revokeObjectURL.bind(URL);
  URL.createObjectURL = function (obj) {
    var u = realCreate(obj);
    if (obj instanceof Blob) blobs.set(u, obj);
    return u;
  };
  URL.revokeObjectURL = function (u) {
    setTimeout(function () { blobs.delete(u); }, 3000);   /* the click that uses it has long been handled by then */
    return realRevoke(u);
  };

  function toBase64(blob) {
    return new Promise(function (resolve, reject) {
      var fr = new FileReader();
      fr.onload = function () { var s = String(fr.result || ''); resolve(s.slice(s.indexOf(',') + 1)); };
      fr.onerror = function () { reject(fr.error); };
      fr.readAsDataURL(blob);
    });
  }

  function saveAnchor(a) {
    var blob = blobs.get(a.href);
    if (!blob) return false;
    var name = a.getAttribute('download') || 'download';
    toBase64(blob).then(function (b64) { send({ op: 'save', name: name, mime: blob.type || 'application/octet-stream', data: b64 }); });
    return true;
  }

  var realAnchorClick = HTMLAnchorElement.prototype.click;
  HTMLAnchorElement.prototype.click = function () {
    if (this.hasAttribute('download') && saveAnchor(this)) return;
    return realAnchorClick.apply(this, arguments);
  };
  document.addEventListener('click', function (e) {
    var a = e.target && e.target.closest ? e.target.closest('a[download]') : null;
    if (a && saveAnchor(a)) e.preventDefault();
  }, true);

  /* ---------- 5. Sharing ---------- */
  function shareable(d) {
    return !!d && ((d.files && d.files.length) || d.text || d.url || d.title);
  }
  navigator.canShare = function (d) { return !!shareable(d); };
  navigator.share = function (d) {
    if (!shareable(d)) return Promise.reject(new TypeError('Nothing to share'));
    var text = [d.title, d.text, d.url].filter(Boolean).join('\n');
    var f = d.files && d.files[0];
    if (!f) { send({ op: 'share', text: text }); return Promise.resolve(); }
    return toBase64(f).then(function (b64) {
      send({ op: 'share', name: f.name || 'share', mime: f.type || 'application/octet-stream', data: b64, text: d.text || d.title || '' });
    });
  };

  /* ---------- 6. System bar colours follow the page ---------- */
  function parseColor(c) {
    if (!c) return null;
    var m = /^rgba?\(([^)]+)\)$/.exec(c);
    if (m) {
      var p = m[1].split(/[\s,\/]+/).filter(Boolean).map(parseFloat);
      return { r: p[0], g: p[1], b: p[2], a: p.length > 3 ? p[3] : 1 };
    }
    m = /^color\(srgb\s+([^)]+)\)$/.exec(c);              /* what color-mix() gives back */
    if (m) {
      var q = m[1].split(/[\s\/]+/).filter(Boolean).map(parseFloat);
      return { r: q[0] * 255, g: q[1] * 255, b: q[2] * 255, a: q.length > 3 ? q[3] : 1 };
    }
    return null;
  }
  function over(top, under) {
    return { r: top.r * top.a + under.r * (1 - top.a), g: top.g * top.a + under.g * (1 - top.a), b: top.b * top.a + under.b * (1 - top.a), a: 1 };
  }
  function paint(el, under) {
    if (!el) return under;
    var c = parseColor(getComputedStyle(el).backgroundColor);
    if (!c || c.a <= 0) return under;
    return c.a >= 1 ? c : over(c, under);
  }
  function hex(c) {
    return '#' + [c.r, c.g, c.b].map(function (v) { return Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2, '0'); }).join('');
  }
  var lastBars = '';
  function reportBars() {
    try {
      var page = paint(document.body, paint(document.documentElement, { r: 5, g: 6, b: 12, a: 1 }));
      var top = paint(document.querySelector('.v2-top'), page);
      var bottom = paint(document.querySelector('.bottom-nav'), page);
      var splash = document.querySelector('.mv-splash');
      if (splash) {
        var ss = getComputedStyle(splash);
        if (ss.display !== 'none' && parseFloat(ss.opacity) > 0.5) { top = bottom = paint(splash, page); }
      }
      var key = hex(top) + hex(bottom);
      if (key !== lastBars) { lastBars = key; send({ op: 'bars', top: hex(top), bottom: hex(bottom) }); }
    } catch (e) { /* page is still loading */ }
  }
  document.addEventListener('DOMContentLoaded', function () {
    reportBars();
    try {
      new MutationObserver(reportBars).observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme', 'data-accent', 'style', 'class'] });
    } catch (e) { /* ignore */ }
    setInterval(reportBars, 600);
  });
  window.addEventListener('load', reportBars);

  /* ---------- 7. Phone Back button ---------- */
  function visible(e) {
    if (!e) return false;
    var s = getComputedStyle(e);
    return s.display !== 'none' && s.visibility !== 'hidden' && e.getClientRects().length > 0;
  }
  window.__tosBack = function () {
    try {
      var closers = ['.ai-drawer .ai-x', '#psX'];                       /* chat history drawer, photo studio */
      for (var i = 0; i < closers.length; i++) {
        var c = document.querySelector(closers[i]);
        if (visible(c)) { c.click(); return 'handled'; }
      }
      var back = document.querySelector('#screen .back-btn');           /* the "←" button every inner screen has */
      if (visible(back)) { back.click(); return 'handled'; }
      if (typeof state === 'object' && state && state.screen && state.screen !== 'home' && typeof goto === 'function') {
        goto('home'); return 'handled';                                  /* a main tab: first Back goes Home */
      }
    } catch (e) { /* fall through */ }
    return 'exit';
  };
})();
