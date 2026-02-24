/**
 * Telemetry and Event Tracking for CareerAgent Extension
 * Tracks user actions, errors, and automation events
 */

class TelemetryService {
  constructor() {
    this.apiEndpoint = 'https://api.careeragent.ai/api/v1/extension/events';
    this.eventQueue = [];
    this.userId = null;
    this.tenantId = null;
    this.platform = this.detectPlatform();
    this.flushInterval = 30000; // 30 seconds
    this.maxQueueSize = 100;
    
    this.startFlushInterval();
  }

  /**
   * Detect current platform (LinkedIn or Naukri)
   * @returns {string}
   */
  detectPlatform() {
    const hostname = window.location.hostname;
    if (hostname.includes('linkedin.com')) return 'linkedin';
    if (hostname.includes('naukri.com')) return 'naukri';
    return 'unknown';
  }

  /**
   * Set user authentication data
   * @param {string} userId 
   * @param {string} tenantId 
   */
  setAuth(userId, tenantId) {
    this.userId = userId;
    this.tenantId = tenantId;
  }

  /**
   * Track an event
   * @param {string} eventType - Type of event
   * @param {Object} metadata - Additional event data
   */
  track(eventType, metadata = {}) {
    const event = {
      userId: this.userId,
      tenantId: this.tenantId,
      platform: this.platform,
      eventType: eventType,
      metadata: {
        url: window.location.href,
        timestamp: new Date().toISOString(),
        userAgent: navigator.userAgent,
        ...metadata
      }
    };

    this.eventQueue.push(event);

    // Flush immediately if queue is full
    if (this.eventQueue.length >= this.maxQueueSize) {
      this.flush();
    }

    console.log(`[Telemetry] ${eventType}:`, metadata);
  }

  /**
   * Track an error
   * @param {Error} error - Error object
   * @param {string} context - Where the error occurred
   * @param {Object} metadata - Additional context
   */
  trackError(error, context, metadata = {}) {
    this.track('ERROR', {
      errorMessage: error.message,
      errorStack: error.stack,
      context: context,
      ...metadata
    });
  }

  /**
   * Track automation events
   * @param {string} action - Action type (click, type, submit, etc.)
   * @param {Object} metadata - Action details
   */
  trackAutomation(action, metadata = {}) {
    this.track('AUTOMATION', {
      action: action,
      ...metadata
    });
  }

  /**
   * Track job interaction
   * @param {string} jobId 
   * @param {string} interactionType - view, apply, save, etc.
   * @param {Object} metadata 
   */
  trackJobInteraction(jobId, interactionType, metadata = {}) {
    this.track('JOB_INTERACTION', {
      jobId: jobId,
      interactionType: interactionType,
      ...metadata
    });
  }

  /**
   * Track form interaction
   * @param {string} formType - Type of form
   * @param {string} action - Action taken
   * @param {Object} metadata 
   */
  trackFormInteraction(formType, action, metadata = {}) {
    this.track('FORM_INTERACTION', {
      formType: formType,
      action: action,
      ...metadata
    });
  }

  /**
   * Track performance metrics
   * @param {string} metricName 
   * @param {number} value 
   * @param {string} unit 
   */
  trackPerformance(metricName, value, unit = 'ms') {
    this.track('PERFORMANCE', {
      metric: metricName,
      value: value,
      unit: unit
    });
  }

  /**
   * Flush events to backend
   */
  async flush() {
    if (this.eventQueue.length === 0) return;

    const events = [...this.eventQueue];
    this.eventQueue = [];

    try {
      // Get auth token from storage
      const token = await this.getAuthToken();
      
      const response = await fetch(this.apiEndpoint, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify({ events })
      });

      if (!response.ok) {
        throw new Error(`HTTP error! status: ${response.status}`);
      }

      console.log(`[Telemetry] Flushed ${events.length} events`);
    } catch (error) {
      console.error('[Telemetry] Failed to flush events:', error);
      // Re-add events to queue for retry
      this.eventQueue.unshift(...events);
      
      // Limit queue size to prevent memory issues
      if (this.eventQueue.length > this.maxQueueSize) {
        this.eventQueue = this.eventQueue.slice(-this.maxQueueSize);
      }
    }
  }

  /**
   * Get auth token from Chrome storage
   * @returns {Promise<string>}
   */
  async getAuthToken() {
    return new Promise((resolve) => {
      chrome.storage.local.get(['authToken'], (result) => {
        resolve(result.authToken || '');
      });
    });
  }

  /**
   * Start automatic flush interval
   */
  startFlushInterval() {
    setInterval(() => this.flush(), this.flushInterval);
  }

  /**
   * Stop telemetry service
   */
  stop() {
    this.flush();
  }
}

// Export for use in content scripts
if (typeof module !== 'undefined' && module.exports) {
  module.exports = TelemetryService;
}
