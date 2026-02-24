/**
 * API Client for CareerAgent Extension
 * Handles communication with backend services
 */

export class ExtensionAPI {
  constructor() {
    this.baseUrl = 'https://api.careeragent.ai';
    this.authToken = null;
    this.loadAuthToken();
  }

  /**
   * Load authentication token from storage
   */
  async loadAuthToken() {
    return new Promise((resolve) => {
      chrome.storage.local.get(['authToken'], (result) => {
        this.authToken = result.authToken;
        resolve();
      });
    });
  }

  /**
   * Make authenticated API request
   * @param {string} endpoint 
   * @param {Object} options 
   * @returns {Promise<any>}
   */
  async request(endpoint, options = {}) {
    const url = `${this.baseUrl}${endpoint}`;
    
    const headers = {
      'Content-Type': 'application/json',
      ...options.headers
    };

    if (this.authToken) {
      headers['Authorization'] = `Bearer ${this.authToken}`;
    }

    try {
      const response = await fetch(url, {
        ...options,
        headers
      });

      if (!response.ok) {
        throw new Error(`HTTP error! status: ${response.status}`);
      }

      return await response.json();
    } catch (error) {
      console.error('API request failed:', error);
      throw error;
    }
  }

  /**
   * Get user profile
   * @returns {Promise<Object>}
   */
  async getUserProfile() {
    return this.request('/api/v1/users/profile');
  }

  /**
   * Get user's primary resume
   * @returns {Promise<Object>}
   */
  async getPrimaryResume() {
    return this.request('/api/v1/resumes/primary');
  }

  /**
   * Check if already applied to job
   * @param {string} jobId 
   * @returns {Promise<boolean>}
   */
  async checkIfApplied(jobId) {
    try {
      const result = await this.request(`/api/v1/applications/check?jobId=${jobId}`);
      return result.applied;
    } catch (error) {
      console.error('Error checking application status:', error);
      return false;
    }
  }

  /**
   * Get match score for job
   * @param {Object} job 
   * @returns {Promise<Object>}
   */
  async getMatchScore(job) {
    try {
      const result = await this.request('/api/v1/matching/calculate', {
        method: 'POST',
        body: JSON.stringify({
          jobId: job.id,
          jobTitle: job.title,
          jobDescription: job.description,
          company: job.company,
          source: job.source
        })
      });
      return result;
    } catch (error) {
      console.error('Error getting match score:', error);
      return { score: 0, recommendation: false };
    }
  }

  /**
   * Log application
   * @param {Object} applicationData 
   * @returns {Promise<Object>}
   */
  async logApplication(applicationData) {
    return this.request('/api/v1/applications', {
      method: 'POST',
      body: JSON.stringify(applicationData)
    });
  }

  /**
   * Log event
   * @param {string} eventType 
   * @param {Object} metadata 
   * @returns {Promise<void>}
   */
  async logEvent(eventType, metadata) {
    try {
      await this.request('/api/v1/extension/events', {
        method: 'POST',
        body: JSON.stringify({
          eventType,
          metadata,
          timestamp: new Date().toISOString()
        })
      });
    } catch (error) {
      console.error('Error logging event:', error);
    }
  }

  /**
   * Get automation settings
   * @returns {Promise<Object>}
   */
  async getAutomationSettings() {
    return this.request('/api/v1/settings/automation');
  }

  /**
   * Update automation settings
   * @param {Object} settings 
   * @returns {Promise<Object>}
   */
  async updateAutomationSettings(settings) {
    return this.request('/api/v1/settings/automation', {
      method: 'PUT',
      body: JSON.stringify(settings)
    });
  }

  /**
   * Get daily stats from backend
   * @returns {Promise<Object>}
   */
  async getDailyStats() {
    try {
      return await this.request('/api/v1/applications/stats/today');
    } catch (error) {
      console.error('Error getting daily stats:', error);
      return { appliedToday: 0 };
    }
  }

  /**
   * Report CAPTCHA encounter
   * @param {Object} data 
   * @returns {Promise<void>}
   */
  async reportCaptcha(data) {
    await this.logEvent('CAPTCHA_DETECTED', data);
  }
}
