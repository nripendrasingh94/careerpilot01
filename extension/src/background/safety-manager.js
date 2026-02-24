/**
 * Safety Manager for CareerAgent Extension
 * Enforces daily limits, rate limiting, and safety controls
 */

export class SafetyManager {
  constructor() {
    this.dailyLimit = 20;
    this.platformLimits = {
      linkedin: 10,
      naukri: 10
    };
    this.minDelayBetweenActions = 3000; // 3 seconds
    this.maxDelayBetweenActions = 8000; // 8 seconds
    this.lastActionTime = 0;
  }

  /**
   * Check if automation should be allowed
   * @returns {Promise<{allowed: boolean, reason: string}>}
   */
  async checkSafetyLimits() {
    const stats = await this.getDailyStats();
    
    // Check daily limit
    if (stats.appliedToday >= this.dailyLimit) {
      return {
        allowed: false,
        reason: `Daily limit of ${this.dailyLimit} applications reached`
      };
    }

    // Check rate limiting (minimum time between actions)
    const now = Date.now();
    const timeSinceLastAction = now - this.lastActionTime;
    if (timeSinceLastAction < this.minDelayBetweenActions) {
      return {
        allowed: false,
        reason: 'Rate limit: Please wait before next action'
      };
    }

    // Check platform-specific limits
    const platformStats = await this.getPlatformStats();
    for (const [platform, count] of Object.entries(platformStats)) {
      if (count >= this.platformLimits[platform]) {
        return {
          allowed: false,
          reason: `Platform limit reached for ${platform}: ${this.platformLimits[platform]} applications`
        };
      }
    }

    // Check for CAPTCHA detection
    const captchaDetected = await this.checkForCaptcha();
    if (captchaDetected) {
      return {
        allowed: false,
        reason: 'CAPTCHA detected. Please solve manually to continue.'
      };
    }

    return { allowed: true, reason: '' };
  }

  /**
   * Get daily application statistics
   * @returns {Promise<Object>}
   */
  async getDailyStats() {
    return new Promise((resolve) => {
      chrome.storage.local.get(['dailyStats'], (result) => {
        const stats = result.dailyStats || {
          appliedToday: 0,
          lastResetDate: new Date().toDateString()
        };
        
        // Reset if it's a new day
        if (stats.lastResetDate !== new Date().toDateString()) {
          stats.appliedToday = 0;
          stats.lastResetDate = new Date().toDateString();
          chrome.storage.local.set({ dailyStats: stats });
        }
        
        resolve(stats);
      });
    });
  }

  /**
   * Get platform-specific statistics
   * @returns {Promise<Object>}
   */
  async getPlatformStats() {
    return new Promise((resolve) => {
      chrome.storage.local.get(['platformStats'], (result) => {
        resolve(result.platformStats || {
          linkedin: 0,
          naukri: 0
        });
      });
    });
  }

  /**
   * Check if CAPTCHA is present on current page
   * @returns {Promise<boolean>}
   */
  async checkForCaptcha() {
    try {
      const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
      if (!tab) return false;

      const result = await chrome.tabs.sendMessage(tab.id, { type: 'CHECK_CAPTCHA' });
      return result.captchaPresent;
    } catch (error) {
      console.error('Error checking for CAPTCHA:', error);
      return false;
    }
  }

  /**
   * Record that an action was taken
   */
  recordAction() {
    this.lastActionTime = Date.now();
  }

  /**
   * Calculate random delay for human-like behavior
   * @returns {number} Delay in milliseconds
   */
  getRandomDelay() {
    return Math.floor(Math.random() * 
      (this.maxDelayBetweenActions - this.minDelayBetweenActions + 1)) + 
      this.minDelayBetweenActions;
  }

  /**
   * Increment platform counter
   * @param {string} platform 
   */
  async incrementPlatformCounter(platform) {
    const stats = await this.getPlatformStats();
    stats[platform] = (stats[platform] || 0) + 1;
    await chrome.storage.local.set({ platformStats: stats });
  }

  /**
   * Check if element indicates already applied
   * @param {string} selector 
   * @returns {Promise<boolean>}
   */
  async checkAlreadyApplied(selector) {
    try {
      const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
      if (!tab) return false;

      const results = await chrome.scripting.executeScript({
        target: { tabId: tab.id },
        func: (sel) => document.querySelector(sel) !== null,
        args: [selector]
      });

      return results[0]?.result || false;
    } catch (error) {
      console.error('Error checking already applied:', error);
      return false;
    }
  }

  /**
   * Detect unexpected modals or interruptions
   * @returns {Promise<boolean>}
   */
  async detectInterruptions() {
    const interruptionSelectors = [
      '.modal-dialog', // Generic modal
      '.popup', // Generic popup
      '[role="dialog"]', // ARIA dialog
      '.captcha', // CAPTCHA
      '.security-check' // Security check
    ];

    try {
      const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
      if (!tab) return false;

      for (const selector of interruptionSelectors) {
        const results = await chrome.scripting.executeScript({
          target: { tabId: tab.id },
          func: (sel) => {
            const el = document.querySelector(sel);
            return el && window.getComputedStyle(el).display !== 'none';
          },
          args: [selector]
        });

        if (results[0]?.result) {
          return true;
        }
      }
    } catch (error) {
      console.error('Error detecting interruptions:', error);
    }

    return false;
  }
}
