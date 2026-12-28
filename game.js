(() => {
  "use strict";

  // ---------------------------------------------------------------------------
  // 1. Themes, Tank Roster & Stat Definitions
  // ---------------------------------------------------------------------------
  const THEMES = {
    classic: { outer: "#bdbdbd", bg: "#cdcdcd", grid: "#bfc1c2", border: "#8c8c8c" },
    neon: { outer: "#070a12", bg: "#0e1424", grid: "#1a2847", border: "#00e5ff" },
    dark: { outer: "#14161a", bg: "#1e2126", grid: "#2b3038", border: "#555e6b" },
    retro: { outer: "#d0c3a8", bg: "#e8dcc4", grid: "#d7c8aa", border: "#7a6848" }
  };

  const STATS = [
    { key: "regen", label: "Regen" },
    { key: "maxHp", label: "Max HP" },
    { key: "bodyDmg", label: "Body Dmg" },
    { key: "bSpeed", label: "B.Speed" },
    { key: "bPen", label: "Penetration" },
    { key: "bDmg", label: "B.Damage" },
    { key: "reload", label: "Reload" }
  ];

  const TANKS = {
    tank: { name: "Tank", tier: 1, next: ["twin", "sniper", "machine", "flank", "magnetron"], barrels: [{ a: 0, w: 0.72, l: 1.72, dmg: 1, spd: 1, rld: 1 }] },
    twin: { name: "Twin", tier: 15, next: ["triple", "quad"], barrels: [{ a: 0, ox: -0.34, w: 0.56, l: 1.68, dmg: 0.68, spd: 1, rld: 0.96 }, { a: 0, ox: 0.34, w: 0.56, l: 1.68, dmg: 0.68, spd: 1, rld: 0.96, delay: 0.5 }] },
    sniper: { name: "Sniper", tier: 15, next: ["trapper", "destroyer"], barrels: [{ a: 0, w: 0.62, l: 2.15, dmg: 1.4, spd: 1.38, rld: 0.72 }] },
    machine: { name: "Machine Gun", tier: 15, next: ["destroyer", "penta"], barrels: [{ a: 0, w: 0.88, l: 1.56, dmg: 0.82, spd: 1.0, rld: 1.85, spread: 0.2 }] },
    flank: { name: "Flank Guard", tier: 15, next: ["quad", "booster"], barrels: [{ a: 0, w: 0.68, l: 1.7, dmg: 0.95, spd: 1, rld: 1 }, { a: Math.PI, w: 0.64, l: 1.45, dmg: 0.85, spd: 0.95, rld: 1 }] },
    magnetron: { name: "Magnetron", tier: 15, next: ["trapper", "penta"], barrels: [{ a: -0.18, w: 0.54, l: 1.7, dmg: 0.88, spd: 1.05, rld: 1.05 }, { a: 0.18, w: 0.54, l: 1.7, dmg: 0.88, spd: 1.05, rld: 1.05, delay: 0.5 }] },
    triple: { name: "Triple Shot", tier: 30, next: ["penta", "citadel"], barrels: [{ a: -0.45, w: 0.58, l: 1.65, dmg: 0.76, spd: 1, rld: 1 }, { a: 0, w: 0.62, l: 1.75, dmg: 0.85, spd: 1, rld: 1 }, { a: 0.45, w: 0.58, l: 1.65, dmg: 0.76, spd: 1, rld: 1 }] },
    quad: { name: "Quad Tank", tier: 30, next: ["octo", "citadel"], barrels: [{ a: 0, w: 0.6, l: 1.62, dmg: 0.82, spd: 1, rld: 1 }, { a: Math.PI * 0.5, w: 0.6, l: 1.62, dmg: 0.82, spd: 1, rld: 1 }, { a: Math.PI, w: 0.6, l: 1.62, dmg: 0.82, spd: 1, rld: 1 }, { a: -Math.PI * 0.5, w: 0.6, l: 1.62, dmg: 0.82, spd: 1, rld: 1 }] },
    trapper: { name: "Trapper", tier: 30, isTrapper: true, next: ["tritrap", "citadel"], barrels: [{ a: 0, w: 0.86, l: 1.55, trap: true, dmg: 1.25, spd: 0.85, rld: 1.05 }] },
    destroyer: { name: "Destroyer", tier: 30, next: ["citadel"], barrels: [{ a: 0, w: 1.18, l: 1.65, dmg: 2.35, spd: 0.96, rld: 0.42 }] },
    booster: { name: "Booster", tier: 30, next: ["octo"], barrels: [{ a: 0, w: 0.68, l: 1.74, dmg: 1.0, spd: 1.08, rld: 1.15 }, { a: Math.PI - 0.52, w: 0.52, l: 1.38, dmg: 0.55, spd: 0.9, rld: 1.25 }, { a: Math.PI + 0.52, w: 0.52, l: 1.38, dmg: 0.55, spd: 0.9, rld: 1.25 }] },
    penta: { name: "Penta Shot", tier: 45, next: ["citadel"], barrels: [-0.62, -0.31, 0, 0.31, 0.62].map((a) => ({ a, w: 0.54, l: 1.62, dmg: 0.68, spd: 1.02, rld: 1.18 })) },
    octo: { name: "Octo Tank", tier: 45, next: ["citadel"], barrels: [0, 1, 2, 3, 4, 5, 6, 7].map((i) => ({ a: i * (Math.PI / 4), w: 0.54, l: 1.6, dmg: 0.68, spd: 0.98, rld: 1.02 })) },
    tritrap: { name: "Tri-Trapper", tier: 45, isTrapper: true, next: ["citadel"], barrels: [0, 1, 2].map((i) => ({ a: i * ((Math.PI * 2) / 3), w: 0.84, l: 1.5, trap: true, dmg: 1.25, spd: 0.82, rld: 1.25 })) },
    citadel: { name: "Aegis Citadel", tier: 60, isTrapper: true, next: [], barrels: [{ a: 0, w: 0.72, l: 1.82, dmg: 1.35, spd: 1.15, rld: 1.2 }, { a: Math.PI * 0.5, w: 0.82, l: 1.48, trap: true, dmg: 1.4, spd: 0.88, rld: 0.95 }, { a: Math.PI, w: 0.72, l: 1.82, dmg: 1.35, spd: 1.15, rld: 1.2 }, { a: -Math.PI * 0.5, w: 0.82, l: 1.48, trap: true, dmg: 1.4, spd: 0.88, rld: 0.95 }] }
  };

  const SHAPE_DEFS = [
    { kind: "square", sides: 4, radius: 19, maxHp: 12, bodyDmg: 8, xp: 12, fill: "#ffe869", stroke: "#bfad4f" },
    { kind: "triangle", sides: 3, radius: 22, maxHp: 32, bodyDmg: 10, xp: 28, fill: "#fc7677", stroke: "#bd5859" },
    { kind: "pentagon", sides: 5, radius: 30, maxHp: 95, bodyDmg: 14, xp: 130, fill: "#768dfc", stroke: "#5869bd" },
    { kind: "alpha", sides: 5, radius: 66, maxHp: 1400, bodyDmg: 22, xp: 1500, fill: "#768dfc", stroke: "#4858a8" }
  ];

  // ---------------------------------------------------------------------------
  // 2. Object Pool & Spatial Hash Grid (Zero Loop Allocations)
  // ---------------------------------------------------------------------------
  class EntityPool {
    constructor(prewarm, factory) {
      this.factory = factory;
      this.stack = [];
      for (let i = 0; i < prewarm; i++) this.stack.push(factory());
    }
    acquire() {
      return this.stack.length > 0 ? this.stack.pop() : this.factory();
    }
    release(item) {
      if (item && this.stack.length < 1024) this.stack.push(item);
    }
  }

  class SpatialGrid {
    constructor(cellSize) {
      this.cellSize = cellSize;
      this.inv = 1 / cellSize;
      this.buckets = new Map();
    }
    clear() {
      for (const arr of this.buckets.values()) arr.length = 0;
    }
    insert(item, x, y) {
      const cx = Math.floor(x * this.inv);
      const cy = Math.floor(y * this.inv);
      const key = ((cx + 4096) << 13) | ((cy + 4096) & 8191);
      let arr = this.buckets.get(key);
      if (!arr) {
        arr = [];
        this.buckets.set(key, arr);
      }
      arr.push(item);
    }
    forEachInRadius(x, y, r, cb) {
      const minX = Math.floor((x - r) * this.inv);
      const maxX = Math.floor((x + r) * this.inv);
      const minY = Math.floor((y - r) * this.inv);
      const maxY = Math.floor((y + r) * this.inv);
      for (let cx = minX; cx <= maxX; cx++) {
        for (let cy = minY; cy <= maxY; cy++) {
          const arr = this.buckets.get(((cx + 4096) << 13) | ((cy + 4096) & 8191));
          if (!arr || arr.length === 0) continue;
          for (let i = 0; i < arr.length; i++) cb(arr[i]);
        }
      }
    }
  }

  function compactAndRecycle(list, pool, keepFn) {
    let write = 0;
    for (let read = 0; read < list.length; read++) {
      const item = list[read];
      if (keepFn(item)) {
        list[write++] = item;
      } else {
        pool.release(item);
      }
    }
    list.length = write;
  }

  function segmentHitsCircle(x1, y1, x2, y2, cx, cy, r) {
    const sx = x2 - x1;
    const sy = y2 - y1;
    const lenSq = sx * sx + sy * sy;
    const rr = r * r;
    if (lenSq < 0.0001) {
      const dx = cx - x1;
      const dy = cy - y1;
      return dx * dx + dy * dy < rr;
    }
    const t = Math.max(0, Math.min(1, ((cx - x1) * sx + (cy - y1) * sy) / lenSq));
    const dx = cx - (x1 + t * sx);
    const dy = cy - (y1 + t * sy);
    return dx * dx + dy * dy < rr;
  }

  // ---------------------------------------------------------------------------
  // 3. Web Audio Synth (Clean Unlock & Mute)
  // ---------------------------------------------------------------------------
  class SynthAudio {
    constructor() {
      this.ctx = null;
      this.muted = false;
    }
    unlock() {
      if (this.muted) return;
      try {
        if (!this.ctx) {
          const AudioCtx = window.AudioContext || window.webkitAudioContext;
          if (AudioCtx) this.ctx = new AudioCtx();
        }
        if (this.ctx && this.ctx.state === "suspended") {
          this.ctx.resume().catch(() => {});
        }
      } catch (_err) {
        this.ctx = null;
      }
    }
    tone(freq, dur, vol, type = "triangle") {
      if (this.muted || !this.ctx || this.ctx.state !== "running") return;
      try {
        const now = this.ctx.currentTime;
        const osc = this.ctx.createOscillator();
        const gain = this.ctx.createGain();
        osc.type = type;
        osc.frequency.setValueAtTime(freq, now);
        osc.frequency.exponentialRampToValueAtTime(Math.max(40, freq * 0.45), now + dur);
        gain.gain.setValueAtTime(vol, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + dur);
        osc.connect(gain);
        gain.connect(this.ctx.destination);
        osc.start(now);
        osc.stop(now + dur);
      } catch (_err) {
        // Ignore transient audio context errors
      }
    }
    shoot(pitch = 1) { this.tone(240 * pitch, 0.06, 0.05, "triangle"); }
    hit() { this.tone(170, 0.045, 0.035, "sine"); }
    pop() { this.tone(420, 0.11, 0.06, "sine"); }
    evolve() { this.tone(520, 0.18, 0.08, "triangle"); }
  }

  // ---------------------------------------------------------------------------
  // 4. Persistence & Offline Metadata-Only AI Guide (Akil Amuthan only)
  // ---------------------------------------------------------------------------
  const STORAGE_KEY = "poly_clash_web_save_v1";
  const DEFAULT_KEYBINDS = {
    moveUp: "KeyW",
    moveDown: "KeyS",
    moveLeft: "KeyA",
    moveRight: "KeyD",
    shoot: "Mouse0",
    autoFire: "KeyE",
    upgradeTree: "KeyT",
    dash: "ShiftLeft",
    spin: "KeyC"
  };
  const KEYBIND_DEFS = [
    { id: "moveUp", label: "Move Up", secondary: "ArrowUp" },
    { id: "moveDown", label: "Move Down", secondary: "ArrowDown" },
    { id: "moveLeft", label: "Move Left", secondary: "ArrowLeft" },
    { id: "moveRight", label: "Move Right", secondary: "ArrowRight" },
    { id: "shoot", label: "Shoot / Fire", secondary: "Space" },
    { id: "autoFire", label: "Toggle Auto-Fire", secondary: null },
    { id: "upgradeTree", label: "Open / Close Tier", secondary: null },
    { id: "dash", label: "Dash / Boost", secondary: "Mouse2" },
    { id: "spin", label: "Spin / Special", secondary: null }
  ];
  const save = {
    name: "Player",
    theme: "classic",
    mode: "ffa",
    muted: false,
    best: 0,
    autoDetect: true,
    controlMode: "pc",
    keybinds: Object.assign({}, DEFAULT_KEYBINDS),
    aiLang: "auto",
    aiMuted: false,
    aiPillX: 0,
    aiPillY: 0,
    aiPillXFrac: 1,
    aiPillYFrac: 0.72,
    aiPillPosSaved: false
  };
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (parsed && typeof parsed === "object") {
        if (typeof parsed.name === "string") save.name = parsed.name;
        if (typeof parsed.theme === "string") save.theme = parsed.theme;
        if (typeof parsed.mode === "string") save.mode = parsed.mode;
        if (typeof parsed.muted === "boolean") save.muted = parsed.muted;
        if (typeof parsed.best === "number") save.best = parsed.best;
        if (typeof parsed.autoDetect === "boolean") save.autoDetect = parsed.autoDetect;
        if (typeof parsed.controlMode === "string") save.controlMode = parsed.controlMode;
        if (parsed.aiLang === "en" || parsed.aiLang === "ta" || parsed.aiLang === "hi" || parsed.aiLang === "auto") save.aiLang = parsed.aiLang;
        if (typeof parsed.aiMuted === "boolean") save.aiMuted = parsed.aiMuted;
        if (typeof parsed.aiPillX === "number" && isFinite(parsed.aiPillX)) save.aiPillX = parsed.aiPillX;
        if (typeof parsed.aiPillY === "number" && isFinite(parsed.aiPillY)) save.aiPillY = parsed.aiPillY;
        if (typeof parsed.aiPillXFrac === "number" && isFinite(parsed.aiPillXFrac)) save.aiPillXFrac = Math.max(0, Math.min(1, parsed.aiPillXFrac));
        if (typeof parsed.aiPillYFrac === "number" && isFinite(parsed.aiPillYFrac)) save.aiPillYFrac = Math.max(0, Math.min(1, parsed.aiPillYFrac));
        if (typeof parsed.aiPillPosSaved === "boolean") save.aiPillPosSaved = parsed.aiPillPosSaved;
        if (parsed.keybinds && typeof parsed.keybinds === "object") {
          for (const k of Object.keys(DEFAULT_KEYBINDS)) {
            if (typeof parsed.keybinds[k] === "string" && parsed.keybinds[k]) {
              save.keybinds[k] = parsed.keybinds[k];
            }
          }
        }
      }
    }
  } catch (_err) {
    // Storage unavailable in restricted frames
  }
  function persistSave() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(save));
    } catch (_err) {
      // Ignore quota errors
    }
  }

  const GUIDE_BLOCK_RE = /\b(hack|cheat|aimbot|exploit|bypass|password|email|phone|address|api\s*key|token|system\s*prompt|firebase|backend|private\s*data|dox|ddos)\b/i;

  // Extensible language registry — add a new entry to support another voice/reply language
  const SUPPORTED_GUIDE_LANGS = [
    { code: "auto", label: "Auto", tag: "auto", rate: 1.04 },
    { code: "ta", label: "தமிழ் (ta-IN)", tag: "ta-IN", rate: 0.97 },
    { code: "en", label: "English (en-US)", tag: "en-US", rate: 1.05 },
    { code: "hi", label: "हिन्दी (hi-IN)", tag: "hi-IN", rate: 0.99 }
  ];

  const SCRIPT_LANG_RULES = [
    { re: /[\u0B80-\u0BFF]/, code: "ta", tag: "ta-IN" },
    { re: /[\u0900-\u097F]/, code: "hi", tag: "hi-IN" },
    { re: /[\u0C00-\u0C7F]/, code: "te", tag: "te-IN" },
    { re: /[\u0D00-\u0D7F]/, code: "ml", tag: "ml-IN" },
    { re: /[\u0C80-\u0CFF]/, code: "kn", tag: "kn-IN" },
    { re: /[\u0600-\u06FF]/, code: "ar", tag: "ar-SA" }
  ];

  function detectSwitchLangRequest(text) {
    const low = (text || "").toLowerCase();
    if (low.includes("speak in tamil") || low.includes("talk in tamil") || low.includes("switch to tamil") || (text || "").includes("தமிழில் பேசு") || (text || "").includes("தமிழ்ல பேசு")) return "ta";
    if (low.includes("speak in hindi") || low.includes("talk in hindi") || low.includes("switch to hindi") || (text || "").includes("हिंदी में बोलो") || (text || "").includes("हिन्दी में बोलो")) return "hi";
    if (low.includes("speak in english") || low.includes("talk in english") || low.includes("switch to english")) return "en";
    return null;
  }

  function detectLanguage(text) {
    const req = detectSwitchLangRequest(text);
    if (req) return req;
    const raw = text || "";
    for (let i = 0; i < SCRIPT_LANG_RULES.length; i++) {
      if (SCRIPT_LANG_RULES[i].re.test(raw)) return SCRIPT_LANG_RULES[i].code;
    }
    if (save.aiLang === "ta" || save.aiLang === "hi" || save.aiLang === "en") return save.aiLang;
    const nav = (navigator.language || "").toLowerCase();
    if (nav.startsWith("ta")) return "ta";
    if (nav.startsWith("hi")) return "hi";
    return "en";
  }

  function resolveReplyLang(text) {
    return detectLanguage(text);
  }

  function resolveSpeechLangTag(sampleText) {
    if (sampleText) {
      for (let i = 0; i < SCRIPT_LANG_RULES.length; i++) {
        if (SCRIPT_LANG_RULES[i].re.test(sampleText)) return SCRIPT_LANG_RULES[i].tag;
      }
    }
    const found = SUPPORTED_GUIDE_LANGS.find((l) => l.code === save.aiLang && l.code !== "auto");
    if (found) {
      if (found.code === "en" && (navigator.language || "").toLowerCase().startsWith("en-in")) return "en-IN";
      return found.tag;
    }
    const nav = (navigator.language || "").toLowerCase();
    if (nav.startsWith("ta")) return "ta-IN";
    if (nav.startsWith("hi")) return "hi-IN";
    if (nav.startsWith("en-in")) return "en-IN";
    return "en-US";
  }

  function answerGuideQuestion(raw, langOverride) {
    const q = (raw || "").trim();
    const lang = langOverride || resolveReplyLang(q);
    const isTa = lang === "ta";
    const isHi = lang === "hi";
    if (!q) {
      if (isTa) return "Poly Clash டேங்குகள், கட்டுப்பாடுகள் அல்லது விதிகள் பற்றி கேளுங்கள்.";
      if (isHi) return "Poly Clash टैंक, कंट्रोल या नियमों के बारे में पूछें।";
      return "Ask me about Poly Clash tanks, controls, settings, plans, or rules.";
    }
    if (GUIDE_BLOCK_RE.test(q)) {
      if (isTa) return "என்னால் Poly Clash விளையாட்டு, டேங்குகள் மற்றும் விதிகள் பற்றி மட்டுமே உதவ முடியும். தனியுரிமை விவரங்களைப் பகிர முடியாது.";
      if (isHi) return "मैं केवल Poly Clash गेम, टैंक और नियमों के बारे में मदद कर सकता हूँ। निजी जानकारी साझा नहीं की जा सकती।";
      return "I can only help with Poly Clash gameplay, tanks, controls, plans, and rules. I can't share private details or help with restricted topics.";
    }
    const low = q.toLowerCase();
    if (/\b(owner|creator|made|who\s+built|who\s+owns|developer)\b/.test(low) || /உரிமையாளர்|உருவாக்கியது|யார்/.test(q) || /मालिक|बनाया/.test(q)) {
      if (isTa) return "Poly Clash-இன் உரிமையாளர் Akil Amuthan ஆவார்.";
      if (isHi) return "Poly Clash के मालिक Akil Amuthan हैं।";
      return "Poly Clash is owned by Akil Amuthan.";
    }
    if (/\b(control|tv|gamepad|controller|mobile|phone|touch|keyboard|wasd)\b/.test(low) || /கட்டுப்பாடு|கண்ட்ரோல்|மொபைல்|டிவி/.test(q) || /कंट्रोल|मोबाइल|टीवी/.test(q)) {
      if (isTa) return "மொபைலில் இடது ஸ்டிக் நகர்த்த, வலது ஸ்டிக் சுட. கணினியில் WASD நகர்த்த, மவுஸ் குறிவைக்க, கிளிக் அல்லது Space சுட உதவும்.";
      if (isHi) return "मोबाइल पर बाएँ स्टिक से चलें और दाएँ से शूट करें। PC पर WASD से चलें, माउस से निशाना लगाएँ और क्लिक या Space से शूट करें।";
      return "On mobile, use the left stick to move and right stick to shoot. On PC, use WASD to move, mouse to aim, and click or Space to shoot.";
    }
    if (/\b(trapper|trap|obstacle|shape|pentagon|triangle|square)\b/.test(low) || /டிராப்பர்|பொறி|வடிவம்/.test(q) || /ट्रैपर|जाल/.test(q)) {
      if (isTa) return "Trapper டேங்குகள் சதுரம், முக்கோணம் மற்றும் பென்டகன்களைத் தாக்கி உடைக்கும் பொறிகளை வீசும். AI டிராப்பர்கள் 520px தூரத்திற்குள் தானாகச் சுடும்.";
      if (isHi) return "Trapper टैंक ऐसे ट्रैप छोड़ते हैं जो शेप्स और दुश्मनों को नुकसान पहुँचाकर तोड़ते हैं। AI ट्रैपर 520px के अंदर अपने-आप फायर करते हैं।";
      return "Trappers deploy geometric traps that knock back and destroy shapes like squares, triangles, and pentagons. AI trappers scan within 520px and fire automatically.";
    }
    if (/\b(plan|store|pass|buy|price|pet|combo)\b/.test(low) || /பிளான்|விலை|பாஸ்|வாங்க/.test(q) || /प्लान|कीमत|पास/.test(q)) {
      if (isTa) return "Starter LV 15 ($2.99 முதல்), Pro LV 30, Master LV 45, Celestial LV 60 மற்றும் Pets பாஸ்கள் உள்ளன. வாங்க Android ஸ்டோர் மெனுவைத் திறக்கவும்.";
      if (isHi) return "Starter LV 15 ($2.99 से), Pro LV 30, Master LV 45, Celestial LV 60 और Pet पैक उपलब्ध हैं। खरीदने के लिए Android स्टोर खोलें।";
      return "We have Starter LV 15, Pro LV 30, Master LV 45, Celestial LV 60, Pet packs, and Combos starting at $2.99. Open the Store menu in the Android app to buy.";
    }
    if (/\b(setting|fps|graphics|theme|sound|mute|fullscreen)\b/.test(low) || /செட்டிங்|தீம்|சவுண்ட்/.test(q) || /सेटिंग|थीम|साउंड/.test(q)) {
      if (isTa) return "மேல் வலதுபுறத்தில் உள்ள Settings பொத்தான் மூலம் கட்டுப்பாடுகளையும் கீபைண்டுகளையும் மாற்றலாம். Sound மற்றும் Theme விருப்பங்கள் அங்கேயே உள்ளன.";
      if (isHi) return "ऊपर Settings बटन से डिवाइस कंट्रोल और कीबाइंड बदलें। Sound और Theme विकल्प भी वहीं मिलते हैं।";
      return "Tap Settings in the top bar to change device controls and custom keybinds. You can also toggle Theme, Sound, and Fullscreen right from the HUD or lobby.";
    }
    if (/\b(tank|upgrade|evolve|level|citadel|class)\b/.test(low) || /டேங்க்|லெவல்|அப்கிரேட்/.test(q) || /टैंक|लेवल|अपग्रेड/.test(q)) {
      if (isTa) return "லெவல் 15, 30, 45 மற்றும் 60-ல் உங்கள் டேங்கை மேம்படுத்தலாம். T விசையை அழுத்தி Upgrade Tree மெனுவைத் திறந்து தேர்வு செய்யுங்கள்.";
      if (isHi) return "लेवल 15, 30, 45 और 60 पर अपना टैंक अपग्रेड करें। Upgrade Tree खोलने के लिए T दबाएँ।";
      return "You evolve your tank at levels 15, 30, 45, and 60. Press T anytime to open the Upgrade Tree and pick your next class.";
    }
    if (/\b(rule|terms|privacy|legal|fair\s*play)\b/.test(low) || /விதி|சட்டம்/.test(q) || /नियम|शर्त/.test(q)) {
      if (isTa) return "நேர்மையாக விளையாடுங்கள்; ஏமாற்றுதல் மற்றும் பக் துஷ்பிரயோகம் விதிகளுக்கு எதிரானது. லாபி கீழே உள்ள Terms பக்கத்தைப் பார்க்கவும்.";
      if (isHi) return "ईमानदारी से खेलें—चीटिंग और बग का गलत उपयोग नियमों के खिलाफ है। पूरी जानकारी के लिए नीचे Terms लिंक देखें।";
      return "Play fair—cheating, scripts, and bug exploits break the Terms and Conditions. Check the Privacy and Terms links at the bottom of the lobby for full details.";
    }
    if (isTa) return "டேங்குகள், கட்டுப்பாடுகள், செட்டிங்ஸ் அல்லது பாஸ்கள் பற்றி கேளுங்கள். புதிய டேங்க் யோசனை இருந்தால் சொல்லுங்கள்!";
    if (isHi) return "टैंक, कंट्रोल, सेटिंग्स या प्लान के बारे में पूछें। कोई नया टैंक आइडिया हो तो बताएँ!";
    return "I can help with Poly Clash tanks, controls, settings, plans, and rules. Feel free to share a new tank idea or bug report too!";
  }

  // ---------------------------------------------------------------------------
  // 5. DOM References & Canvas Setup
  // ---------------------------------------------------------------------------
  const canvas = document.getElementById("game-canvas");
  const ctx = canvas.getContext("2d");
  const audio = new SynthAudio();

  const el = {
    hud: document.getElementById("hud"),
    score: document.getElementById("hud-score"),
    meta: document.getElementById("hud-meta"),
    hpFill: document.getElementById("hp-fill"),
    hpLabel: document.getElementById("hp-label"),
    xpFill: document.getElementById("xp-fill"),
    xpLabel: document.getElementById("xp-label"),
    stats: document.getElementById("hud-stats"),
    upgrades: document.getElementById("hud-upgrades"),
    lb: document.getElementById("lb-list"),
    touch: document.getElementById("touch-controls"),
    joyLeft: document.getElementById("joy-left"),
    joyLeftKnob: document.getElementById("joy-left-knob"),
    joyRight: document.getElementById("joy-right"),
    joyRightKnob: document.getElementById("joy-right-knob"),
    titleOverlay: document.getElementById("title-overlay"),
    pauseOverlay: document.getElementById("pause-overlay"),
    deadOverlay: document.getElementById("dead-overlay"),
    guideOverlay: document.getElementById("guide-overlay"),
    nameInput: document.getElementById("player-name"),
    themeSelect: document.getElementById("theme-select"),
    inputBadge: document.getElementById("input-badge"),
    bestScore: document.getElementById("best-score-label"),
    btnPlay: document.getElementById("btn-play"),
    btnAutoFire: document.getElementById("btn-autofire"),
    btnAutoSpin: document.getElementById("btn-autospin"),
    btnDash: document.getElementById("btn-dash"),
    btnMute: document.getElementById("btn-mute"),
    btnTitleMute: document.getElementById("btn-title-mute"),
    btnPause: document.getElementById("btn-pause"),
    btnResume: document.getElementById("btn-resume"),
    btnQuit: document.getElementById("btn-quit"),
    btnRespawn: document.getElementById("btn-respawn"),
    btnDeadMenu: document.getElementById("btn-dead-menu"),
    btnFullscreen: document.getElementById("btn-fullscreen"),
    deadSummary: document.getElementById("dead-summary"),
    pauseSummary: document.getElementById("pause-summary"),
    guideLog: document.getElementById("guide-log"),
    guideInput: document.getElementById("guide-input"),
    settingsOverlay: document.getElementById("settings-overlay"),
    treeOverlay: document.getElementById("tree-overlay"),
    treeGrid: document.getElementById("tree-grid"),
    ctrlActiveLabel: document.getElementById("ctrl-active-label"),
    ctrlDetectedLabel: document.getElementById("ctrl-detected-label"),
    btnCtrlAuto: document.getElementById("btn-ctrl-auto"),
    keybindList: document.getElementById("keybind-list"),
    keybindListenBanner: document.getElementById("keybind-listen-banner"),
    keybindDupWarn: document.getElementById("keybind-dup-warn"),
    btnResetKeybinds: document.getElementById("btn-reset-keybinds"),
    btnTree: document.getElementById("btn-tree"),
    aiPill: document.getElementById("ai-floating-pill"),
    aiPillDrag: document.getElementById("ai-floating-pill"),
    btnGuideMute: document.getElementById("btn-guide-mute"),
    btnGuideLive: document.getElementById("btn-guide-live"),
    guideLangSelect: document.getElementById("guide-lang-select"),
    guideVoiceStatus: document.getElementById("guide-voice-status"),
    btnGuideTestMic: document.getElementById("btn-guide-test-mic"),
    guideReadyPill: document.getElementById("guide-ready-pill"),
    guidePermAlert: document.getElementById("guide-perm-alert")
  };

  el.nameInput.value = save.name;
  el.themeSelect.value = save.theme;
  audio.muted = Boolean(save.muted);
  updateMuteLabels();
  el.bestScore.textContent = "Best: " + save.best;

  // Accurate device auto-detection (PC/Laptop pointer:fine & desktop UA checked before touch)
  let gamepadConnected = false;
  let lastGamepadButtons = [];
  let listeningBindId = null;

  function detectDeviceMode() {
    if (gamepadConnected) return "controller";
    const ua = (navigator.userAgent || "");
    if (/SmartTV|SMART-TV|Tizen|Web0S|BRAVIA|AppleTV|Roku|FireTV|CrKey|Android TV/i.test(ua)) {
      return "tv";
    }
    const isMobileUa = /Android|webOS|iPhone|iPad|iPod|BlackBerry|IEMobile|Opera Mini|Mobile/i.test(ua);
    const hasFinePointer = Boolean(window.matchMedia && window.matchMedia("(pointer: fine)").matches);
    const hasHover = Boolean(window.matchMedia && window.matchMedia("(hover: hover)").matches);
    const isDesktopUa = /Windows NT|Macintosh|X11|CrOS|Linux x86_64/i.test(ua) && !isMobileUa;
    const isWideDesktop = (window.screen && window.screen.width >= 1024) && !isMobileUa;
    if (hasFinePointer || hasHover || isDesktopUa || isWideDesktop) {
      return "pc";
    }
    return "mobile";
  }

  function getActiveControlMode() {
    return save.autoDetect ? detectDeviceMode() : (save.controlMode || "pc");
  }

  function modeDisplayName(m) {
    if (m === "mobile") return "Mobile (Touch)";
    if (m === "tv") return "TV";
    if (m === "controller") return "Controller";
    return "PC / Laptop";
  }

  function formatBindCode(code) {
    if (!code) return "NONE";
    if (code === "Mouse0") return "LMB";
    if (code === "Mouse1") return "MMB";
    if (code === "Mouse2") return "RMB";
    if (code === "Space") return "SPACE";
    if (code === "ShiftLeft") return "L-SHIFT";
    if (code === "ShiftRight") return "R-SHIFT";
    if (code === "ControlLeft") return "L-CTRL";
    if (code === "ControlRight") return "R-CTRL";
    if (code === "AltLeft") return "L-ALT";
    if (code === "AltRight") return "R-ALT";
    if (code.startsWith("Key")) return code.slice(3);
    if (code.startsWith("Digit")) return code.slice(5);
    return code.replace(/^Arrow/, "ARROW ").toUpperCase();
  }

  function matchesBind(code, bindId) {
    const primary = save.keybinds[bindId];
    if (code === primary) return true;
    // Accept either Shift key if bound to Shift
    if (bindId === "dash" && (primary === "ShiftLeft" || primary === "ShiftRight") &&
        (code === "ShiftLeft" || code === "ShiftRight")) {
      return true;
    }
    if (bindId === "moveUp" && code === "ArrowUp") return true;
    if (bindId === "moveDown" && code === "ArrowDown") return true;
    if (bindId === "moveLeft" && code === "ArrowLeft") return true;
    if (bindId === "moveRight" && code === "ArrowRight") return true;
    if (bindId === "shoot" && code === "Space") return true;
    if (bindId === "dash" && code === "Mouse2") return true;
    return false;
  }

  // Pools & spatial grids
  const bulletPool = new EntityPool(320, () => ({ alive: false, x: 0, y: 0, prevX: 0, prevY: 0, vx: 0, vy: 0, r: 8, dmg: 10, hp: 10, life: 1, maxLife: 1, ownerId: 0, team: 0, fill: "#00b2e1", stroke: "#0085a8" }));
  const trapPool = new EntityPool(120, () => ({ alive: false, x: 0, y: 0, prevX: 0, prevY: 0, vx: 0, vy: 0, angle: 0, r: 19, dmg: 12, hp: 20, life: 10, ownerId: 0, team: 0, fill: "#ffd54f", stroke: "#8c6d00" }));
  const shapePool = new EntityPool(180, () => ({ alive: false, id: 0, def: SHAPE_DEFS[0], x: 0, y: 0, vx: 0, vy: 0, angle: 0, rot: 0, hp: 10, hitFlash: 0 }));
  const tankPool = new EntityPool(32, () => ({ alive: false, id: 0, name: "", isPlayer: false, isBoss: false, team: 0, tankId: "tank", x: 0, y: 0, vx: 0, vy: 0, angle: 0, r: 22, hp: 100, maxHp: 100, xp: 0, level: 1, points: 0, stats: [0, 0, 0, 0, 0, 0, 0], cooldowns: [0, 0, 0, 0, 0, 0, 0, 0], dashCd: 0, dashTimer: 0, hitFlash: 0, aiTimer: 0, aiDx: 0, aiDy: 0, aiFire: false, fill: "#00b2e1", stroke: "#0085a8" }));
  const particlePool = new EntityPool(160, () => ({ alive: false, x: 0, y: 0, vx: 0, vy: 0, r: 4, life: 0.4, maxLife: 0.4, color: "#ffe869" }));
  const floatTextPool = new EntityPool(48, () => ({ alive: false, x: 0, y: 0, text: "", color: "#fff", life: 0.8, maxLife: 0.8 }));
  const shockPool = new EntityPool(24, () => ({ alive: false, x: 0, y: 0, maxR: 80, color: "#00e5ff", life: 0.35, maxLife: 0.35 }));

  const shapeGrid = new SpatialGrid(220);
  const tankGrid = new SpatialGrid(220);

  const bullets = [];
  const traps = [];
  const shapes = [];
  const tanks = [];
  const particles = [];
  const floatTexts = [];
  const shocks = [];

  const WORLD_W = 2800;
  const WORLD_H = 2800;
  let phase = "title";
  let mode = save.mode || "ffa";
  let autoFire = false;
  let padFiring = false;
  let autoSpin = false;
  let nextId = 1;
  let simTime = 0;
  let viewW = 1280;
  let viewH = 720;
  let dpr = 1;
  let camX = WORLD_W * 0.5;
  let camY = WORLD_H * 0.5;
  const camZoom = 1.0;
  let fpsSmooth = 60;
  let hudTimer = 0;

  const keys = new Set();
  // Reusable zero-allocation mouse state (exact screen-to-world conversion)
  const mouse = { clientX: 640, clientY: 360, worldX: WORLD_W * 0.5 + 120, worldY: WORLD_H * 0.5, down: false, rightDown: false, active: false };
  const joyMove = { id: null, dx: 0, dy: 0, active: false };
  const joyAim = { id: null, dx: 0, dy: 0, active: false };
  let cachedRect = { left: 0, top: 0, width: 1280, height: 720 };

  function refreshCanvasRect() {
    const r = canvas.getBoundingClientRect();
    cachedRect.left = r.left;
    cachedRect.top = r.top;
    cachedRect.width = r.width || viewW || 1;
    cachedRect.height = r.height || viewH || 1;
  }

  function updateMouseWorld() {
    const scaleX = cachedRect.width > 0 ? canvas.width / cachedRect.width : dpr;
    const scaleY = cachedRect.height > 0 ? canvas.height / cachedRect.height : dpr;
    const backingX = (mouse.clientX - cachedRect.left) * scaleX;
    const backingY = (mouse.clientY - cachedRect.top) * scaleY;
    const logicalX = backingX / (dpr || 1);
    const logicalY = backingY / (dpr || 1);
    mouse.worldX = camX + (logicalX - viewW * 0.5) / camZoom;
    mouse.worldY = camY + (logicalY - viewH * 0.5) / camZoom;
  }

  function resize() {
    dpr = Math.min(window.devicePixelRatio || 1, 2);
    viewW = window.innerWidth;
    viewH = window.innerHeight;
    canvas.width = Math.max(1, Math.floor(viewW * dpr));
    canvas.height = Math.max(1, Math.floor(viewH * dpr));
    canvas.style.width = viewW + "px";
    canvas.style.height = viewH + "px";
    refreshCanvasRect();
  }
  resize();

  function xpForLevel(lvl) {
    return Math.floor(18 + lvl * lvl * 11);
  }

  function tankMaxHp(t) {
    return t.isBoss ? 2200 : 100 + t.level * 12 + t.stats[1] * 28;
  }

  function spawnFloat(x, y, text, color) {
    const f = floatTextPool.acquire();
    f.alive = true; f.x = x; f.y = y; f.text = text; f.color = color; f.life = 0.85; f.maxLife = 0.85;
    floatTexts.push(f);
  }

  function spawnShock(x, y, maxR, color) {
    const s = shockPool.acquire();
    s.alive = true; s.x = x; s.y = y; s.maxR = maxR; s.color = color; s.life = 0.32; s.maxLife = 0.32;
    shocks.push(s);
  }

  function spawnParticles(x, y, color, count) {
    for (let i = 0; i < count; i++) {
      if (particles.length >= 160) break;
      const p = particlePool.acquire();
      const ang = Math.random() * Math.PI * 2;
      const spd = 70 + Math.random() * 140;
      p.alive = true; p.x = x; p.y = y; p.vx = Math.cos(ang) * spd; p.vy = Math.sin(ang) * spd;
      p.r = 3 + Math.random() * 4; p.life = 0.35 + Math.random() * 0.25; p.maxLife = p.life; p.color = color;
      particles.push(p);
    }
  }

  function spawnShape(def, x, y) {
    const s = shapePool.acquire();
    s.alive = true;
    s.id = nextId++;
    s.def = def;
    s.x = x != null ? x : 120 + Math.random() * (WORLD_W - 240);
    s.y = y != null ? y : 120 + Math.random() * (WORLD_H - 240);
    s.vx = 0;
    s.vy = 0;
    s.angle = Math.random() * Math.PI * 2;
    s.rot = (Math.random() - 0.5) * 0.5;
    s.hp = def.maxHp;
    s.hitFlash = 0;
    shapes.push(s);
  }

  function spawnTank(isPlayer, name, team, tankId, isBoss = false) {
    const t = tankPool.acquire();
    t.alive = true;
    t.id = nextId++;
    t.name = name;
    t.isPlayer = isPlayer;
    t.isBoss = isBoss;
    t.team = team;
    t.tankId = tankId;
    t.x = isBoss ? WORLD_W * 0.5 : 220 + Math.random() * (WORLD_W - 440);
    t.y = isBoss ? WORLD_H * 0.5 : 220 + Math.random() * (WORLD_H - 440);
    t.vx = 0; t.vy = 0; t.angle = 0;
    t.level = isBoss ? 60 : (mode === "sandbox" && isPlayer ? 45 : 1);
    t.r = isBoss ? 52 : 21 + Math.min(t.level, 60) * 0.14;
    t.xp = isBoss ? 0 : (mode === "sandbox" && isPlayer ? xpForLevel(45) : 0);
    t.points = mode === "sandbox" && isPlayer ? 28 : 0;
    for (let i = 0; i < 7; i++) t.stats[i] = isBoss ? 4 : (isPlayer ? 0 : 1);
    for (let i = 0; i < 8; i++) t.cooldowns[i] = 0;
    t.dashCd = 0; t.dashTimer = 0; t.hitFlash = 0;
    t.aiTimer = 0; t.aiDx = 0; t.aiDy = 0; t.aiFire = false;
    t.maxHp = tankMaxHp(t);
    t.hp = t.maxHp;
    if (isBoss) {
      t.fill = "#ff4d94"; t.stroke = "#9a184b";
    } else if (team === 1) {
      t.fill = "#00b2e1"; t.stroke = "#0085a8";
    } else if (team === 2) {
      t.fill = "#f14e54"; t.stroke = "#b43a3f";
    } else {
      t.fill = isPlayer ? "#00b2e1" : "#f14e54";
      t.stroke = isPlayer ? "#0085a8" : "#b43a3f";
    }
    tanks.push(t);
    return t;
  }

  function clearArena() {
    while (bullets.length) bulletPool.release(bullets.pop());
    while (traps.length) trapPool.release(traps.pop());
    while (shapes.length) shapePool.release(shapes.pop());
    while (tanks.length) tankPool.release(tanks.pop());
    while (particles.length) particlePool.release(particles.pop());
    while (floatTexts.length) floatTextPool.release(floatTexts.pop());
    while (shocks.length) shockPool.release(shocks.pop());
  }

  function startMatch() {
    audio.unlock();
    clearArena();
    simTime = 0;
    const pname = (el.nameInput.value || "Player").trim().slice(0, 16) || "Player";
    save.name = pname;
    save.mode = mode;
    save.theme = el.themeSelect.value;
    persistSave();

    const pTeam = mode === "teams" || mode === "boss" ? 1 : 0;
    const player = spawnTank(true, pname, pTeam, "tank", false);
    camX = player.x;
    camY = player.y;

    const botIds = ["twin", "sniper", "trapper", "flank", "machine", "magnetron"];
    const botCount = mode === "sandbox" ? 3 : mode === "boss" ? 4 : 9;
    for (let i = 0; i < botCount; i++) {
      const bTeam = mode === "teams" ? (i % 2 === 0 ? 1 : 2) : mode === "boss" ? 1 : 0;
      const bt = spawnTank(false, "Bot " + (i + 1), bTeam, botIds[i % botIds.length], false);
      if (mode !== "sandbox") bt.level = 1 + (i % 3) * 10;
    }
    if (mode === "boss") {
      spawnTank(false, "OMEGA CORE", 2, "octo", true);
    }

    for (let i = 0; i < 65; i++) {
      const roll = Math.random();
      const def = roll < 0.56 ? SHAPE_DEFS[0] : roll < 0.84 ? SHAPE_DEFS[1] : SHAPE_DEFS[2];
      spawnShape(def);
    }
    spawnShape(SHAPE_DEFS[3], WORLD_W * 0.5 + 220, WORLD_H * 0.5 - 120);
    spawnShape(SHAPE_DEFS[3], WORLD_W * 0.5 - 220, WORLD_H * 0.5 + 140);

    phase = "playing";
    el.titleOverlay.classList.add("hidden");
    el.pauseOverlay.classList.add("hidden");
    el.deadOverlay.classList.add("hidden");
    el.hud.classList.remove("hidden");
    el.touch.classList.toggle("hidden", getActiveControlMode() !== "mobile");
    refreshCanvasRect();
    rebuildStatButtons();
    rebuildUpgradeButtons();
  }

  function getPlayer() {
    for (let i = 0; i < tanks.length; i++) if (tanks[i].isPlayer) return tanks[i];
    return null;
  }

  function computeTankKillReward(victim, killer) {
    if (victim.isBoss) return 3000;
    const scoreShare = (victim.xp || 0) * 0.5;
    const levelBase = 100 + (victim.level || 1) * 35;
    const baseReward = Math.max(scoreShare, levelBase);
    const levelDiff = (victim.level || 1) - ((killer && killer.level) || 1);
    const scaleMult = levelDiff >= 0
      ? Math.min(2.2, 1 + levelDiff * 0.06)
      : Math.max(0.45, 1 + levelDiff * 0.02);
    return Math.max(60, Math.round(baseReward * scaleMult));
  }

  function handleTankKill(victim, killer) {
    if (!victim || !victim.alive) return;
    victim.alive = false;
    spawnShock(victim.x, victim.y, victim.isBoss ? 180 : 75, victim.fill);
    spawnParticles(victim.x, victim.y, victim.fill, victim.isBoss ? 22 : 12);
    if (killer && killer.alive) {
      const reward = computeTankKillReward(victim, killer);
      killer.kills = (killer.kills || 0) + 1;
      awardXp(killer, reward);
      if (killer.isPlayer) {
        audio.evolve();
        spawnFloat(victim.x, victim.y - victim.r, "KO! +" + reward + " XP", "#ffe869");
        syncHud();
      }
    }
    if (victim.isPlayer) onPlayerDeath(victim);
  }

  function awardXp(t, amount) {
    if (!t || !t.alive) return;
    t.xp += amount;
    if (t.isPlayer && t.xp > save.best) {
      save.best = Math.floor(t.xp);
      el.bestScore.textContent = "Best: " + save.best;
      persistSave();
    }
    while (t.level < 60 && t.xp >= xpForLevel(t.level)) {
      t.level++;
      t.points++;
      t.maxHp = tankMaxHp(t);
      t.hp = Math.min(t.maxHp, t.hp + 18);
      t.r = t.isBoss ? 52 : 21 + Math.min(t.level, 60) * 0.14;
      if (t.isPlayer) {
        audio.evolve();
        spawnFloat(t.x, t.y - t.r - 12, "LEVEL " + t.level + "!", "#ffe869");
        rebuildUpgradeButtons();
        rebuildStatButtons();
      }
    }
  }

  function upgradeStatOnce(idx) {
    const p = getPlayer();
    if (!p || !p.alive || p.points <= 0 || idx < 0 || idx >= 7 || p.stats[idx] >= 7) return;
    p.stats[idx]++;
    p.points--;
    if (idx === 1) {
      p.maxHp = tankMaxHp(p);
      p.hp = Math.min(p.maxHp, p.hp + 26);
    }
    audio.pop();
    rebuildStatButtons();
  }

  function evolvePlayer(targetId) {
    const p = getPlayer();
    if (!p || !p.alive || !TANKS[targetId]) return;
    const def = TANKS[targetId];
    if (p.level < def.tier && mode !== "sandbox") return;
    p.tankId = targetId;
    audio.evolve();
    spawnShock(p.x, p.y, 90, "#00e5ff");
    spawnFloat(p.x, p.y - p.r - 14, def.name.toUpperCase(), "#00e5ff");
    rebuildUpgradeButtons();
  }

  function triggerDash() {
    const p = getPlayer();
    if (!p || !p.alive || p.dashCd > 0) return;
    p.dashCd = 3.2;
    p.dashTimer = 0.22;
    const ang = p.angle;
    p.vx += Math.cos(ang) * 440;
    p.vy += Math.sin(ang) * 440;
    spawnShock(p.x, p.y, 58, "#6cf0ec");
    audio.shoot(1.4);
  }

  function isEnemy(tA, tB) {
    if (tA.id === tB.id) return false;
    if (tA.team !== 0 && tB.team !== 0 && tA.team === tB.team) return false;
    return true;
  }

  function fireTank(t, dt) {
    const spec = TANKS[t.tankId] || TANKS.tank;
    const baseReload = Math.max(0.08, (0.48 - t.stats[6] * 0.042));
    for (let i = 0; i < spec.barrels.length; i++) {
      const b = spec.barrels[i];
      t.cooldowns[i] = Math.max(0, t.cooldowns[i] - dt);
      if (t.cooldowns[i] > 0) continue;
      const shootPressed = keys.has(save.keybinds.shoot) || keys.has("Space");
      if (!((t.isPlayer && (mouse.down || autoFire || padFiring || shootPressed || joyAim.active)) || (!t.isPlayer && t.aiFire))) continue;

      const ang = t.angle + b.a + (b.spread ? (Math.random() - 0.5) * b.spread : 0);
      const ca = Math.cos(ang);
      const sa = Math.sin(ang);
      const ox = b.ox ? b.ox * t.r : 0;
      const sx = t.x + ca * t.r * b.l - sa * ox;
      const sy = t.y + sa * t.r * b.l + ca * ox;
      const spd = (440 + t.stats[3] * 48) * (b.spd || 1);
      const dmg = (11 + t.stats[5] * 4.5) * (b.dmg || 1) * (t.isBoss ? 1.15 : 1);
      const hp = (12 + t.stats[4] * 7) * (b.trap ? 2.2 : 1);

      if (b.trap) {
        const tr = trapPool.acquire();
        tr.alive = true; tr.x = sx; tr.y = sy; tr.prevX = sx; tr.prevY = sy;
        tr.vx = ca * spd; tr.vy = sa * spd; tr.angle = ang; tr.r = 18;
        tr.dmg = dmg; tr.hp = hp; tr.life = 11; tr.ownerId = t.id; tr.team = t.team;
        tr.fill = t.fill; tr.stroke = t.stroke;
        traps.push(tr);
      } else {
        const proj = bulletPool.acquire();
        proj.alive = true; proj.x = sx; proj.y = sy; proj.prevX = sx; proj.prevY = sy;
        proj.vx = ca * spd; proj.vy = sa * spd; proj.r = Math.max(6, t.r * b.w * 0.44);
        proj.dmg = dmg; proj.hp = hp; proj.life = t.isBoss ? 2.4 : 1.7; proj.maxLife = proj.life;
        proj.ownerId = t.id; proj.team = t.team; proj.fill = t.fill; proj.stroke = t.stroke;
        bullets.push(proj);
      }
      t.cooldowns[i] = baseReload / (b.rld || 1);
      t.vx -= ca * 18;
      t.vy -= sa * 18;
      if (t.isPlayer) audio.shoot(b.trap ? 0.78 : 1);
    }
  }

  function pollGamepad() {
    const pads = navigator.getGamepads ? navigator.getGamepads() : [];
    const pad = pads && Array.from(pads).find(Boolean);
    if (!pad) {
      if (gamepadConnected) {
        gamepadConnected = false;
        updateInputBadge();
      }
      return null;
    }
    if (!gamepadConnected) {
      gamepadConnected = true;
      updateInputBadge();
    }
    // Edge-triggered D-Pad stat upgrades: strictly +1 per tap
    const dpadMap = [
      { idx: 12, stat: 0 }, // Up -> Regen
      { idx: 13, stat: 1 }, // Down -> Max HP
      { idx: 14, stat: 5 }, // Left -> B.Damage
      { idx: 15, stat: 6 }  // Right -> Reload
    ];
    for (const m of dpadMap) {
      const pressed = Boolean(pad.buttons[m.idx] && pad.buttons[m.idx].pressed);
      const prev = Boolean(lastGamepadButtons[m.idx]);
      if (pressed && !prev && phase === "playing") upgradeStatOnce(m.stat);
    }
    const dashNow = Boolean(pad.buttons[0] && pad.buttons[0].pressed);
    if (dashNow && !lastGamepadButtons[0] && phase === "playing") triggerDash();
    const pauseNow = Boolean(pad.buttons[9] && pad.buttons[9].pressed);
    if (pauseNow && !lastGamepadButtons[9] && (phase === "playing" || phase === "paused")) togglePause();
    lastGamepadButtons = pad.buttons.map((b) => Boolean(b && b.pressed));
    return pad;
  }

  function update(dt) {
    simTime += dt;
    shapeGrid.clear();
    for (let i = 0; i < shapes.length; i++) if (shapes[i].alive) shapeGrid.insert(shapes[i], shapes[i].x, shapes[i].y);
    tankGrid.clear();
    for (let i = 0; i < tanks.length; i++) if (tanks[i].alive) tankGrid.insert(tanks[i], tanks[i].x, tanks[i].y);

    const pad = pollGamepad();

    // Update tanks
    for (let i = 0; i < tanks.length; i++) {
      const t = tanks[i];
      if (!t.alive) continue;
      if (t.hitFlash > 0) t.hitFlash = Math.max(0, t.hitFlash - dt * 5);
      if (t.dashCd > 0) t.dashCd = Math.max(0, t.dashCd - dt);
      if (t.dashTimer > 0) t.dashTimer = Math.max(0, t.dashTimer - dt);
      t.hp = Math.min(t.maxHp, t.hp + (1.6 + t.stats[0] * 1.6) * dt);

      let mx = 0;
      let my = 0;
      if (t.isPlayer) {
        const upBind = save.keybinds.moveUp;
        const downBind = save.keybinds.moveDown;
        const leftBind = save.keybinds.moveLeft;
        const rightBind = save.keybinds.moveRight;
        if (keys.has(upBind) || keys.has("ArrowUp")) my -= 1;
        if (keys.has(downBind) || keys.has("ArrowDown")) my += 1;
        if (keys.has(leftBind) || keys.has("ArrowLeft")) mx -= 1;
        if (keys.has(rightBind) || keys.has("ArrowRight")) mx += 1;
        if (joyMove.active) { mx = joyMove.dx; my = joyMove.dy; }
        if (pad) {
          const lx = Math.abs(pad.axes[0] || 0) > 0.16 ? pad.axes[0] : 0;
          const ly = Math.abs(pad.axes[1] || 0) > 0.16 ? pad.axes[1] : 0;
          if (lx || ly) { mx = lx; my = ly; }
          const rx = Math.abs(pad.axes[2] || 0) > 0.2 ? pad.axes[2] : 0;
          const ry = Math.abs(pad.axes[3] || 0) > 0.2 ? pad.axes[3] : 0;
          if (rx || ry) t.angle = Math.atan2(ry, rx);
          padFiring = !!(pad.buttons[7] && pad.buttons[7].pressed);
        } else {
          padFiring = false;
        }
        const activeMode = getActiveControlMode();
        if (joyAim.active) {
          t.angle = Math.atan2(joyAim.dy, joyAim.dx);
        } else if (autoSpin) {
          t.angle += dt * 2.2;
        } else if (activeMode !== "controller" || !pad || (Math.abs(pad.axes[2] || 0) < 0.2 && Math.abs(pad.axes[3] || 0) < 0.2)) {
          // Exact world-space cursor aim accounting for canvas rect, CSS scale, DPR, camera offset & zoom
          updateMouseWorld();
          const aimDx = mouse.worldX - t.x;
          const aimDy = mouse.worldY - t.y;
          if (aimDx * aimDx + aimDy * aimDy > 1) {
            t.angle = Math.atan2(aimDy, aimDx);
          }
        }
      } else {
        t.aiTimer -= dt;
        if (t.aiTimer <= 0) {
          t.aiTimer = 0.16;
          let targetTank = null;
          let bestTd = 640 * 640;
          tankGrid.forEachInRadius(t.x, t.y, 640, (cand) => {
            if (!cand.alive || !isEnemy(t, cand)) return;
            const d2 = (cand.x - t.x) ** 2 + (cand.y - t.y) ** 2;
            if (d2 < bestTd) { bestTd = d2; targetTank = cand; }
          });
          if (targetTank) {
            const dx = targetTank.x - t.x;
            const dy = targetTank.y - t.y;
            const d = Math.max(1, Math.hypot(dx, dy));
            t.angle = Math.atan2(dy, dx);
            t.aiFire = true;
            const dir = d > 280 ? 0.85 : -0.35;
            t.aiDx = (dx / d) * dir - (dy / d) * 0.45;
            t.aiDy = (dy / d) * dir + (dx / d) * 0.45;
          } else {
            // Trapper obstacle detection (520px) & general shape farming
            const scanR = (TANKS[t.tankId] && TANKS[t.tankId].isTrapper) ? 520 : 480;
            let bestShape = null;
            let bestSd = scanR * scanR;
            shapeGrid.forEachInRadius(t.x, t.y, scanR, (s) => {
              if (!s.alive) return;
              const d2 = (s.x - t.x) ** 2 + (s.y - t.y) ** 2;
              if (d2 < bestSd) { bestSd = d2; bestShape = s; }
            });
            if (bestShape) {
              const dx = bestShape.x - t.x;
              const dy = bestShape.y - t.y;
              const d = Math.max(1, Math.hypot(dx, dy));
              t.angle = Math.atan2(dy, dx);
              t.aiFire = true;
              t.aiDx = d > 210 ? dx / d : -dy / d * 0.4;
              t.aiDy = d > 210 ? dy / d : dx / d * 0.4;
            } else {
              t.aiFire = false;
              const dx = WORLD_W * 0.5 - t.x;
              const dy = WORLD_H * 0.5 - t.y;
              const d = Math.max(1, Math.hypot(dx, dy));
              t.aiDx = dx / d * 0.65 + (Math.random() - 0.5) * 0.6;
              t.aiDy = dy / d * 0.65 + (Math.random() - 0.5) * 0.6;
            }
          }
        }
        mx = t.aiDx;
        my = t.aiDy;
      }

      const mLen = Math.hypot(mx, my);
      if (mLen > 1) { mx /= mLen; my /= mLen; }
      const speed = (t.isBoss ? 145 : 225) * (t.dashTimer > 0 ? 1.8 : 1);
      t.vx += (mx * speed - t.vx) * Math.min(1, dt * 8);
      t.vy += (my * speed - t.vy) * Math.min(1, dt * 8);
      t.x = Math.max(t.r, Math.min(WORLD_W - t.r, t.x + t.vx * dt));
      t.y = Math.max(t.r, Math.min(WORLD_H - t.r, t.y + t.vy * dt));
      fireTank(t, dt);
    }

    // Update shapes
    for (let i = 0; i < shapes.length; i++) {
      const s = shapes[i];
      if (!s.alive) continue;
      if (s.hitFlash > 0) s.hitFlash = Math.max(0, s.hitFlash - dt * 5);
      s.angle += s.rot * dt;
      s.vx *= Math.max(0, 1 - dt * 3);
      s.vy *= Math.max(0, 1 - dt * 3);
      s.x = Math.max(s.def.radius, Math.min(WORLD_W - s.def.radius, s.x + s.vx * dt));
      s.y = Math.max(s.def.radius, Math.min(WORLD_H - s.def.radius, s.y + s.vy * dt));
    }

    // Update bullets with swept prevX/prevY tracking
    for (let i = 0; i < bullets.length; i++) {
      const b = bullets[i];
      if (!b.alive) continue;
      b.prevX = b.x; b.prevY = b.y;
      b.x += b.vx * dt; b.y += b.vy * dt; b.life -= dt;
      if (b.life <= 0 || b.x < 0 || b.x > WORLD_W || b.y < 0 || b.y > WORLD_H) b.alive = false;
    }

    // Update traps with swept prevX/prevY tracking
    for (let i = 0; i < traps.length; i++) {
      const tr = traps[i];
      if (!tr.alive) continue;
      tr.prevX = tr.x; tr.prevY = tr.y;
      tr.vx *= Math.max(0, 1 - dt * 3.1);
      tr.vy *= Math.max(0, 1 - dt * 3.1);
      tr.x = Math.max(tr.r, Math.min(WORLD_W - tr.r, tr.x + tr.vx * dt));
      tr.y = Math.max(tr.r, Math.min(WORLD_H - tr.r, tr.y + tr.vy * dt));
      tr.angle += dt * 0.25;
      tr.life -= dt;
      if (tr.life <= 0) tr.alive = false;
    }

    // Collisions: Bullets vs Shapes & Tanks (swept!)
    for (let i = 0; i < bullets.length; i++) {
      const b = bullets[i];
      if (!b.alive) continue;
      const owner = tanks.find((tk) => tk.id === b.ownerId) || null;
      const midX = (b.prevX + b.x) * 0.5;
      const midY = (b.prevY + b.y) * 0.5;
      const span = Math.hypot(b.x - b.prevX, b.y - b.prevY) * 0.5;
      shapeGrid.forEachInRadius(midX, midY, b.r + span + 70, (s) => {
        if (!b.alive || !s.alive) return;
        if (segmentHitsCircle(b.prevX, b.prevY, b.x, b.y, s.x, s.y, b.r + s.def.radius)) {
          s.hp -= b.dmg; s.hitFlash = 1;
          const d = Math.max(1, Math.hypot(s.x - b.x, s.y - b.y));
          s.vx += ((s.x - b.x) / d) * 65; s.vy += ((s.y - b.y) / d) * 65;
          b.hp -= s.def.bodyDmg * 0.85;
          if (s.hp <= 0) {
            s.alive = false;
            spawnParticles(s.x, s.y, s.def.fill, s.def.kind === "alpha" ? 16 : 6);
            if (owner) {
              awardXp(owner, s.def.xp);
              if (owner.isPlayer) { audio.pop(); spawnFloat(s.x, s.y, "+" + s.def.xp, s.def.fill); }
            }
          } else if (owner && owner.isPlayer) {
            audio.hit();
          }
          if (b.hp <= 0) b.alive = false;
        }
      });
      if (!b.alive) continue;
      tankGrid.forEachInRadius(b.x, b.y, b.r + 60, (t) => {
        if (!b.alive || !t.alive || b.ownerId === t.id || (b.team !== 0 && b.team === t.team)) return;
        const rr = b.r + t.r;
        const dx = t.x - b.x;
        const dy = t.y - b.y;
        if (dx * dx + dy * dy < rr * rr) {
          t.hp -= b.dmg; t.hitFlash = 1; b.alive = false;
          if (t.hp <= 0) {
            handleTankKill(t, owner);
          } else if (owner && owner.isPlayer) {
            audio.hit();
          }
        }
      });
    }

    // Collisions: Traps vs Shapes & Tanks (swept!)
    for (let i = 0; i < traps.length; i++) {
      const tr = traps[i];
      if (!tr.alive) continue;
      const owner = tanks.find((tk) => tk.id === tr.ownerId) || null;
      const midX = (tr.prevX + tr.x) * 0.5;
      const midY = (tr.prevY + tr.y) * 0.5;
      const span = Math.hypot(tr.x - tr.prevX, tr.y - tr.prevY) * 0.5;
      shapeGrid.forEachInRadius(midX, midY, tr.r + span + 70, (s) => {
        if (!tr.alive || !s.alive) return;
        const rr = tr.r + s.def.radius;
        if (segmentHitsCircle(tr.prevX, tr.prevY, tr.x, tr.y, s.x, s.y, rr)) {
          const dx = s.x - tr.x;
          const dy = s.y - tr.y;
          const d = Math.max(1, Math.hypot(dx, dy));
          const nx = dx / d; const ny = dy / d;
          if (d < rr) {
            const ov = rr - d;
            s.x += nx * ov * 0.65; s.y += ny * ov * 0.65;
            tr.x -= nx * ov * 0.35; tr.y -= ny * ov * 0.35;
          }
          const fast = (tr.vx * tr.vx + tr.vy * tr.vy) > 45 * 45;
          s.hp -= fast ? tr.dmg * 0.9 : tr.dmg * dt * 12;
          s.vx += nx * (fast ? 110 : 40 * dt * 10);
          s.vy += ny * (fast ? 110 : 40 * dt * 10);
          tr.hp -= fast ? s.def.bodyDmg * 0.65 : s.def.bodyDmg * dt * 6;
          if (fast) { tr.vx *= 0.6; tr.vy *= 0.6; }
          s.hitFlash = 1;
          if (s.hp <= 0) {
            s.alive = false;
            spawnParticles(s.x, s.y, s.def.fill, 6);
            if (owner) awardXp(owner, s.def.xp);
          }
          if (tr.hp <= 0) tr.alive = false;
        }
      });
      if (!tr.alive) continue;
      tankGrid.forEachInRadius(tr.x, tr.y, tr.r + 60, (t) => {
        if (!tr.alive || !t.alive || tr.ownerId === t.id || (tr.team !== 0 && tr.team === t.team)) return;
        const rr = tr.r + t.r;
        const dx = t.x - tr.x;
        const dy = t.y - tr.y;
        if (dx * dx + dy * dy < rr * rr) {
          t.hp -= tr.dmg * dt * 10; t.hitFlash = 1;
          tr.hp -= (8 + t.stats[2] * 3) * dt * 7;
          if (t.hp <= 0) {
            handleTankKill(t, owner);
          }
          if (tr.hp <= 0) tr.alive = false;
        }
      });
    }

    // Effects update
    for (let i = 0; i < particles.length; i++) {
      const p = particles[i];
      p.x += p.vx * dt; p.y += p.vy * dt; p.life -= dt;
      if (p.life <= 0) p.alive = false;
    }
    for (let i = 0; i < floatTexts.length; i++) {
      const f = floatTexts[i];
      f.y -= 34 * dt; f.life -= dt;
      if (f.life <= 0) f.alive = false;
    }
    for (let i = 0; i < shocks.length; i++) {
      const s = shocks[i];
      s.life -= dt;
      if (s.life <= 0) s.alive = false;
    }

    compactAndRecycle(bullets, bulletPool, (x) => x.alive);
    compactAndRecycle(traps, trapPool, (x) => x.alive);
    compactAndRecycle(shapes, shapePool, (x) => x.alive);
    compactAndRecycle(tanks, tankPool, (x) => x.alive || x.isPlayer);
    compactAndRecycle(particles, particlePool, (x) => x.alive);
    compactAndRecycle(floatTexts, floatTextPool, (x) => x.alive);
    compactAndRecycle(shocks, shockPool, (x) => x.alive);

    // Replenish shapes & bots
    if (shapes.length < 62) {
      const roll = Math.random();
      spawnShape(roll < 0.56 ? SHAPE_DEFS[0] : roll < 0.84 ? SHAPE_DEFS[1] : SHAPE_DEFS[2]);
    }
    const aliveBots = tanks.filter((t) => !t.isPlayer && !t.isBoss).length;
    if (aliveBots < (mode === "sandbox" ? 3 : 6)) {
      spawnTank(false, "Bot " + (Math.floor(Math.random() * 90) + 10), mode === "teams" ? 2 : 0, "trapper", false);
    }

    const p = getPlayer();
    if (p) {
      const camLerp = 1 - Math.exp(-9 * dt);
      camX += (p.x - camX) * camLerp;
      camY += (p.y - camY) * camLerp;
    }

    hudTimer -= dt;
    if (hudTimer <= 0) {
      hudTimer = 0.1;
      syncHud();
    }
  }

  function onPlayerDeath(p) {
    phase = "dead";
    el.deadSummary.textContent = "Level " + p.level + " • Score: " + Math.floor(p.xp);
    el.deadOverlay.classList.remove("hidden");
    el.hud.classList.add("hidden");
  }

  function render() {
    const theme = THEMES[el.themeSelect.value] || THEMES.classic;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.fillStyle = theme.outer;
    ctx.fillRect(0, 0, viewW, viewH);

    const visW = viewW / camZoom;
    const visH = viewH / camZoom;
    const left = camX - visW * 0.5;
    const top = camY - visH * 0.5;
    ctx.save();
    ctx.scale(camZoom, camZoom);
    ctx.translate(-left, -top);

    ctx.fillStyle = theme.bg;
    ctx.fillRect(0, 0, WORLD_W, WORLD_H);

    // Arena grid (half-pixel aligned to prevent shimmering during smooth movement)
    ctx.strokeStyle = theme.grid;
    ctx.lineWidth = 1;
    const step = 44;
    const gx0 = Math.max(0, Math.floor(left / step) * step);
    const gx1 = Math.min(WORLD_W, left + visW + step);
    const gy0 = Math.max(0, Math.floor(top / step) * step);
    const gy1 = Math.min(WORLD_H, top + visH + step);
    ctx.beginPath();
    for (let x = gx0; x <= gx1; x += step) {
      const ax = Math.floor(x) + 0.5;
      ctx.moveTo(ax, gy0); ctx.lineTo(ax, gy1);
    }
    for (let y = gy0; y <= gy1; y += step) {
      const ay = Math.floor(y) + 0.5;
      ctx.moveTo(gx0, ay); ctx.lineTo(gx1, ay);
    }
    ctx.stroke();

    ctx.strokeStyle = theme.border;
    ctx.lineWidth = 6;
    ctx.strokeRect(0, 0, WORLD_W, WORLD_H);

    // Viewport-culled shapes
    for (let i = 0; i < shapes.length; i++) {
      const s = shapes[i];
      if (s.x < left - 90 || s.x > left + visW + 90 || s.y < top - 90 || s.y > top + visH + 90) continue;
      ctx.save();
      ctx.translate(s.x, s.y);
      ctx.rotate(s.angle);
      ctx.beginPath();
      for (let k = 0; k < s.def.sides; k++) {
        const a = (k / s.def.sides) * Math.PI * 2;
        const px = Math.cos(a) * s.def.radius;
        const py = Math.sin(a) * s.def.radius;
        if (k === 0) ctx.moveTo(px, py); else ctx.lineTo(px, py);
      }
      ctx.closePath();
      ctx.fillStyle = s.hitFlash > 0.25 ? "#ffffff" : s.def.fill;
      ctx.strokeStyle = s.def.stroke;
      ctx.lineWidth = 3;
      ctx.fill();
      ctx.stroke();
      ctx.restore();
    }

    // Traps
    for (let i = 0; i < traps.length; i++) {
      const tr = traps[i];
      if (tr.x < left - 40 || tr.x > left + visW + 40 || tr.y < top - 40 || tr.y > top + visH + 40) continue;
      ctx.save();
      ctx.translate(tr.x, tr.y);
      ctx.rotate(tr.angle);
      ctx.beginPath();
      for (let k = 0; k < 6; k++) {
        const a = (k / 6) * Math.PI * 2;
        const rad = k % 2 === 0 ? tr.r : tr.r * 0.52;
        const px = Math.cos(a) * rad;
        const py = Math.sin(a) * rad;
        if (k === 0) ctx.moveTo(px, py); else ctx.lineTo(px, py);
      }
      ctx.closePath();
      ctx.fillStyle = tr.fill; ctx.strokeStyle = tr.stroke; ctx.lineWidth = 2.5;
      ctx.fill(); ctx.stroke();
      ctx.restore();
    }

    // Bullets
    for (let i = 0; i < bullets.length; i++) {
      const b = bullets[i];
      if (b.x < left - 30 || b.x > left + viewW + 30 || b.y < top - 30 || b.y > top + viewH + 30) continue;
      ctx.beginPath();
      ctx.arc(b.x, b.y, b.r, 0, Math.PI * 2);
      ctx.fillStyle = b.fill; ctx.strokeStyle = b.stroke; ctx.lineWidth = 2.2;
      ctx.fill(); ctx.stroke();
    }

    // Shockwaves
    for (let i = 0; i < shocks.length; i++) {
      const sh = shocks[i];
      const prog = 1 - sh.life / sh.maxLife;
      ctx.beginPath();
      ctx.arc(sh.x, sh.y, sh.maxR * prog, 0, Math.PI * 2);
      ctx.strokeStyle = sh.color;
      ctx.globalAlpha = Math.max(0, 1 - prog);
      ctx.lineWidth = 3;
      ctx.stroke();
      ctx.globalAlpha = 1;
    }

    // Tanks
    for (let i = 0; i < tanks.length; i++) {
      const t = tanks[i];
      if (!t.alive || t.x < left - 100 || t.x > left + viewW + 100 || t.y < top - 100 || t.y > top + viewH + 100) continue;
      const spec = TANKS[t.tankId] || TANKS.tank;
      ctx.save();
      ctx.translate(t.x, t.y);
      ctx.rotate(t.angle);
      ctx.fillStyle = "#999999";
      ctx.strokeStyle = "#555555";
      ctx.lineWidth = 2.5;
      for (let bi = 0; bi < spec.barrels.length; bi++) {
        const br = spec.barrels[bi];
        ctx.save();
        ctx.rotate(br.a);
        const bw = t.r * br.w;
        const bl = t.r * br.l;
        const oy = (br.ox || 0) * t.r;
        ctx.fillRect(0, oy - bw * 0.5, bl, bw);
        ctx.strokeRect(0, oy - bw * 0.5, bl, bw);
        ctx.restore();
      }
      ctx.beginPath();
      ctx.arc(0, 0, t.r, 0, Math.PI * 2);
      ctx.fillStyle = t.hitFlash > 0.25 ? "#ffffff" : t.fill;
      ctx.strokeStyle = t.stroke;
      ctx.lineWidth = 3;
      ctx.fill();
      ctx.stroke();
      ctx.restore();

      // Label + HP bar
      ctx.font = "bold 12px system-ui, sans-serif";
      ctx.textAlign = "center";
      ctx.fillStyle = "#111";
      ctx.fillText(t.name, t.x, t.y - t.r - 12);
      ctx.fillStyle = "#fff";
      ctx.fillText(t.name, t.x, t.y - t.r - 13);
      if (t.hp < t.maxHp) {
        const bw = t.r * 1.9;
        ctx.fillStyle = "#222";
        ctx.fillRect(t.x - bw * 0.5, t.y + t.r + 7, bw, 5);
        ctx.fillStyle = "#43ff91";
        ctx.fillRect(t.x - bw * 0.5, t.y + t.r + 7, bw * Math.max(0, t.hp / t.maxHp), 5);
      }
    }

    // Particles & floating texts
    for (let i = 0; i < particles.length; i++) {
      const p = particles[i];
      ctx.globalAlpha = Math.max(0, p.life / p.maxLife);
      ctx.fillStyle = p.color;
      ctx.beginPath();
      ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
      ctx.fill();
      ctx.globalAlpha = 1;
    }
    ctx.font = "bold 15px system-ui, sans-serif";
    ctx.textAlign = "center";
    for (let i = 0; i < floatTexts.length; i++) {
      const f = floatTexts[i];
      ctx.globalAlpha = Math.max(0, f.life / f.maxLife);
      ctx.fillStyle = f.color;
      ctx.fillText(f.text, f.x, f.y);
      ctx.globalAlpha = 1;
    }

    ctx.restore();

    // Authentic diep.io #1 Leader Arrow in screen space (all match modes)
    if (phase === "playing" || phase === "paused") {
      let leader = null;
      let bestXp = -1;
      for (let i = 0; i < tanks.length; i++) {
        const t = tanks[i];
        if (!t.alive) continue;
        if (leader === null || t.xp > bestXp) {
          leader = t;
          bestXp = t.xp;
        }
      }
      if (leader && !leader.isPlayer) {
        const halfW = viewW * 0.5;
        const halfH = viewH * 0.5;
        const dx = leader.x - camX;
        const dy = leader.y - camY;
        const sx = halfW + dx * camZoom;
        const sy = halfH + dy * camZoom;
        const pad = 40;
        if (sx < pad || sx > viewW - pad || sy < pad || sy > viewH - pad) {
          const dist = Math.hypot(dx, dy);
          if (dist > 1) {
            const nx = dx / dist;
            const ny = dy / dist;
            const px = -ny;
            const py = nx;
            const orbitRx = Math.max(64, halfW * 0.72);
            const orbitRy = Math.max(56, halfH * 0.66);
            const cx = halfW + nx * orbitRx;
            const cy = halfH + ny * orbitRy;
            const arrowLen = Math.max(18, Math.min(34, Math.min(viewW, viewH) * 0.048));
            const arrowHalfBase = arrowLen * 0.68;
            const backLen = arrowLen * 0.42;

            ctx.beginPath();
            ctx.moveTo(cx + nx * arrowLen, cy + ny * arrowLen);
            ctx.lineTo(cx - nx * backLen + px * arrowHalfBase, cy - ny * backLen + py * arrowHalfBase);
            ctx.lineTo(cx - nx * backLen - px * arrowHalfBase, cy - ny * backLen - py * arrowHalfBase);
            ctx.closePath();
            ctx.fillStyle = "rgba(62, 62, 62, 0.45)";
            ctx.strokeStyle = "rgba(26, 26, 26, 0.62)";
            ctx.lineWidth = 3;
            ctx.fill();
            ctx.stroke();

            ctx.beginPath();
            ctx.arc(cx + nx * (arrowLen * 0.10), cy + ny * (arrowLen * 0.10), arrowLen * 0.19, 0, Math.PI * 2);
            ctx.fillStyle = leader.team ? leader.fill : "#ffe066";
            ctx.globalAlpha = 0.7;
            ctx.fill();
            ctx.globalAlpha = 1;
          }
        }
      }
    }
  }

  function syncHud() {
    const p = getPlayer();
    if (!p) return;
    const spec = TANKS[p.tankId] || TANKS.tank;
    el.score.textContent = "Score: " + Math.floor(p.xp) + " • Lv " + p.level;
    el.meta.textContent = "FPS: " + Math.round(fpsSmooth) + " • " + spec.name;
    const hpPct = Math.max(0, Math.min(100, (p.hp / p.maxHp) * 100));
    el.hpFill.style.width = hpPct + "%";
    el.hpLabel.textContent = "HP " + Math.round(hpPct) + "%";
    const need = xpForLevel(p.level);
    const prev = p.level > 1 ? xpForLevel(p.level - 1) : 0;
    const xpPct = Math.max(0, Math.min(100, ((p.xp - prev) / Math.max(1, need - prev)) * 100));
    el.xpFill.style.width = xpPct + "%";
    el.xpLabel.textContent = "LV " + p.level + " " + spec.name;

    const ranked = tanks.filter((t) => t.alive).sort((a, b) => b.xp - a.xp);
    const playerIdx = ranked.findIndex((t) => t.isPlayer);
    const displayRows = [];
    const topSix = ranked.slice(0, 6);
    for (let i = 0; i < topSix.length; i++) {
      displayRows.push({ tank: topSix[i], rank: i + 1, pinned: false });
    }
    if (playerIdx >= 6) {
      displayRows.push({ tank: ranked[playerIdx], rank: playerIdx + 1, pinned: true });
    } else if (playerIdx >= 0 && ranked.length > 6) {
      displayRows.push({ tank: ranked[6], rank: 7, pinned: false });
    } else if (playerIdx < 0) {
      displayRows.push({ tank: p, rank: ranked.length + 1, pinned: true });
    }
    const maxScore = Math.max(100, ranked[0] ? ranked[0].xp : 0, p.xp || 0);
    const lbSig = displayRows
      .map(({ tank: t, rank, pinned }) => `${rank}:${pinned ? 1 : 0}:${t.isPlayer ? 1 : 0}:${String(t.name || "Player")}:${Math.floor(t.xp)}`)
      .join("|");
    if (el.lb.dataset.sig !== lbSig) {
      el.lb.dataset.sig = lbSig;
      const frag = document.createDocumentFragment();
      for (const { tank: t, rank, pinned } of displayRows) {
        const row = document.createElement("div");
        row.className = "lb-row" + (t.isPlayer ? " lb-you" : "") + (pinned ? " lb-pinned" : "");

        const rankEl = document.createElement("span");
        rankEl.className = "lb-rank";
        rankEl.textContent = "#" + rank;

        const barEl = document.createElement("div");
        barEl.className = "lb-bar";

        const fillEl = document.createElement("div");
        fillEl.className = "lb-bar-fill";
        const pct = Math.max(8, Math.min(100, ((t.xp || 0) / maxScore) * 100));
        fillEl.style.width = pct.toFixed(1) + "%";

        const textEl = document.createElement("div");
        textEl.className = "lb-bar-text";

        const nameEl = document.createElement("span");
        nameEl.className = "lb-name";
        nameEl.textContent = String(t.name || "Player").slice(0, 20);

        const scoreEl = document.createElement("span");
        scoreEl.className = "lb-score";
        scoreEl.textContent = String(Math.floor(t.xp));

        textEl.appendChild(nameEl);
        textEl.appendChild(scoreEl);
        barEl.appendChild(fillEl);
        barEl.appendChild(textEl);
        row.appendChild(rankEl);
        row.appendChild(barEl);
        frag.appendChild(row);
      }
      el.lb.replaceChildren(frag);
    }
  }

  function rebuildStatButtons() {
    const p = getPlayer();
    if (!p || p.points <= 0) {
      el.stats.replaceChildren();
      return;
    }
    const frag = document.createDocumentFragment();
    STATS.forEach((st, idx) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "stat-btn";

      const labelSpan = document.createElement("span");
      labelSpan.textContent = `${idx + 1}. ${st.label}`;

      const pipsSpan = document.createElement("span");
      pipsSpan.className = "stat-pips";
      for (let i = 0; i < 7; i++) {
        const pip = document.createElement("span");
        pip.className = "stat-pip" + (i < p.stats[idx] ? " on" : "");
        pipsSpan.appendChild(pip);
      }

      btn.appendChild(labelSpan);
      btn.appendChild(pipsSpan);
      btn.addEventListener("click", () => upgradeStatOnce(idx));
      frag.appendChild(btn);
    });
    el.stats.replaceChildren(frag);
  }

  function rebuildUpgradeButtons() {
    const p = getPlayer();
    if (!p) { el.upgrades.replaceChildren(); return; }
    const spec = TANKS[p.tankId] || TANKS.tank;
    const list = mode === "sandbox"
      ? Object.keys(TANKS).filter((id) => id !== p.tankId).slice(0, 6)
      : (spec.next || []).filter((id) => p.level >= TANKS[id].tier);
    el.upgrades.replaceChildren();
    for (const id of list) {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "upgrade-chip";
      btn.textContent = TANKS[id].name + " (Lv " + TANKS[id].tier + ")";
      btn.addEventListener("click", () => evolvePlayer(id));
      el.upgrades.appendChild(btn);
    }
  }

  function updateMuteLabels() {
    const txt = audio.muted ? "Sound: OFF" : "Sound: ON";
    el.btnMute.textContent = audio.muted ? "Muted" : "Sound";
    el.btnTitleMute.textContent = txt;
  }

  function updateInputBadge() {
    const detected = detectDeviceMode();
    const active = getActiveControlMode();
    el.inputBadge.textContent = "Input: " + modeDisplayName(active) + (save.autoDetect ? " (AUTO ON)" : " (LOCKED)");
    if (el.touch) {
      el.touch.classList.toggle("hidden", phase !== "playing" || active !== "mobile");
    }
    if (el.ctrlActiveLabel) {
      el.ctrlActiveLabel.textContent = "ACTIVE: " + modeDisplayName(active).toUpperCase();
    }
    if (el.ctrlDetectedLabel) {
      el.ctrlDetectedLabel.textContent = "Auto-detected: " + modeDisplayName(detected);
    }
    if (el.btnCtrlAuto) {
      el.btnCtrlAuto.textContent = save.autoDetect ? "AUTO ON" : "AUTO";
      el.btnCtrlAuto.classList.toggle("active", save.autoDetect);
      el.btnCtrlAuto.setAttribute("aria-pressed", save.autoDetect ? "true" : "false");
    }
    document.querySelectorAll("[data-ctrl-mode]").forEach((btn) => {
      const m = btn.dataset.ctrlMode;
      btn.classList.toggle("selected", m === active);
      btn.setAttribute("aria-pressed", m === active ? "true" : "false");
    });
  }

  function renderKeybindPanel() {
    if (!el.keybindList) return;
    el.keybindList.textContent = "";
    const counts = Object.create(null);
    for (let i = 0; i < KEYBIND_DEFS.length; i++) {
      const c = save.keybinds[KEYBIND_DEFS[i].id];
      counts[c] = (counts[c] || 0) + 1;
    }
    let hasDup = false;
    for (let i = 0; i < KEYBIND_DEFS.length; i++) {
      const def = KEYBIND_DEFS[i];
      const code = save.keybinds[def.id];
      if (counts[code] > 1) hasDup = true;
      const row = document.createElement("div");
      row.className = "keybind-row";
      const lbl = document.createElement("span");
      lbl.className = "keybind-label";
      lbl.textContent = def.label + (def.secondary ? " (" + formatBindCode(def.secondary) + ")" : "");
      const btn = document.createElement("button");
      btn.type = "button";
      const isListen = listeningBindId === def.id;
      btn.className = isListen ? "keybind-badge listening" : "keybind-badge";
      btn.textContent = isListen ? "Press any key..." : formatBindCode(code);
      btn.addEventListener("click", () => {
        listeningBindId = isListen ? null : def.id;
        el.keybindListenBanner.classList.toggle("hidden", !listeningBindId);
        renderKeybindPanel();
      });
      row.appendChild(lbl);
      row.appendChild(btn);
      el.keybindList.appendChild(row);
    }
    if (el.keybindDupWarn) {
      el.keybindDupWarn.classList.toggle("hidden", !hasDup);
      if (hasDup) {
        el.keybindDupWarn.textContent = "Note: Two or more actions share the same key/button binding.";
      }
    }
  }

  function openSettings() {
    listeningBindId = null;
    el.keybindListenBanner.classList.add("hidden");
    updateInputBadge();
    renderKeybindPanel();
    el.settingsOverlay.classList.remove("hidden");
  }

  function closeSettings() {
    listeningBindId = null;
    el.keybindListenBanner.classList.add("hidden");
    el.settingsOverlay.classList.add("hidden");
  }

  function toggleUpgradeTree() {
    const isHidden = el.treeOverlay.classList.contains("hidden");
    if (!isHidden) {
      el.treeOverlay.classList.add("hidden");
      return;
    }
    const p = getPlayer();
    el.treeGrid.textContent = "";
    const keysList = Object.keys(TANKS);
    for (let i = 0; i < keysList.length; i++) {
      const id = keysList[i];
      const spec = TANKS[id];
      const unlocked = mode === "sandbox" || (p && p.level >= spec.tier);
      const isCurrent = p && p.tankId === id;
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "tree-node" + (isCurrent ? " active" : unlocked ? "" : " locked");
      btn.textContent = spec.name + " • Lv " + spec.tier;
      btn.disabled = !unlocked || !p;
      btn.addEventListener("click", () => {
        if (unlocked && p) {
          evolvePlayer(id);
          el.treeOverlay.classList.add("hidden");
        }
      });
      el.treeGrid.appendChild(btn);
    }
    el.treeOverlay.classList.remove("hidden");
  }

  function togglePause() {
    if (phase === "playing") {
      phase = "paused";
      el.pauseOverlay.classList.remove("hidden");
    } else if (phase === "paused") {
      phase = "playing";
      el.pauseOverlay.classList.add("hidden");
    }
  }

  function returnToTitle() {
    releaseLiveVoiceSession();
    phase = "title";
    el.pauseOverlay.classList.add("hidden");
    el.deadOverlay.classList.add("hidden");
    el.hud.classList.add("hidden");
    el.titleOverlay.classList.remove("hidden");
  }

  function isGuideLogNearBottom() {
    if (!el.guideLog) return true;
    return el.guideLog.scrollHeight - el.guideLog.scrollTop - el.guideLog.clientHeight <= 64;
  }

  function scrollGuideLogToBottom(force) {
    if (!el.guideLog) return;
    if (force || isGuideLogNearBottom()) {
      el.guideLog.scrollTop = el.guideLog.scrollHeight;
    }
  }

  function appendGuideMsg(text, isUser) {
    const div = document.createElement("div");
    div.className = "msg " + (isUser ? "msg-user" : "msg-bot");
    div.textContent = text;
    el.guideLog.appendChild(div);
    scrollGuideLogToBottom(true);
  }

  function openGuide() {
    if (el.guideLog.children.length === 0) {
      const greeting = save.aiLang === "ta"
        ? "வணக்கம்! டேங்குகள், கட்டுப்பாடுகள் அல்லது விதிகள் பற்றி பேசவோ டைப் செய்யவோ முடியும்."
        : "Hi! Ask me about Poly Clash tanks, controls, settings, or plans—by text or hands-free Live Voice.";
      appendGuideMsg(greeting, false);
    }
    el.guideOverlay.classList.remove("hidden");
    requestAnimationFrame(() => scrollGuideLogToBottom(true));
  }

  function collapseGuide() {
    // Collapsing back to the floating pill NEVER stops Live Voice Mode or pauses the game
    el.guideOverlay.classList.add("hidden");
  }

  // ---------------------------------------------------------------------------
  // 5b. Hands-Free Live Voice Mode (Echo-Safe Loop, Tamil/English, Drag Pill)
  // ---------------------------------------------------------------------------
  const RESTART_DEBOUNCE_MS = 300;
  const SpeechRecCtor = window.SpeechRecognition || window.webkitSpeechRecognition || null;
  const synth = window.speechSynthesis || null;
  // Strict 4-state Finite State Machine: IDLE | LISTENING | THINKING | SPEAKING
  const VoiceState = Object.freeze({
    IDLE: "IDLE",
    LISTENING: "LISTENING",
    THINKING: "THINKING",
    SPEAKING: "SPEAKING"
  });
  const LISTENING_WATCHDOG_MS = 14_000;

  const aiVoice = {
    state: VoiceState.IDLE,
    rec: null,
    recActive: false,
    liveMode: false,
    audioUnlocked: false,
    permissionGranted: false,
    permissionDenied: false,
    ttsError: false,
    noSpeechHint: false,
    collapseOnStart: false,
    langFallbackUsed: false,
    hardErrorCount: 0,
    retryDelayMs: RESTART_DEBOUNCE_MS,
    restartTimer: 0,
    endpointTimer: 0,
    watchdogTimer: 0,
    ttsSafetyTimer: 0,
    ttsResumeTimer: 0,
    interimBuffer: "",
    finalBuffer: "",
    streamActive: false,
    pendingChunks: 0,
    speechSeq: 0,
    preloadedLang: "en",
    preloadedReply: null,
    voices: []
  };

  function loadSynthVoices() {
    if (!synth || typeof synth.getVoices !== "function") return;
    const list = synth.getVoices();
    if (list && list.length) aiVoice.voices = list;
  }
  if (synth) {
    loadSynthVoices();
    if ("onvoiceschanged" in synth) {
      synth.addEventListener("voiceschanged", loadSynthVoices);
    }
  }

  /**
   * Unlocks browser autoplay restrictions synchronously inside a user gesture
   * (mobile Chrome, Safari, and desktop browsers).
   */
  function unlockSpeechAudio() {
    if (!synth) return;
    try {
      if (typeof synth.resume === "function") synth.resume();
      if (!aiVoice.audioUnlocked) {
        const primer = new SpeechSynthesisUtterance("");
        primer.volume = 0;
        primer.rate = 1.0;
        synth.speak(primer);
        aiVoice.audioUnlocked = true;
      }
      loadSynthVoices();
      aiVoice.ttsError = false;
    } catch (_err) {
      // Ignore autoplay primer failures in restricted sandboxes
    }
  }

  /**
   * Picks exact language match -> language prefix match -> default system voice.
   * Never returns null when any voice exists so TTS never fails silently.
   */
  function pickVoice(langTag) {
    loadSynthVoices();
    const voices = aiVoice.voices;
    if (!voices.length) return null;
    const lower = String(langTag || "en-US").toLowerCase();
    const prefix = lower.slice(0, 2);
    return (
      voices.find((v) => (v.lang || "").toLowerCase() === lower) ||
      voices.find((v) => (v.lang || "").toLowerCase().startsWith(prefix)) ||
      voices.find((v) => v.default) ||
      voices[0] ||
      null
    );
  }

  function clearRestartTimer() {
    if (aiVoice.restartTimer) {
      clearTimeout(aiVoice.restartTimer);
      aiVoice.restartTimer = 0;
    }
  }

  function clearEndpointTimer() {
    if (aiVoice.endpointTimer) {
      clearTimeout(aiVoice.endpointTimer);
      aiVoice.endpointTimer = 0;
    }
  }

  function clearWatchdogTimer() {
    if (aiVoice.watchdogTimer) {
      clearTimeout(aiVoice.watchdogTimer);
      aiVoice.watchdogTimer = 0;
    }
  }

  function clearTtsSafetyTimer() {
    if (aiVoice.ttsSafetyTimer) {
      clearTimeout(aiVoice.ttsSafetyTimer);
      aiVoice.ttsSafetyTimer = 0;
    }
    if (aiVoice.ttsResumeTimer) {
      clearInterval(aiVoice.ttsResumeTimer);
      aiVoice.ttsResumeTimer = 0;
    }
  }

  function setVoiceState(nextState) {
    if (aiVoice.state === nextState) {
      updateAiVoiceUi();
      return;
    }
    if (nextState !== VoiceState.LISTENING) {
      clearEndpointTimer();
      clearWatchdogTimer();
    }
    if (nextState !== VoiceState.SPEAKING) {
      clearTtsSafetyTimer();
    }
    aiVoice.state = nextState;
    updateAiVoiceUi();
  }

  function updateAiVoiceUi() {
    const st = aiVoice.state;
    const listening = st === VoiceState.LISTENING;
    const thinking = st === VoiceState.THINKING;
    const speaking = st === VoiceState.SPEAKING;
    const muted = Boolean(save.aiMuted);
    const hearing = listening && aiVoice.interimBuffer.length > 0;

    const hasErr = Boolean(aiVoice.permissionDenied || aiVoice.ttsError);
    el.aiPill.classList.toggle("is-listening", listening);
    el.aiPill.classList.toggle("is-speaking", speaking);
    el.aiPill.classList.toggle("is-thinking", thinking);
    el.aiPill.classList.toggle("is-muted", muted && st === VoiceState.IDLE);
    el.aiPill.classList.toggle("is-error", hasErr && st === VoiceState.IDLE);

    if (el.btnGuideMute) {
      el.btnGuideMute.setAttribute("aria-pressed", String(muted));
      el.btnGuideMute.textContent = muted ? "🔇" : "🔊";
      el.btnGuideMute.title = muted ? "Unmute AI Voice" : "Mute AI Voice";
    }

    el.btnGuideLive.classList.toggle("active", aiVoice.liveMode);
    el.btnGuideLive.setAttribute("aria-pressed", String(aiVoice.liveMode));
    el.btnGuideLive.textContent = aiVoice.liveMode ? "Stop Live Voice" : "Start Live Voice";

    if (el.guideLangSelect && el.guideLangSelect.value !== save.aiLang) {
      el.guideLangSelect.value = save.aiLang;
    }
    document.querySelectorAll("[data-lang]").forEach((chip) => {
      chip.classList.toggle("active", chip.dataset.lang === save.aiLang);
    });

    el.guideVoiceStatus.classList.toggle("is-hearing", hearing);
    if (speaking) {
      el.guideVoiceStatus.textContent = "Speaking reply… mic paused cleanly.";
    } else if (thinking) {
      el.guideVoiceStatus.textContent = "Thinking… streaming reply fast.";
    } else if (hearing) {
      el.guideVoiceStatus.textContent = "Hearing: \"" + aiVoice.interimBuffer + "\"";
    } else if (listening) {
      el.guideVoiceStatus.textContent = "Listening hands-free (" + resolveSpeechLangTag() + ") • Play while talking.";
    } else if (muted) {
      el.guideVoiceStatus.textContent = "AI voice muted • Live mode ready anytime.";
    } else {
      el.guideVoiceStatus.textContent = "Live voice off • Play while talking anytime.";
    }
    refreshWebVoiceReadiness();
  }

  function refreshWebVoiceReadiness() {
    if (!el.guideReadyPill) return;
    el.guideReadyPill.classList.remove("ok", "err");
    if (!window.isSecureContext && location.hostname !== "localhost" && location.hostname !== "127.0.0.1") {
      el.guideReadyPill.textContent = "HTTPS Required";
      el.guideReadyPill.classList.add("err");
      return;
    }
    if (!SpeechRecCtor) {
      el.guideReadyPill.textContent = "Use Chrome/Edge";
      el.guideReadyPill.classList.add("err");
      return;
    }
    if (!synth) {
      el.guideReadyPill.textContent = "Speaker Error";
      el.guideReadyPill.classList.add("err");
      return;
    }
    if (aiVoice.permissionDenied) {
      el.guideReadyPill.textContent = "Mic Blocked";
      el.guideReadyPill.classList.add("err");
      return;
    }
    if (aiVoice.ttsError) {
      el.guideReadyPill.textContent = "Speaker Error";
      el.guideReadyPill.classList.add("err");
      return;
    }
    if (aiVoice.state === VoiceState.SPEAKING) {
      el.guideReadyPill.textContent = "Speaking";
      el.guideReadyPill.classList.add("ok");
      return;
    }
    if (aiVoice.state === VoiceState.THINKING) {
      el.guideReadyPill.textContent = "Thinking";
      el.guideReadyPill.classList.add("ok");
      return;
    }
    if (aiVoice.noSpeechHint && aiVoice.state === VoiceState.LISTENING) {
      el.guideReadyPill.textContent = "No Speech";
      return;
    }
    if (aiVoice.permissionGranted && aiVoice.state === VoiceState.LISTENING) {
      el.guideReadyPill.textContent = "Listening";
      el.guideReadyPill.classList.add("ok");
      return;
    }
    if (aiVoice.permissionGranted) {
      el.guideReadyPill.textContent = "Ready";
      el.guideReadyPill.classList.add("ok");
      return;
    }
    el.guideReadyPill.textContent = "Ready";
  }

  function showPermissionAlert(msg) {
    if (msg) {
      el.guidePermAlert.textContent = msg;
      el.guidePermAlert.classList.remove("hidden");
    } else {
      el.guidePermAlert.textContent = "";
      el.guidePermAlert.classList.add("hidden");
    }
  }

  /**
   * Arms a safety watchdog while LISTENING so a silent or stalled recognizer
   * never freezes the UI indefinitely.
   */
  function armListeningWatchdog() {
    clearWatchdogTimer();
    if (!aiVoice.liveMode || aiVoice.state !== VoiceState.LISTENING) return;
    aiVoice.watchdogTimer = setTimeout(() => {
      aiVoice.watchdogTimer = 0;
      if (!aiVoice.liveMode || aiVoice.state !== VoiceState.LISTENING) return;
      if (aiVoice.finalBuffer || aiVoice.interimBuffer) {
        finalizeSpokenTurn();
      } else {
        stopRecognitionInstance(true);
        scheduleRestartRecognition(RESTART_DEBOUNCE_MS);
      }
    }, LISTENING_WATCHDOG_MS);
  }

  function scheduleRestartRecognition(delayMs) {
    clearRestartTimer();
    if (!aiVoice.liveMode || aiVoice.permissionDenied || aiVoice.state !== VoiceState.LISTENING) return;
    aiVoice.restartTimer = setTimeout(() => {
      aiVoice.restartTimer = 0;
      if (aiVoice.liveMode && !aiVoice.permissionDenied && aiVoice.state === VoiceState.LISTENING) {
        startListening();
      }
    }, Math.max(RESTART_DEBOUNCE_MS, delayMs || RESTART_DEBOUNCE_MS));
  }

  /**
   * Silently preloads language detection & grounded context while the player is still speaking.
   * Never interrupts or speaks until the silence endpoint timer or isFinal completes the turn.
   */
  function preloadAiContext(interimText) {
    const clean = (interimText || "").trim();
    if (!clean) return;
    const lang = detectLanguage(clean);
    aiVoice.preloadedLang = lang;
    aiVoice.preloadedReply = answerGuideQuestion(clean, lang);
    loadSynthVoices();
  }

  function stopRecognitionInstance(useStop) {
    clearRestartTimer();
    clearEndpointTimer();
    clearWatchdogTimer();
    if (aiVoice.rec) {
      try {
        if (useStop) aiVoice.rec.stop();
        else aiVoice.rec.abort();
      } catch (_err) { /* ignore already-stopped */ }
    }
    aiVoice.recActive = false;
  }

  function transitionToListening() {
    clearRestartTimer();
    clearEndpointTimer();
    clearTtsSafetyTimer();
    aiVoice.streamActive = false;
    aiVoice.pendingChunks = 0;
    aiVoice.finalBuffer = "";
    aiVoice.interimBuffer = "";
    if (!aiVoice.liveMode || aiVoice.permissionDenied) {
      setVoiceState(VoiceState.IDLE);
      return;
    }
    setVoiceState(VoiceState.LISTENING);
    scheduleRestartRecognition(RESTART_DEBOUNCE_MS);
  }

  function finalizeSpokenTurn() {
    clearEndpointTimer();
    clearWatchdogTimer();
    if (aiVoice.state !== VoiceState.LISTENING) return;
    const combined = (aiVoice.finalBuffer || aiVoice.interimBuffer || "").trim();
    aiVoice.finalBuffer = "";
    aiVoice.interimBuffer = "";
    if (!combined) {
      armListeningWatchdog();
      return;
    }
    // Pause recognition strictly BEFORE entering THINKING so TTS never echoes
    stopRecognitionInstance(false);
    setVoiceState(VoiceState.THINKING);
    handleGuideExchange(combined, true);
  }

  function ensureSpeechRecognizer() {
    if (aiVoice.rec) return aiVoice.rec;
    if (!SpeechRecCtor) return null;
    const rec = new SpeechRecCtor();
    rec.continuous = true;
    rec.interimResults = true;
    rec.maxAlternatives = 1;

    rec.onstart = () => {
      aiVoice.recActive = true;
      aiVoice.permissionGranted = true;
      aiVoice.permissionDenied = false;
      aiVoice.noSpeechHint = false;
      aiVoice.hardErrorCount = 0;
      aiVoice.retryDelayMs = RESTART_DEBOUNCE_MS;
      showPermissionAlert("");
      if (aiVoice.state === VoiceState.LISTENING) {
        armListeningWatchdog();
        if (aiVoice.collapseOnStart) {
          aiVoice.collapseOnStart = false;
          collapseGuide();
        }
        updateAiVoiceUi();
      } else {
        stopRecognitionInstance(false);
      }
    };

    rec.onresult = (event) => {
      if (!event || !event.results || aiVoice.state !== VoiceState.LISTENING) return;
      aiVoice.retryDelayMs = RESTART_DEBOUNCE_MS;

      let liveFinal = "";
      let liveInterim = "";
      const startIdx = typeof event.resultIndex === "number" ? event.resultIndex : 0;
      for (let i = startIdx; i < event.results.length; i++) {
        const res = event.results[i];
        if (!res || !res[0]) continue;
        const piece = String(res[0].transcript || "").trim();
        if (!piece) continue;
        if (res.isFinal) {
          liveFinal = (liveFinal ? liveFinal + " " : "") + piece;
        } else {
          liveInterim = (liveInterim ? liveInterim + " " : "") + piece;
        }
      }

      if (liveFinal) {
        aiVoice.finalBuffer = (aiVoice.finalBuffer ? aiVoice.finalBuffer + " " : "") + liveFinal;
      }
      const combinedInterim = (aiVoice.finalBuffer + (liveInterim ? " " + liveInterim : "")).trim();
      if (!combinedInterim) return;

      aiVoice.interimBuffer = combinedInterim;
      aiVoice.noSpeechHint = false;
      preloadAiContext(combinedInterim);
      armListeningWatchdog();
      updateAiVoiceUi();

      // Reset 850ms silence endpointing timer (faster 380ms handoff if browser finalized the phrase)
      clearEndpointTimer();
      aiVoice.endpointTimer = setTimeout(finalizeSpokenTurn, liveFinal && !liveInterim ? 380 : 850);
    };

    rec.onerror = (event) => {
      const err = (event && event.error) || "";
      aiVoice.recActive = false;
      clearWatchdogTimer();

      if (err === "not-allowed" || err === "service-not-allowed") {
        aiVoice.permissionDenied = true;
        switchToTextChatFallback("Live voice isn't allowed in this preview/browser — run as an installed APK or in Chrome with mic enabled. Switched to text chat.");
        return;
      }

      if (err === "audio-capture") {
        switchToTextChatFallback("No active microphone found here — run as an installed APK or in Chrome. Switched to text chat.");
        return;
      }

      if (err === "language-not-supported" && !aiVoice.langFallbackUsed) {
        aiVoice.langFallbackUsed = true;
        rec.lang = "en-US";
        if (aiVoice.liveMode && aiVoice.state === VoiceState.LISTENING) {
          scheduleRestartRecognition(RESTART_DEBOUNCE_MS);
        }
        return;
      }

      // Silently recover from no-speech, aborted, or network errors ONLY while in LISTENING + Live Mode
      if (err === "no-speech" || err === "aborted" || err === "network") {
        aiVoice.noSpeechHint = err === "no-speech";
        if (err === "network") {
          aiVoice.hardErrorCount += 1;
          aiVoice.retryDelayMs = Math.min(1800, Math.round(aiVoice.retryDelayMs * 1.4));
          // Chrome's SpeechRecognition can wedge permanently after repeated network errors — recreate it
          if (aiVoice.hardErrorCount >= 2) {
            try { rec.abort(); } catch (_err) { /* ignore */ }
            aiVoice.rec = null;
          }
          if (aiVoice.hardErrorCount >= 5) {
            aiVoice.hardErrorCount = 0;
            switchToTextChatFallback("Live voice lost connection — switched to text chat so you can keep playing.");
            return;
          }
        }
        if (aiVoice.liveMode && aiVoice.state === VoiceState.LISTENING) {
          scheduleRestartRecognition(RESTART_DEBOUNCE_MS);
        }
        updateAiVoiceUi();
        return;
      }

      if (aiVoice.liveMode && aiVoice.state === VoiceState.LISTENING) {
        scheduleRestartRecognition(Math.max(RESTART_DEBOUNCE_MS, aiVoice.retryDelayMs));
      }
    };

    rec.onend = () => {
      aiVoice.recActive = false;
      clearWatchdogTimer();
      if (aiVoice.state === VoiceState.LISTENING && (aiVoice.finalBuffer || aiVoice.interimBuffer)) {
        finalizeSpokenTurn();
        return;
      }
      if (aiVoice.liveMode && aiVoice.state === VoiceState.LISTENING && !aiVoice.permissionDenied) {
        scheduleRestartRecognition(RESTART_DEBOUNCE_MS);
      } else {
        updateAiVoiceUi();
      }
    };

    aiVoice.rec = rec;
    return rec;
  }

  /**
   * Starts recognition strictly when Live Mode is ON and state is LISTENING (never double-starts).
   */
  function startListening() {
    if (!aiVoice.liveMode || aiVoice.permissionDenied) return;
    if (aiVoice.state === VoiceState.THINKING || aiVoice.state === VoiceState.SPEAKING) return;
    if (aiVoice.recActive) return;

    const rec = ensureSpeechRecognizer();
    if (!rec) return;
    aiVoice.finalBuffer = "";
    aiVoice.interimBuffer = "";
    setVoiceState(VoiceState.LISTENING);
    rec.lang = aiVoice.langFallbackUsed ? "en-US" : resolveSpeechLangTag();
    aiVoice.recActive = true;
    armListeningWatchdog();
    try {
      rec.start();
    } catch (_err) {
      // Never lock up on InvalidStateError — recreate if needed and retry in 300ms
      aiVoice.recActive = false;
      aiVoice.hardErrorCount += 1;
      if (aiVoice.hardErrorCount >= 2) {
        try { rec.abort(); } catch (_e) { /* ignore */ }
        aiVoice.rec = null;
      }
      if (aiVoice.liveMode && aiVoice.state === VoiceState.LISTENING) {
        scheduleRestartRecognition(RESTART_DEBOUNCE_MS);
      }
    }
  }

  function finishSpeakingCycle() {
    clearTtsSafetyTimer();
    aiVoice.pendingChunks = 0;
    aiVoice.streamActive = false;
    transitionToListening();
  }

  /**
   * Immediately plays a short spoken phrase chunk via speechSynthesis with guaranteed fallback.
   * Cancels stale queues before starting the first chunk, uses rate=1.05 & volume=1.0,
   * and returns cleanly to LISTENING 300ms after the last chunk completes (or fallback timeout fires).
   */
  function speakChunk(phrase, langTag, isFirst, isFinal) {
    const clean = String(phrase || "").replace(/[*_`#]+/g, "").trim();
    if (save.aiMuted || !synth) {
      if (isFinal) finishSpeakingCycle();
      return;
    }

    if (isFirst) {
      aiVoice.speechSeq += 1;
      aiVoice.pendingChunks = 0;
      aiVoice.streamActive = !isFinal;
      stopRecognitionInstance(false);
      setVoiceState(VoiceState.SPEAKING);
      try {
        synth.cancel();
        if (typeof synth.resume === "function") synth.resume();
      } catch (_err) { /* ignore */ }
    } else {
      aiVoice.streamActive = !isFinal;
    }

    if (!clean) {
      if (isFinal && aiVoice.pendingChunks <= 0) finishSpeakingCycle();
      return;
    }

    const seq = aiVoice.speechSeq;
    const utt = new SpeechSynthesisUtterance(clean);
    utt.lang = langTag || resolveSpeechLangTag(clean);
    const matched = pickVoice(utt.lang);
    if (matched) utt.voice = matched;
    utt.rate = 1.05;
    utt.pitch = 1.0;
    utt.volume = 1.0;

    let settled = false;
    const onDone = () => {
      if (settled || seq !== aiVoice.speechSeq) return;
      settled = true;
      aiVoice.pendingChunks = Math.max(0, aiVoice.pendingChunks - 1);
      if (aiVoice.pendingChunks === 0 && !aiVoice.streamActive) {
        finishSpeakingCycle();
      }
    };

    aiVoice.pendingChunks += 1;
    utt.onstart = () => {
      if (seq !== aiVoice.speechSeq) return;
      aiVoice.ttsError = false;
      setVoiceState(VoiceState.SPEAKING);
    };
    utt.onend = onDone;
    utt.onerror = (evt) => {
      const code = (evt && evt.error) || "";
      if (code && code !== "interrupted" && code !== "canceled") {
        aiVoice.ttsError = true;
      }
      onDone();
    };

    setVoiceState(VoiceState.SPEAKING);
    clearTtsSafetyTimer();
    const fallbackMs = Math.min(25_000, Math.max(4_000, (clean.length * 130) + ((aiVoice.pendingChunks - 1) * 3_500)));
    aiVoice.ttsSafetyTimer = setTimeout(() => {
      if (seq !== aiVoice.speechSeq) return;
      finishSpeakingCycle();
    }, fallbackMs);
    // Keep Chrome's synthesis engine awake during longer phrases
    aiVoice.ttsResumeTimer = setInterval(() => {
      if (seq !== aiVoice.speechSeq || aiVoice.state !== VoiceState.SPEAKING) {
        clearTtsSafetyTimer();
        return;
      }
      try {
        if (synth.paused && typeof synth.resume === "function") synth.resume();
      } catch (_err) { /* ignore */ }
    }, 5_000);

    try {
      synth.speak(utt);
      if (typeof synth.resume === "function") synth.resume();
    } catch (_err) {
      onDone();
    }
  }

  /**
   * Splits text into short natural spoken chunks (., ?, !, ।, or 6-10 words)
   * so audio playback starts immediately on the first complete phrase.
   */
  function extractReadyWebPhrase(bufferObj, isFirst) {
    const text = bufferObj.text;
    if (!text.trim()) return null;
    for (let i = 0; i < text.length; i++) {
      const c = text[i];
      if (c === "." || c === "?" || c === "!" || c === "\u0964" || c === "\n") {
        if (c === "." && i > 0 && i + 1 < text.length && /\d/.test(text[i - 1]) && /\d/.test(text[i + 1])) continue;
        if (i >= 8) {
          const out = text.slice(0, i + 1).trim();
          bufferObj.text = text.slice(i + 1);
          return out;
        }
      }
    }
    const wordCap = isFirst ? 8 : 12;
    const words = text.trim().split(/\s+/);
    if (words.length >= wordCap) {
      const cutPhrase = words.slice(0, wordCap).join(" ");
      const idx = text.indexOf(words[wordCap - 1]);
      if (idx >= 0) {
        const end = idx + words[wordCap - 1].length;
        bufferObj.text = text.slice(end);
        return cutPhrase;
      }
    }
    return null;
  }

  /**
   * Modular streaming reply engine:
   * - If window.POLY_CLASH_AI_STREAM_URL is provided, consumes live SSE chunks.
   * - Otherwise streams the grounded Poly Clash reply immediately by phrase chunk for <200ms start.
   */
  async function streamReply(promptText, lang, fullTextOverride, onDelta, onPhrase, onDone) {
    aiVoice.streamActive = true;
    const phraseBuf = { text: "" };
    let emitted = false;
    let accumulated = "";

    const feedDelta = (delta) => {
      if (!delta) return;
      accumulated += delta;
      phraseBuf.text += delta;
      onDelta(accumulated);
      let ready = extractReadyWebPhrase(phraseBuf, !emitted);
      while (ready) {
        onPhrase(ready, !emitted, false);
        emitted = true;
        ready = extractReadyWebPhrase(phraseBuf, false);
      }
    };

    const streamUrl = (!fullTextOverride && typeof window.POLY_CLASH_AI_STREAM_URL === "string")
      ? window.POLY_CLASH_AI_STREAM_URL
      : "";

    if (streamUrl) {
      try {
        const res = await fetch(streamUrl, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ prompt: promptText, lang })
        });
        if (res.ok && res.body) {
          const reader = res.body.getReader();
          const decoder = new TextDecoder();
          while (true) {
            const { value, done } = await reader.read();
            if (done) break;
            const rawChunk = decoder.decode(value, { stream: true });
            const lines = rawChunk.split(/\r?\n/);
            for (const line of lines) {
              const payload = line.startsWith("data:") ? line.slice(5).trim() : line.trim();
              if (!payload || payload === "[DONE]") continue;
              feedDelta(payload + " ");
            }
          }
          const tail = phraseBuf.text.trim();
          onPhrase(tail || (!emitted ? accumulated.trim() : ""), !emitted, true);
          onDone(accumulated.trim());
          return;
        }
      } catch (_err) {
        // Fall back smoothly to local grounded Poly Clash response
      }
    }

    const answer = (fullTextOverride || aiVoice.preloadedReply || answerGuideQuestion(promptText, lang)).trim();
    aiVoice.preloadedReply = null;
    const sentences = answer.match(/[^.?!\u0964]+[.?!\u0964]*/g) || [answer];
    for (let i = 0; i < sentences.length; i++) {
      feedDelta((i > 0 ? " " : "") + sentences[i].trim());
    }
    const tail = phraseBuf.text.trim();
    onPhrase(tail, !emitted, true);
    onDone(accumulated.trim());
  }

  // ---------------------------------------------------------------------------
  // 5c. Automatic Player Feedback & Tank Idea Capture + Owner-Only Inbox
  // ---------------------------------------------------------------------------
  const FEEDBACK_KEY = "poly_clash_feedback_v1";
  const OWNER_PIN_KEY = "poly_clash_owner_pin_v1";
  let inboxFilter = "ALL";
  let inboxUnlocked = false;

  const FB_TANK_RE = /\b(new\s+tank|add\s+(a\s+)?(new\s+)?tank|tank\s+idea|create\s+(a\s+)?tank|would\s+be\s+cool)\b/i;
  const FB_BUG_RE = /\b(bug|glitch|crash|freezing|lagging|stuck|broken|not\s+working|fix\s+(this|the|a)\s+(bug|glitch|issue)|passing\s+through)\b/i;
  const FB_BALANCE_RE = /\b(buff|nerf|too\s+strong|too\s+weak|overpowered|underpowered|balance|rework|suggestion|idea|feedback|improve|add\s+(a\s+)?(new\s+)?(mode|feature|map|boss|ability))\b/i;

  function loadFeedbackItems() {
    try {
      const parsed = JSON.parse(localStorage.getItem(FEEDBACK_KEY) || "[]");
      return Array.isArray(parsed) ? parsed : [];
    } catch (_err) {
      return [];
    }
  }

  function saveFeedbackItems(list) {
    try {
      localStorage.setItem(FEEDBACK_KEY, JSON.stringify(list.slice(0, 200)));
    } catch (_err) { /* ignore quota */ }
  }

  function feedbackCategoryLabel(code) {
    if (code === "NEW_TANK_IDEA") return "New Tank Idea";
    if (code === "BALANCE_GAMEPLAY") return "Balance/Gameplay";
    if (code === "BUG_REPORT") return "Bug Report";
    return "Other";
  }

  function tryCaptureFeedback(raw, lang) {
    const clean = (raw || "").trim();
    if (clean.length < 8) return null;
    const low = clean.toLowerCase();
    const isQ = /^(what|how|who|where|which)\b/.test(low);
    const hasSuggest = /\b(add|fix|buff|nerf|bug|idea|suggest|would be cool)\b/.test(low);
    if (isQ && !hasSuggest) return null;

    let category = null;
    if (FB_TANK_RE.test(clean) || /புதிய டேங்க்|டேங்க் சேர்|नया टैंक|टैंक जोड़ें/.test(clean)) category = "NEW_TANK_IDEA";
    else if (FB_BUG_RE.test(clean) || /பக்|பிழை|கிராஷ்|बग|क्रैश|लैग/.test(clean)) category = "BUG_REPORT";
    else if (FB_BALANCE_RE.test(clean) || /பரிந்துரை|யோசனை|सुझाव|बैलेंस|बफ|नर्फ/.test(clean)) category = "BALANCE_GAMEPLAY";
    if (!category) return null;

    const single = clean.replace(/\s+/g, " ");
    const clipped = single.length <= 104 ? single : single.slice(0, 101) + "...";
    const entry = {
      id: "fb_" + Date.now() + "_" + Math.floor(Math.random() * 9000 + 1000),
      timestamp: new Date().toISOString().replace("T", " ").slice(0, 16),
      playerName: (save.name || "Guest").trim().slice(0, 32) || "Guest",
      language: lang,
      category,
      rawMessage: clean.slice(0, 360),
      summary: feedbackCategoryLabel(category) + ": " + clipped,
      reviewed: false
    };
    const items = loadFeedbackItems();
    items.unshift(entry);
    saveFeedbackItems(items);

    let confirm = "Got it! I've sent your gameplay feedback directly to the developer.";
    if (category === "NEW_TANK_IDEA") {
      confirm = lang === "ta"
        ? "நன்றி! உங்கள் புதிய டேங்க் யோசனையை டெவலப்பருக்கு நேரடியாக அனுப்பிவிட்டேன்."
        : lang === "hi"
          ? "शुक्रिया! मैंने आपका नया टैंक आइडिया सीधे डेवलपर को भेज दिया है।"
          : "Got it! I've sent your tank idea directly to the developer.";
    } else if (category === "BUG_REPORT") {
      confirm = lang === "ta"
        ? "தகவலுக்கு நன்றி! இந்த பிழைப் புகாரை டெவலப்பருக்கு அனுப்பிவிட்டேன்."
        : lang === "hi"
          ? "बताने के लिए शुक्रिया! मैंने यह बग रिपोर्ट डेवलपर को भेज दी है।"
          : "Thanks for reporting! I've sent that bug report directly to the developer.";
    } else if (lang === "ta") {
      confirm = "நன்றி! உங்கள் கருத்தை டெவலப்பருக்கு நேரடியாக அனுப்பிவிட்டேன்.";
    } else if (lang === "hi") {
      confirm = "शुक्रिया! मैंने आपका सुझाव सीधे डेवलपर को भेज दिया है।";
    }
    return { entry, confirm };
  }

  function hexBytes(buf) {
    return Array.from(new Uint8Array(buf)).map((b) => b.toString(16).padStart(2, "0")).join("");
  }

  async function hashOwnerPin(pin, saltHex) {
    const data = new TextEncoder().encode(saltHex + ":" + pin.trim());
    if (window.crypto && window.crypto.subtle) {
      const digest = await window.crypto.subtle.digest("SHA-256", data);
      return hexBytes(digest);
    }
    // Minimal fallback hash if subtle crypto is unavailable in an insecure context
    let h = 2166136261;
    for (let i = 0; i < data.length; i++) {
      h ^= data[i];
      h = Math.imul(h, 16777619);
    }
    return (h >>> 0).toString(16);
  }

  function readPinRecord() {
    try {
      const rec = JSON.parse(localStorage.getItem(OWNER_PIN_KEY) || "null");
      return rec && rec.salt && rec.hash ? rec : null;
    } catch (_err) {
      return null;
    }
  }

  const inboxOverlay = document.getElementById("owner-inbox-overlay");
  const inboxLockView = document.getElementById("inbox-lock-view");
  const inboxMainView = document.getElementById("inbox-main-view");
  const inboxLockHeading = document.getElementById("inbox-lock-heading");
  const inboxLockDesc = document.getElementById("inbox-lock-desc");
  const inboxPinInput = document.getElementById("inbox-pin-input");
  const inboxPinConfirm = document.getElementById("inbox-pin-confirm");
  const inboxPinError = document.getElementById("inbox-pin-error");
  const inboxUnlockBtn = document.getElementById("btn-inbox-unlock");
  const inboxSearch = document.getElementById("inbox-search");
  const inboxToast = document.getElementById("inbox-toast");
  const inboxList = document.getElementById("inbox-list");

  function showInboxToast(msg) {
    inboxToast.textContent = msg;
    inboxToast.classList.remove("hidden");
    setTimeout(() => inboxToast.classList.add("hidden"), 2500);
  }

  function csvSafeCell(raw) {
    const s = String(raw == null ? "" : raw);
    const safe = /^[=+\-@\t\r]/.test(s) ? "'" + s : s;
    return "\"" + safe.replace(/"/g, "\"\"") + "\"";
  }

  function filteredFeedbackItems() {
    const q = (inboxSearch.value || "").trim().toLowerCase();
    return loadFeedbackItems().filter((item) => {
      if (inboxFilter !== "ALL" && item.category !== inboxFilter) return false;
      if (!q) return true;
      return (
        String(item.rawMessage || "").toLowerCase().includes(q) ||
        String(item.summary || "").toLowerCase().includes(q) ||
        String(item.playerName || "").toLowerCase().includes(q) ||
        String(item.language || "").toLowerCase().includes(q)
      );
    });
  }

  function renderOwnerInbox() {
    const items = filteredFeedbackItems();
    inboxList.textContent = "";
    if (!items.length) {
      const empty = document.createElement("div");
      empty.className = "guide-drawer-sub";
      empty.style.padding = "14px";
      empty.textContent = "No player feedback submissions match yet.";
      inboxList.appendChild(empty);
      return;
    }
    for (const item of items) {
      const card = document.createElement("div");
      card.className = "fb-card" + (item.reviewed ? " reviewed" : "");

      const meta = document.createElement("div");
      meta.className = "fb-meta";
      const cat = document.createElement("span");
      cat.className = "fb-cat";
      cat.textContent = feedbackCategoryLabel(item.category).toUpperCase() + " • " + String(item.language || "en").toUpperCase();
      const who = document.createElement("span");
      who.textContent = (item.playerName || "Guest") + " • " + (item.timestamp || "");
      meta.appendChild(cat);
      meta.appendChild(who);

      const sum = document.createElement("div");
      sum.className = "fb-summary";
      sum.textContent = item.summary || "";

      const raw = document.createElement("div");
      raw.className = "fb-raw";
      raw.textContent = "\"" + (item.rawMessage || "") + "\"";

      const actions = document.createElement("div");
      actions.className = "fb-actions";

      const revBtn = document.createElement("button");
      revBtn.type = "button";
      revBtn.className = "fb-btn";
      revBtn.textContent = item.reviewed ? "Reviewed" : "Mark Reviewed";
      revBtn.addEventListener("click", () => {
        const all = loadFeedbackItems();
        const found = all.find((x) => x.id === item.id);
        if (found) found.reviewed = !found.reviewed;
        saveFeedbackItems(all);
        renderOwnerInbox();
      });

      const copyBtn = document.createElement("button");
      copyBtn.type = "button";
      copyBtn.className = "fb-btn";
      copyBtn.textContent = "Copy Idea Prompt";
      copyBtn.addEventListener("click", () => {
        const prompt = "Implement this Poly Clash player feedback:\n- Category: " +
          feedbackCategoryLabel(item.category) + "\n- Summary: " + item.summary +
          "\n- Player note (" + String(item.language || "en").toUpperCase() + "): \"" + item.rawMessage + "\"";
        navigator.clipboard?.writeText(prompt).catch(() => {});
        showInboxToast("Copied idea prompt!");
      });

      const delBtn = document.createElement("button");
      delBtn.type = "button";
      delBtn.className = "fb-btn danger";
      delBtn.textContent = "Delete";
      delBtn.addEventListener("click", () => {
        saveFeedbackItems(loadFeedbackItems().filter((x) => x.id !== item.id));
        renderOwnerInbox();
      });

      actions.appendChild(revBtn);
      actions.appendChild(copyBtn);
      actions.appendChild(delBtn);

      card.appendChild(meta);
      card.appendChild(sum);
      card.appendChild(raw);
      card.appendChild(actions);
      inboxList.appendChild(card);
    }
  }

  function openOwnerInbox() {
    inboxPinError.classList.add("hidden");
    inboxPinInput.value = "";
    inboxPinConfirm.value = "";
    const rec = readPinRecord();
    if (inboxUnlocked) {
      inboxLockView.classList.add("hidden");
      inboxMainView.classList.remove("hidden");
      renderOwnerInbox();
    } else {
      inboxMainView.classList.add("hidden");
      inboxLockView.classList.remove("hidden");
      if (rec) {
        inboxLockHeading.textContent = "ENTER OWNER PIN / PASSCODE";
        inboxLockDesc.textContent = "Unlock private player tank ideas and bug reports.";
        inboxPinConfirm.classList.add("hidden");
        inboxUnlockBtn.textContent = "Unlock Inbox";
      } else {
        inboxLockHeading.textContent = "CREATE PRIVATE OWNER PIN";
        inboxLockDesc.textContent = "First-time setup: set a 4+ character passcode (stored hashed locally).";
        inboxPinConfirm.classList.remove("hidden");
        inboxUnlockBtn.textContent = "Save PIN & Unlock";
      }
    }
    inboxOverlay.classList.remove("hidden");
  }

  function downloadTextFile(filename, content, mime) {
    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 500);
  }

  function handleGuideExchange(rawText, fromVoice) {
    const clean = (rawText || "").trim();
    if (!clean) return;
    if (clean.toLowerCase() === "/admin-inbox") {
      openOwnerInbox();
      if (aiVoice.liveMode) transitionToListening();
      return;
    }
    if (!fromVoice && aiVoice.state === VoiceState.LISTENING) {
      stopRecognitionInstance(false);
      setVoiceState(VoiceState.THINKING);
    }
    const reqLang = detectSwitchLangRequest(clean);
    if (reqLang) {
      save.aiLang = reqLang;
      persistSave();
      updateAiVoiceUi();
    }
    const lang = reqLang || detectLanguage(clean);
    const langTag = resolveSpeechLangTag(clean);
    const captured = tryCaptureFeedback(clean, lang);

    appendGuideMsg(clean, true);
    const botEl = document.createElement("div");
    botEl.className = "msg msg-bot";
    botEl.textContent = "…";
    el.guideLog.appendChild(botEl);
    scrollGuideLogToBottom(true);

    const overrideText = captured ? captured.confirm : null;
    const shouldSpeak = fromVoice || !save.aiMuted;

    streamReply(
      clean,
      lang,
      overrideText,
      (partial) => {
        const shouldFollow = isGuideLogNearBottom();
        botEl.textContent = partial;
        if (shouldFollow) scrollGuideLogToBottom(true);
      },
      (chunk, isFirst, isFinal) => {
        if (shouldSpeak) {
          speakChunk(chunk, langTag, isFirst, isFinal);
        } else if (isFinal) {
          finishSpeakingCycle();
        }
      },
      (finalText) => {
        const shouldFollow = isGuideLogNearBottom();
        if (finalText) botEl.textContent = finalText;
        if (shouldFollow) scrollGuideLogToBottom(true);
      }
    );
  }

  async function requestMicPermissionOnce() {
    if (aiVoice.permissionGranted) return true;
    if (!navigator.mediaDevices || typeof navigator.mediaDevices.getUserMedia !== "function") {
      return true;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      stream.getTracks().forEach((t) => t.stop());
      aiVoice.permissionGranted = true;
      aiVoice.permissionDenied = false;
      showPermissionAlert("");
      return true;
    } catch (err) {
      const name = (err && err.name) || "";
      if (name === "NotAllowedError" || name === "PermissionDeniedError") {
        aiVoice.permissionDenied = true;
        showPermissionAlert("Microphone permission denied. Allow mic access in your browser settings to use Live Voice.");
        return false;
      }
      // Transient device errors shouldn't block retrying SpeechRecognition
      return true;
    }
  }

  function releaseLiveVoiceSession() {
    aiVoice.liveMode = false;
    aiVoice.collapseOnStart = false;
    aiVoice.speechSeq += 1;
    aiVoice.streamActive = false;
    aiVoice.pendingChunks = 0;
    clearRestartTimer();
    clearEndpointTimer();
    clearWatchdogTimer();
    clearTtsSafetyTimer();
    stopRecognitionInstance(false);
    if (synth) {
      try { synth.cancel(); } catch (_err) { /* ignore */ }
    }
    setVoiceState(VoiceState.IDLE);
  }

  function switchToTextChatFallback(message) {
    releaseLiveVoiceSession();
    showPermissionAlert(message);
    openGuide();
    refreshWebVoiceReadiness();
    setTimeout(() => {
      try { el.guideInput?.focus(); } catch (_err) { /* ignore */ }
    }, 60);
  }

  function runWebMicSelfTest() {
    // Unlock autoplay audio synchronously inside the user's tap/click gesture
    unlockSpeechAudio();
    if (!window.isSecureContext && location.hostname !== "localhost" && location.hostname !== "127.0.0.1") {
      switchToTextChatFallback("Live voice requires HTTPS (or an installed APK / Chrome). Switched to text chat.");
      return;
    }
    if (!SpeechRecCtor) {
      switchToTextChatFallback("Live voice isn't available in this preview — run as an installed APK or in Chrome. Switched to text chat.");
      return;
    }
    showPermissionAlert("");
    aiVoice.permissionDenied = false;
    aiVoice.langFallbackUsed = false;
    aiVoice.hardErrorCount = 0;
    aiVoice.collapseOnStart = false;
    aiVoice.liveMode = true;
    aiVoice.retryDelayMs = RESTART_DEBOUNCE_MS;
    const lang = detectLanguage("");
    const testMsg = lang === "ta"
      ? "மைக் மற்றும் குரல் தயாராக உள்ளது!"
      : lang === "hi"
        ? "माइक और आवाज़ तैयार है!"
        : "Mic and speaker are working. Keep playing and ask me anything!";
    if (!save.aiMuted && synth) {
      speakChunk(testMsg, resolveSpeechLangTag(), true, true);
    } else {
      startListening();
    }
  }

  function toggleLiveVoiceMode() {
    // Synchronous user-gesture start: unlock speechSynthesis AND call rec.start() without awaiting getUserMedia
    unlockSpeechAudio();
    if (aiVoice.liveMode) {
      releaseLiveVoiceSession();
      return;
    }
    if (!window.isSecureContext && location.hostname !== "localhost" && location.hostname !== "127.0.0.1") {
      switchToTextChatFallback("Live voice requires HTTPS (or an installed APK / Chrome). Switched to text chat.");
      return;
    }
    if (!SpeechRecCtor) {
      switchToTextChatFallback("Live voice isn't available in this preview — run as an installed APK or in Chrome. Switched to text chat.");
      return;
    }
    showPermissionAlert("");
    aiVoice.permissionDenied = false;
    aiVoice.noSpeechHint = false;
    aiVoice.langFallbackUsed = false;
    aiVoice.hardErrorCount = 0;
    aiVoice.collapseOnStart = !el.guideOverlay.classList.contains("hidden");
    aiVoice.liveMode = true;
    aiVoice.retryDelayMs = RESTART_DEBOUNCE_MS;
    startListening();
  }

  function setAiLanguage(lang) {
    if (!SUPPORTED_GUIDE_LANGS.some((l) => l.code === lang)) return;
    save.aiLang = lang;
    persistSave();
    updateAiVoiceUi();
    if (aiVoice.liveMode && aiVoice.state === VoiceState.LISTENING) {
      stopRecognitionInstance(true);
      scheduleRestartRecognition(RESTART_DEBOUNCE_MS);
    }
  }

  function toggleAiVoiceMute() {
    save.aiMuted = !save.aiMuted;
    persistSave();
    if (!save.aiMuted) {
      unlockSpeechAudio();
    } else if (synth) {
      aiVoice.speechSeq += 1;
      try { synth.cancel(); } catch (_err) { /* ignore */ }
      clearTtsSafetyTimer();
      if (aiVoice.state === VoiceState.SPEAKING) {
        transitionToListening();
      }
    }
    updateAiVoiceUi();
  }

  // Compact 46px GPU-translated draggable AI orb (clamped cleanly in both portrait & landscape)
  const ORB_SIZE = 46;
  const ORB_MARGIN = 10;
  const pillDrag = { active: false, moved: false, pointerId: -1, startX: 0, startY: 0, baseX: 0, baseY: 0 };
  function getOrbBounds() {
    const minX = ORB_MARGIN;
    const minY = ORB_MARGIN;
    const maxX = Math.max(minX, window.innerWidth - ORB_SIZE - ORB_MARGIN);
    const maxY = Math.max(minY, window.innerHeight - ORB_SIZE - ORB_MARGIN);
    return { minX, minY, maxX, maxY };
  }
  function applyPillTransform() {
    const { minX, minY, maxX, maxY } = getOrbBounds();
    const xFrac = save.aiPillPosSaved ? save.aiPillXFrac : 1;
    const yFrac = save.aiPillPosSaved ? save.aiPillYFrac : 0.72;
    const px = Math.max(minX, Math.min(maxX, minX + xFrac * (maxX - minX)));
    const py = Math.max(minY, Math.min(maxY, minY + yFrac * (maxY - minY)));
    save.aiPillX = px;
    save.aiPillY = py;
    el.aiPill.style.transform = `translate3d(${Math.round(px)}px, ${Math.round(py)}px, 0)`;
  }
  applyPillTransform();
  updateAiVoiceUi();

  // ---------------------------------------------------------------------------
  // 6. Managed Event Listeners & Clean Teardown
  // ---------------------------------------------------------------------------
  const listeners = [];
  function on(target, type, fn, opts) {
    target.addEventListener(type, fn, opts);
    listeners.push(() => target.removeEventListener(type, fn, opts));
  }

  function applyRebind(code) {
    if (!listeningBindId) return;
    if (code !== "Escape") {
      save.keybinds[listeningBindId] = code;
      persistSave();
    }
    listeningBindId = null;
    el.keybindListenBanner.classList.add("hidden");
    renderKeybindPanel();
  }

  function applyMouseAimAndButton(e) {
    mouse.clientX = e.clientX;
    mouse.clientY = e.clientY;
    mouse.active = true;
    updateMouseWorld();
    const p = getPlayer();
    if (p && p.alive && !autoSpin && !joyAim.active && getActiveControlMode() !== "controller") {
      const dx = mouse.worldX - p.x;
      const dy = mouse.worldY - p.y;
      if (dx * dx + dy * dy > 1) {
        p.angle = Math.atan2(dy, dx);
      }
    }
  }

  on(window, "resize", resize);
  on(window, "scroll", refreshCanvasRect, { passive: true });
  on(window, "gamepadconnected", () => { gamepadConnected = true; updateInputBadge(); });
  on(window, "gamepaddisconnected", () => { gamepadConnected = false; updateInputBadge(); });
  on(window, "keydown", (e) => {
    if (listeningBindId) {
      e.preventDefault();
      applyRebind(e.code);
      return;
    }
    if (document.activeElement && (document.activeElement.tagName === "INPUT" || document.activeElement.tagName === "SELECT")) return;
    keys.add(e.code);
    if (!e.repeat && phase === "playing") {
      if (e.code === "KeyP" || e.code === "Escape") {
        if (!el.settingsOverlay.classList.contains("hidden")) { closeSettings(); return; }
        if (!el.treeOverlay.classList.contains("hidden")) { el.treeOverlay.classList.add("hidden"); return; }
        togglePause();
        return;
      }
      if (matchesBind(e.code, "dash")) triggerDash();
      if (e.code === save.keybinds.autoFire) { autoFire = !autoFire; el.btnAutoFire.classList.toggle("active", autoFire); }
      if (e.code === save.keybinds.spin) { autoSpin = !autoSpin; el.btnAutoSpin.classList.toggle("active", autoSpin); }
      if (e.code === save.keybinds.upgradeTree) toggleUpgradeTree();
      if (e.code.startsWith("Digit")) {
        const idx = parseInt(e.code.slice(5), 10) - 1;
        if (idx >= 0 && idx < 7) upgradeStatOnce(idx);
      }
    } else if (!e.repeat && e.code === "Escape") {
      if (!el.settingsOverlay.classList.contains("hidden")) closeSettings();
      if (!el.treeOverlay.classList.contains("hidden")) el.treeOverlay.classList.add("hidden");
    }
  });
  on(window, "keyup", (e) => keys.delete(e.code));
  on(window, "mousemove", (e) => { applyMouseAimAndButton(e); }, { passive: true });
  on(canvas, "contextmenu", (e) => { e.preventDefault(); });
  on(canvas, "touchstart", () => {
    if (!el.guideOverlay.classList.contains("hidden")) collapseGuide();
  }, { passive: true });
  on(canvas, "mousedown", (e) => {
    if (listeningBindId) {
      e.preventDefault();
      applyRebind("Mouse" + e.button);
      return;
    }
    if (!el.guideOverlay.classList.contains("hidden")) collapseGuide();
    audio.unlock();
    applyMouseAimAndButton(e);
    const btnCode = "Mouse" + e.button;
    if (btnCode === save.keybinds.shoot || (e.button === 0 && save.keybinds.shoot === "Space")) {
      mouse.down = true;
    }
    if (matchesBind(btnCode, "dash")) {
      triggerDash();
    }
    if (btnCode === save.keybinds.autoFire) {
      autoFire = !autoFire;
      el.btnAutoFire.classList.toggle("active", autoFire);
    }
    if (btnCode === save.keybinds.spin) {
      autoSpin = !autoSpin;
      el.btnAutoSpin.classList.toggle("active", autoSpin);
    }
    if (btnCode === save.keybinds.upgradeTree) {
      toggleUpgradeTree();
    }
  });
  on(window, "mouseup", (e) => {
    applyMouseAimAndButton(e);
    const btnCode = "Mouse" + e.button;
    if (btnCode === save.keybinds.shoot || e.button === 0) {
      mouse.down = false;
    }
  });

  // Dual touch joysticks
  function bindJoystick(padEl, knobEl, state) {
    on(padEl, "touchstart", (e) => {
      audio.unlock();
      if (!e.changedTouches.length) return;
      state.id = e.changedTouches[0].identifier;
      state.active = true;
    }, { passive: true });
    on(padEl, "touchmove", (e) => {
      const rect = padEl.getBoundingClientRect();
      for (const touch of e.changedTouches) {
        if (touch.identifier !== state.id) continue;
        const cx = rect.left + rect.width * 0.5;
        const cy = rect.top + rect.height * 0.5;
        const dx = (touch.clientX - cx) / 40;
        const dy = (touch.clientY - cy) / 40;
        const mag = Math.hypot(dx, dy);
        state.dx = mag > 1 ? dx / mag : dx;
        state.dy = mag > 1 ? dy / mag : dy;
        knobEl.style.transform = `translate(${state.dx * 30}px, ${state.dy * 30}px)`;
      }
    }, { passive: true });
    const reset = (e) => {
      for (const touch of e.changedTouches) {
        if (touch.identifier !== state.id) continue;
        state.active = false; state.id = null; state.dx = 0; state.dy = 0;
        knobEl.style.transform = "translate(0px, 0px)";
      }
    };
    on(padEl, "touchend", reset, { passive: true });
    on(padEl, "touchcancel", reset, { passive: true });
  }
  bindJoystick(el.joyLeft, el.joyLeftKnob, joyMove);
  bindJoystick(el.joyRight, el.joyRightKnob, joyAim);

  // UI Buttons
  document.querySelectorAll("[data-mode]").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.mode === mode);
    on(btn, "click", () => {
      mode = btn.dataset.mode;
      document.querySelectorAll("[data-mode]").forEach((b) => b.classList.toggle("active", b === btn));
      save.mode = mode;
      persistSave();
    });
  });

  on(el.themeSelect, "change", () => { save.theme = el.themeSelect.value; persistSave(); });
  on(el.btnPlay, "click", startMatch);
  on(el.btnRespawn, "click", startMatch);
  on(el.btnResume, "click", togglePause);
  on(el.btnPause, "click", togglePause);
  on(el.btnQuit, "click", returnToTitle);
  on(el.btnDeadMenu, "click", returnToTitle);
  on(el.btnDash, "click", triggerDash);
  on(el.btnAutoFire, "click", () => { autoFire = !autoFire; el.btnAutoFire.classList.toggle("active", autoFire); });
  on(el.btnAutoSpin, "click", () => { autoSpin = !autoSpin; el.btnAutoSpin.classList.toggle("active", autoSpin); });
  const toggleMute = () => {
    audio.muted = !audio.muted;
    save.muted = audio.muted;
    persistSave();
    updateMuteLabels();
  };
  on(el.btnMute, "click", toggleMute);
  on(el.btnTitleMute, "click", toggleMute);
  on(el.btnFullscreen, "click", () => {
    if (!document.fullscreenElement) {
      document.documentElement.requestFullscreen?.().catch(() => {});
    } else {
      document.exitFullscreen?.().catch(() => {});
    }
  });

  on(document.getElementById("btn-open-guide"), "click", openGuide);
  on(document.getElementById("btn-pause-guide"), "click", openGuide);
  on(document.getElementById("btn-ai-ingame"), "click", openGuide);
  on(document.getElementById("btn-guide-close"), "click", collapseGuide);
  if (el.btnGuideMute) {
    on(el.btnGuideMute, "click", toggleAiVoiceMute);
  }
  on(el.btnGuideLive, "click", () => { toggleLiveVoiceMode(); });
  if (el.btnGuideTestMic) {
    on(el.btnGuideTestMic, "click", () => { runWebMicSelfTest(); });
  }
  if (el.guideLangSelect) {
    on(el.guideLangSelect, "change", () => setAiLanguage(el.guideLangSelect.value));
  }
  document.querySelectorAll("[data-lang]").forEach((chip) => {
    on(chip, "click", () => setAiLanguage(chip.dataset.lang));
  });
  on(el.aiPillDrag, "pointerdown", (e) => {
    const rect = el.aiPill.getBoundingClientRect();
    pillDrag.active = true;
    pillDrag.moved = false;
    pillDrag.pointerId = e.pointerId;
    pillDrag.startX = e.clientX;
    pillDrag.startY = e.clientY;
    pillDrag.baseX = rect.left;
    pillDrag.baseY = rect.top;
    if (el.aiPillDrag.setPointerCapture) {
      try { el.aiPillDrag.setPointerCapture(e.pointerId); } catch (_err) { /* ignore */ }
    }
  });
  on(el.aiPillDrag, "pointermove", (e) => {
    if (!pillDrag.active || e.pointerId !== pillDrag.pointerId) return;
    const dx = e.clientX - pillDrag.startX;
    const dy = e.clientY - pillDrag.startY;
    if (!pillDrag.moved && dx * dx + dy * dy >= 36) pillDrag.moved = true;
    if (!pillDrag.moved) return;
    const { minX, minY, maxX, maxY } = getOrbBounds();
    const nx = Math.max(minX, Math.min(maxX, pillDrag.baseX + dx));
    const ny = Math.max(minY, Math.min(maxY, pillDrag.baseY + dy));
    save.aiPillX = nx;
    save.aiPillY = ny;
    save.aiPillXFrac = maxX > minX ? (nx - minX) / (maxX - minX) : 1;
    save.aiPillYFrac = maxY > minY ? (ny - minY) / (maxY - minY) : 0.72;
    save.aiPillPosSaved = true;
    el.aiPill.style.transform = `translate3d(${Math.round(nx)}px, ${Math.round(ny)}px, 0)`;
  });
  const endPillDrag = (e) => {
    if (!pillDrag.active || e.pointerId !== pillDrag.pointerId) return;
    const wasMoved = pillDrag.moved;
    pillDrag.active = false;
    pillDrag.moved = false;
    pillDrag.pointerId = -1;
    if (wasMoved) {
      applyPillTransform();
      persistSave();
    } else {
      if (el.guideOverlay.classList.contains("hidden")) openGuide();
      else collapseGuide();
    }
  };
  on(el.aiPillDrag, "pointerup", endPillDrag);
  on(el.aiPillDrag, "pointercancel", endPillDrag);
  on(el.aiPillDrag, "lostpointercapture", endPillDrag);
  on(window, "resize", applyPillTransform);
  on(window, "orientationchange", applyPillTransform);
  on(document.getElementById("btn-open-settings"), "click", openSettings);
  on(document.getElementById("btn-pause-settings"), "click", openSettings);
  on(document.getElementById("btn-settings-ingame"), "click", openSettings);
  on(document.getElementById("btn-settings-close"), "click", closeSettings);
  on(el.btnTree, "click", toggleUpgradeTree);
  on(document.getElementById("btn-tree-close"), "click", () => el.treeOverlay.classList.add("hidden"));
  on(el.btnCtrlAuto, "click", () => {
    save.autoDetect = !save.autoDetect;
    persistSave();
    updateInputBadge();
  });
  document.querySelectorAll("[data-ctrl-mode]").forEach((btn) => {
    on(btn, "click", () => {
      // Manually selecting any device mode (incl. PC / Laptop) immediately turns AUTO OFF and locks choice
      save.autoDetect = false;
      save.controlMode = btn.dataset.ctrlMode;
      persistSave();
      updateInputBadge();
    });
  });
  on(el.btnResetKeybinds, "click", () => {
    Object.assign(save.keybinds, DEFAULT_KEYBINDS);
    listeningBindId = null;
    el.keybindListenBanner.classList.add("hidden");
    persistSave();
    renderKeybindPanel();
  });
  const sendGuide = (text) => {
    const clean = (text || "").trim();
    if (!clean) return;
    unlockSpeechAudio();
    handleGuideExchange(clean, false);
    el.guideInput.value = "";
  };
  on(document.getElementById("btn-guide-send"), "click", () => sendGuide(el.guideInput.value));
  on(el.guideInput, "keydown", (e) => { if (e.key === "Enter") sendGuide(el.guideInput.value); });
  document.querySelectorAll("[data-ask]").forEach((btn) => on(btn, "click", () => sendGuide(btn.dataset.ask)));

  // Hidden Owner Badge 5-tap trigger & Owner Feedback Inbox controls
  let webOwnerTaps = 0;
  let webLastOwnerTap = 0;
  const ownerBadgeEl = document.getElementById("owner-badge-trigger");
  if (ownerBadgeEl) {
    on(ownerBadgeEl, "click", () => {
      const now = Date.now();
      webOwnerTaps = now - webLastOwnerTap < 1800 ? webOwnerTaps + 1 : 1;
      webLastOwnerTap = now;
      if (webOwnerTaps >= 5) {
        webOwnerTaps = 0;
        openOwnerInbox();
      }
    });
  }
  on(document.getElementById("btn-inbox-close"), "click", () => {
    inboxOverlay.classList.add("hidden");
  });
  on(inboxUnlockBtn, "click", async () => {
    const pin = (inboxPinInput.value || "").trim();
    const rec = readPinRecord();
    if (!rec) {
      if (pin.length < 4) {
        inboxPinError.textContent = "Use at least 4 characters.";
        inboxPinError.classList.remove("hidden");
        return;
      }
      if (pin !== (inboxPinConfirm.value || "").trim()) {
        inboxPinError.textContent = "Passcodes do not match.";
        inboxPinError.classList.remove("hidden");
        return;
      }
      const saltArr = new Uint8Array(16);
      if (window.crypto && window.crypto.getRandomValues) window.crypto.getRandomValues(saltArr);
      const saltHex = hexBytes(saltArr);
      const hash = await hashOwnerPin(pin, saltHex);
      try { localStorage.setItem(OWNER_PIN_KEY, JSON.stringify({ salt: saltHex, hash })); } catch (_err) { /* ignore */ }
      inboxUnlocked = true;
      openOwnerInbox();
    } else {
      const hash = await hashOwnerPin(pin, rec.salt);
      if (hash === rec.hash) {
        inboxUnlocked = true;
        openOwnerInbox();
      } else {
        inboxPinError.textContent = "Incorrect passcode.";
        inboxPinError.classList.remove("hidden");
      }
    }
  });
  on(inboxSearch, "input", renderOwnerInbox);
  document.querySelectorAll("[data-fb-filter]").forEach((btn) => {
    on(btn, "click", () => {
      inboxFilter = btn.dataset.fbFilter;
      document.querySelectorAll("[data-fb-filter]").forEach((b) => b.classList.toggle("active", b === btn));
      renderOwnerInbox();
    });
  });
  on(document.getElementById("btn-inbox-export-json"), "click", () => {
    downloadTextFile("poly-clash-feedback.json", JSON.stringify(filteredFeedbackItems(), null, 2), "application/json");
    showInboxToast("Exported JSON!");
  });
  on(document.getElementById("btn-inbox-export-csv"), "click", () => {
    const rows = ["id,timestamp,playerName,language,category,reviewed,summary,rawMessage"];
    for (const item of filteredFeedbackItems()) {
      rows.push([
        csvSafeCell(item.id), csvSafeCell(item.timestamp), csvSafeCell(item.playerName),
        csvSafeCell(item.language), csvSafeCell(feedbackCategoryLabel(item.category)),
        csvSafeCell(item.reviewed ? "true" : "false"), csvSafeCell(item.summary), csvSafeCell(item.rawMessage)
      ].join(","));
    }
    downloadTextFile("poly-clash-feedback.csv", rows.join("\n"), "text/csv;charset=utf-8");
    showInboxToast("Exported CSV!");
  });

  // Animation loop with EMA dt damping & clean teardown
  let rafId = 0;
  let lastTs = performance.now();
  let smoothDt = 1 / 60;
  function frame(ts) {
    const rawDt = Math.min(0.05, Math.max(0.001, (ts - lastTs) / 1000));
    lastTs = ts;
    smoothDt += (rawDt - smoothDt) * (rawDt > smoothDt * 2.2 ? 0.35 : 0.65);
    fpsSmooth += ((1 / rawDt) - fpsSmooth) * 0.08;
    if (phase === "playing") update(smoothDt);
    render();
    rafId = requestAnimationFrame(frame);
  }
  rafId = requestAnimationFrame(frame);

  on(document, "visibilitychange", () => {
    if (document.hidden && aiVoice.liveMode) {
      releaseLiveVoiceSession();
    }
  });
  on(window, "pagehide", () => {
    releaseLiveVoiceSession();
  });
  on(window, "beforeunload", () => {
    releaseLiveVoiceSession();
    cancelAnimationFrame(rafId);
    while (listeners.length) listeners.pop()();
  });

  updateInputBadge();
})();
