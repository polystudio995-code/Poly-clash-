# Poly Clash — Web Release, SEO & Marketing Guide

**Brand:** Poly Clash  
**Owner / Publisher:** S.Akilamuthan (`sureshsumi0382@gmail.com`)  
**Primary Domain (Placeholder):** `https://polyclash.app`  
**Deep Link Scheme:** `polyclash://join?room=XXXXXX`

---

## 1. Google Play Store Metadata

### App Title (<= 30 chars, Play Policy compliant)
`Poly Clash`

### Short Description (<= 80 chars)
`Geometric 2D tank arena with 67 evolutions, drone shields, and AI Creator Mode.`

### Full Description (ASO-ready)
> Enter **Poly Clash**, a fast-paced tactical 2D geometric tank arena engineered for crisp mobile and web combat.
>
> Farm polygons inside the Arena and high-value Pentagon Nest, upgrade 8 core combat stats, and evolve through **67 distinct playable tank classes** spanning Levels 1, 15, 30, 45, and apex Level 60 evolutions.
>
> **Core Features:**
> - **Authentic Progression Branches:** Classic twin cannons, snipers, machine guns, trappers, drone overseers, destroyers, missile launchers (Skimmer & Rocketeer), auto-turrets, and ramming smashers.
> - **Level 60 Apex — Aegis Citadel:** Command **35 oversized high-power square drones** with long-range interception AI plus a **top-mounted mini-trapper turret** deploying **15 high-HP orbit shield traps** that dynamically track your hull and block incoming fire.
> - **True Projectile & Drone Physics:** Circular bullets with tuned recoil/reload/range, persistent polygon traps, square Necromancer drones (34 max), dual-stream Battleship swarms, orbiting Factory minions, and close-defense Overtrapper/Hybrid drones.
> - **AI Creator Mode & Unlimited FPS:** Switch on automated bot gameplay with live rolling highlight recording, and run uncapped refresh rates with zero artificial VSync lock.
> - **Multiplayer Squads & Adaptive Controls:** Invite friends with UID or 6-character room codes and customize touch, mouse, keyboard, or gamepad controls.
>
> *Independent title — Poly Clash is not affiliated with diep.io or any third-party studio.*

---

## 2. Target SEO Keyword Clusters

**Primary High-Intent Keywords:**
- poly clash game
- tank arena game
- 2d tank shooter android
- geometric tank battle game
- drone shield tank game

**Long-Tail / Feature Keywords:**
- mobile tank upgrade tree game
- square drone necromancer tank game
- multiplayer squad tank shooter free
- custom level 60 tank evolution arena
- unlimited fps tank battle game

---

## 3. Web Landing Page `<head>` SEO, OpenGraph & JSON-LD

Paste into your web host `index.html`:

```html
<title>Poly Clash — Geometric 2D Tank Arena Game</title>
<meta name="description" content="Play Poly Clash: evolve across 67 tank classes, command 35 square shield drones with Aegis Citadel, deploy defensive trap turrets, and battle in fast squad arenas." />
<meta name="keywords" content="Poly Clash, tank arena game, 2d tank shooter, geometric tank battle, drone tank game, multiplayer squad shooter" />
<link rel="canonical" href="https://polyclash.app/" />

<!-- Open Graph -->
<meta property="og:type" content="website" />
<meta property="og:title" content="Poly Clash — Geometric 2D Tank Arena" />
<meta property="og:description" content="73 playable tank evolutions, real trap physics, Necromancer square drones, and the Level 60 Aegis Citadel defense fortress." />
<meta property="og:url" content="https://polyclash.app/" />
<meta property="og:image" content="https://polyclash.app/assets/poly-clash-og.jpg" />

<!-- Twitter Card -->
<meta name="twitter:card" content="summary_large_image" />
<meta name="twitter:title" content="Poly Clash — Geometric 2D Tank Arena" />
<meta name="twitter:description" content="Command 35 big square drones and 15 orbit shield traps in fast-paced geometric tank battles." />
<meta name="twitter:image" content="https://polyclash.app/assets/poly-clash-og.jpg" />

<!-- Structured Data (JSON-LD) -->
<script type="application/ld+json">
{
  "@context": "https://schema.org",
  "@type": "VideoGame",
  "name": "Poly Clash",
  "genre": ["Action", "Arena Shooter", "Strategy"],
  "gamePlatform": ["Android", "Web Browser"],
  "applicationCategory": "Game",
  "operatingSystem": "Android 7.0+",
  "description": "Fast-paced tactical 2D tank arena shooter featuring geometric polygon battles, 73 playable tank evolutions, drone shield interception AI, Creator Mode, and multiplayer squads.",
  "author": {
    "@type": "Person",
    "name": "S.Akilamuthan",
    "email": "sureshsumi0382@gmail.com"
  }
}
</script>
```

---

## 4. AdSense & Web Compliance Checklist

- [x] Distinct original brand (**Poly Clash**), custom icon & animated wordmark (no third-party logo/name reuse).
- [x] Dedicated hosted pages ready at `web-release/privacy-policy.html` and `web-release/terms-and-conditions.html`.
- [x] Privacy Policy explicitly discloses Google AdSense cookies, opt-out links (`adssettings.google.com`), GDPR/CCPA rights, and contact email (`sureshsumi0382@gmail.com`).
- [x] In-app **Legal / Privacy / Terms / IP Notice** dialog accessible directly from the Poly Clash title header.
- [ ] Before enabling live AdSense ads on a public domain:
  1. Add `ads.txt` at your domain root (`google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0`).
  2. Configure a Google-certified CMP banner for EEA/UK/Switzerland consent.
  3. Add 300+ words of unique game guides (tank tree breakdown, Aegis Citadel guide, stat build tips) on the landing page so AdSense reviewers see rich original content.

---

## 5. Community Launch & Promotion Strategy

1. **Short-Form Gameplay Hooks (YouTube Shorts / TikTok / Reels):**
   - Record directly with the built-in **DEMO** autopilot mode!
   - 15-second clip: *"35 Giant Square Drones vs Incoming Rocketeer Barrage (Aegis Citadel)"*
   - 20-second clip: *"Level 1 Tank to Level 60 Fortress Evolution Timelapse"*
   - Include clean **Poly Clash** watermark and direct link to landing page / Play Store.
2. **Discord & Reddit Launch:**
   - Create a lightweight Discord server with `#squad-codes`, `#tank-builds`, `#clip-showcase`, and `#bug-reports`.
   - Share developer breakdowns in indie dev & mobile game communities (`r/AndroidGaming`, `r/indiegames`, `r/gamedev`).
3. **Web Portal Submission:**
   - Once you build/export the HTML5 or companion landing page, submit to gaming discovery directories (itch.io, CrazyGames, Poki developer review) using the original Poly Clash branding and clean legal links.
4. **Retention Loops:**
   - Host weekly **Seed Challenge Leaderboards** using the existing built-in challenge link generator (`polyclash.app/challenge?seed=...`).
