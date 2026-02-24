/**
 * DOM Utilities for CareerAgent Extension
 * Provides safe element selection, MutationObserver wrapper, and DOM manipulation
 */

class DOMUtils {
  constructor() {
    this.observers = new Map();
  }

  /**
   * Wait for an element to appear in the DOM
   * @param {string} selector - CSS selector
   * @param {number} timeout - Maximum wait time in ms
   * @returns {Promise<Element>}
   */
  async waitForElement(selector, timeout = 10000) {
    return new Promise((resolve, reject) => {
      const element = document.querySelector(selector);
      if (element) {
        resolve(element);
        return;
      }

      const observer = new MutationObserver(() => {
        const element = document.querySelector(selector);
        if (element) {
          observer.disconnect();
          resolve(element);
        }
      });

      observer.observe(document.body, {
        childList: true,
        subtree: true
      });

      setTimeout(() => {
        observer.disconnect();
        reject(new Error(`Element ${selector} not found within ${timeout}ms`));
      }, timeout);
    });
  }

  /**
   * Wait for multiple elements
   * @param {string} selector - CSS selector
   * @param {number} count - Minimum number of elements to wait for
   * @param {number} timeout - Maximum wait time in ms
   * @returns {Promise<NodeList>}
   */
  async waitForElements(selector, count = 1, timeout = 10000) {
    return new Promise((resolve, reject) => {
      const elements = document.querySelectorAll(selector);
      if (elements.length >= count) {
        resolve(elements);
        return;
      }

      const observer = new MutationObserver(() => {
        const elements = document.querySelectorAll(selector);
        if (elements.length >= count) {
          observer.disconnect();
          resolve(elements);
        }
      });

      observer.observe(document.body, {
        childList: true,
        subtree: true
      });

      setTimeout(() => {
        observer.disconnect();
        reject(new Error(`Elements ${selector} not found within ${timeout}ms`));
      }, timeout);
    });
  }

  /**
   * Safe element click with retry
   * @param {string} selector - CSS selector
   * @param {number} retries - Number of retries
   * @returns {Promise<boolean>}
   */
  async clickElement(selector, retries = 3) {
    for (let i = 0; i < retries; i++) {
      try {
        const element = await this.waitForElement(selector, 5000);
        
        // Scroll into view
        element.scrollIntoView({ behavior: 'smooth', block: 'center' });
        await this.delay(500);
        
        // Check if clickable
        if (element.disabled || element.getAttribute('aria-disabled') === 'true') {
          await this.delay(1000);
          continue;
        }

        element.click();
        return true;
      } catch (error) {
        console.warn(`Click attempt ${i + 1} failed for ${selector}:`, error);
        await this.delay(1000);
      }
    }
    return false;
  }

  /**
   * Safe text input with human-like typing
   * @param {string} selector - CSS selector
   * @param {string} text - Text to type
   * @param {number} delay - Delay between keystrokes
   * @returns {Promise<boolean>}
   */
  async typeText(selector, text, delay = 50) {
    try {
      const element = await this.waitForElement(selector);
      element.focus();
      element.click();
      
      // Clear existing text
      element.value = '';
      element.dispatchEvent(new Event('input', { bubbles: true }));
      
      // Type text with delay
      for (let i = 0; i < text.length; i++) {
        element.value += text[i];
        element.dispatchEvent(new Event('input', { bubbles: true }));
        await this.delay(delay + Math.random() * 50);
      }
      
      element.dispatchEvent(new Event('change', { bubbles: true }));
      return true;
    } catch (error) {
      console.error(`Failed to type text in ${selector}:`, error);
      return false;
    }
  }

  /**
   * Check if element exists
   * @param {string} selector - CSS selector
   * @returns {boolean}
   */
  exists(selector) {
    return document.querySelector(selector) !== null;
  }

  /**
   * Get text content safely
   * @param {string} selector - CSS selector
   * @param {string} defaultValue - Default value if not found
   * @returns {string}
   */
  getText(selector, defaultValue = '') {
    const element = document.querySelector(selector);
    return element ? element.textContent.trim() : defaultValue;
  }

  /**
   * Get attribute safely
   * @param {string} selector - CSS selector
   * @param {string} attribute - Attribute name
   * @param {string} defaultValue - Default value if not found
   * @returns {string}
   */
  getAttribute(selector, attribute, defaultValue = '') {
    const element = document.querySelector(selector);
    return element ? element.getAttribute(attribute) || defaultValue : defaultValue;
  }

  /**
   * Monitor DOM changes
   * @param {string} name - Observer name for cleanup
   * @param {Function} callback - Callback function
   * @param {Object} options - MutationObserver options
   */
  observeDOM(name, callback, options = { childList: true, subtree: true }) {
    const observer = new MutationObserver((mutations) => {
      callback(mutations);
    });

    observer.observe(document.body, options);
    this.observers.set(name, observer);
    return observer;
  }

  /**
   * Stop observing DOM changes
   * @param {string} name - Observer name
   */
  stopObserving(name) {
    const observer = this.observers.get(name);
    if (observer) {
      observer.disconnect();
      this.observers.delete(name);
    }
  }

  /**
   * Stop all observers
   */
  stopAllObservers() {
    this.observers.forEach((observer) => observer.disconnect());
    this.observers.clear();
  }

  /**
   * Delay/pause execution
   * @param {number} ms - Milliseconds to delay
   * @returns {Promise<void>}
   */
  delay(ms) {
    return new Promise(resolve => setTimeout(resolve, ms));
  }

  /**
   * Random delay between min and max
   * @param {number} min - Minimum milliseconds
   * @param {number} max - Maximum milliseconds
   * @returns {Promise<void>}
   */
  async randomDelay(min, max) {
    const delay = Math.floor(Math.random() * (max - min + 1)) + min;
    await this.delay(delay);
  }

  /**
   * Check if element is visible
   * @param {Element} element - DOM element
   * @returns {boolean}
   */
  isVisible(element) {
    if (!element) return false;
    const rect = element.getBoundingClientRect();
    return rect.width > 0 && rect.height > 0 && 
           window.getComputedStyle(element).visibility !== 'hidden' &&
           window.getComputedStyle(element).display !== 'none';
  }

  /**
   * Find element by text content
   * @param {string} selector - CSS selector
   * @param {string} text - Text to search for
   * @returns {Element|null}
   */
  findByText(selector, text) {
    const elements = document.querySelectorAll(selector);
    for (const element of elements) {
      if (element.textContent.includes(text)) {
        return element;
      }
    }
    return null;
  }

  /**
   * Get all job links from page
   * @param {string} cardSelector - Job card selector
   * @param {string} linkSelector - Link selector within card
   * @returns {Array<{id: string, title: string, url: string, element: Element}>}
   */
  getJobLinks(cardSelector, linkSelector) {
    const cards = document.querySelectorAll(cardSelector);
    const jobs = [];

    cards.forEach((card, index) => {
      const link = card.querySelector(linkSelector);
      if (link) {
        jobs.push({
          id: card.getAttribute('data-job-id') || `job-${index}`,
          title: link.textContent.trim(),
          url: link.href,
          element: card
        });
      }
    });

    return jobs;
  }
}

// Export for use in content scripts
if (typeof module !== 'undefined' && module.exports) {
  module.exports = DOMUtils;
}
