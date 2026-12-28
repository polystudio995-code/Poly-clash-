"use strict";

/**
 * Memory-bounded sliding-window rate limiter & concurrent socket tracker.
 * Prevents HTTP brute-force, API scraping, WebSocket connection floods, and packet spam.
 */
class SlidingWindowRateLimiter {
  constructor({ maxRequests, windowMs, maxEntries = 20000 }) {
    this.maxRequests = maxRequests;
    this.windowMs = windowMs;
    this.maxEntries = maxEntries;
    this.buckets = new Map();
    this.cleanupTimer = setInterval(() => this.prune(), Math.min(windowMs, 60000));
    if (typeof this.cleanupTimer.unref === "function") {
      this.cleanupTimer.unref();
    }
  }

  consume(key, cost = 1) {
    const now = Date.now();
    const cutoff = now - this.windowMs;
    let entry = this.buckets.get(key);
    if (!entry) {
      if (this.buckets.size >= this.maxEntries) {
        const oldestKey = this.buckets.keys().next().value;
        if (oldestKey !== undefined) this.buckets.delete(oldestKey);
      }
      entry = [];
      this.buckets.set(key, entry);
    }

    while (entry.length > 0 && entry[0] <= cutoff) {
      entry.shift();
    }

    if (entry.length + cost > this.maxRequests) {
      const retryAfterMs = entry.length > 0 ? Math.max(0, entry[0] + this.windowMs - now) : this.windowMs;
      return { allowed: false, remaining: 0, retryAfterMs };
    }

    for (let i = 0; i < cost; i++) {
      entry.push(now);
    }
    return { allowed: true, remaining: Math.max(0, this.maxRequests - entry.length), retryAfterMs: 0 };
  }

  prune() {
    const cutoff = Date.now() - this.windowMs;
    for (const [key, entry] of this.buckets.entries()) {
      while (entry.length > 0 && entry[0] <= cutoff) {
        entry.shift();
      }
      if (entry.length === 0) {
        this.buckets.delete(key);
      }
    }
  }

  destroy() {
    clearInterval(this.cleanupTimer);
    this.buckets.clear();
  }
}

class ConnectionTracker {
  constructor(maxConcurrentPerIp) {
    this.maxConcurrentPerIp = maxConcurrentPerIp;
    this.activeByIp = new Map();
  }

  tryAcquire(ip) {
    const cur = this.activeByIp.get(ip) || 0;
    if (cur >= this.maxConcurrentPerIp) return false;
    this.activeByIp.set(ip, cur + 1);
    return true;
  }

  release(ip) {
    const cur = this.activeByIp.get(ip) || 0;
    if (cur <= 1) {
      this.activeByIp.delete(ip);
    } else {
      this.activeByIp.set(ip, cur - 1);
    }
  }

  count(ip) {
    return this.activeByIp.get(ip) || 0;
  }
}

module.exports = {
  SlidingWindowRateLimiter,
  ConnectionTracker,
};
