/**
 * Automation Controller for CareerAgent Extension
 * Manages the automation workflow and state machine
 */

export class AutomationController {
  constructor() {
    this.state = 'IDLE'; // IDLE, DISCOVERING, APPLYING, PAUSED, ERROR
    this.currentJob = null;
    this.queue = [];
    this.processedJobs = new Set();
    this.errors = [];
  }

  /**
   * Get current state
   * @returns {string}
   */
  getState() {
    return this.state;
  }

  /**
   * Set state
   * @param {string} newState 
   */
  setState(newState) {
    console.log(`Automation state: ${this.state} -> ${newState}`);
    this.state = newState;
  }

  /**
   * Add jobs to queue
   * @param {Array} jobs 
   */
  addToQueue(jobs) {
    for (const job of jobs) {
      if (!this.processedJobs.has(job.id)) {
        this.queue.push(job);
        this.processedJobs.add(job.id);
      }
    }
    
    // Sort by priority (match score)
    this.queue.sort((a, b) => (b.priority || 0) - (a.priority || 0));
  }

  /**
   * Get next job from queue
   * @returns {Object|null}
   */
  getNextJob() {
    return this.queue.shift() || null;
  }

  /**
   * Get queue length
   * @returns {number}
   */
  getQueueLength() {
    return this.queue.length;
  }

  /**
   * Set current job
   * @param {Object} job 
   */
  setCurrentJob(job) {
    this.currentJob = job;
  }

  /**
   * Get current job
   * @returns {Object|null}
   */
  getCurrentJob() {
    return this.currentJob;
  }

  /**
   * Clear current job
   */
  clearCurrentJob() {
    this.currentJob = null;
  }

  /**
   * Add error
   * @param {Error} error 
   * @param {Object} context 
   */
  addError(error, context = {}) {
    this.errors.push({
      error: error.message,
      stack: error.stack,
      context,
      timestamp: new Date().toISOString()
    });

    // Keep only last 50 errors
    if (this.errors.length > 50) {
      this.errors = this.errors.slice(-50);
    }
  }

  /**
   * Get errors
   * @returns {Array}
   */
  getErrors() {
    return this.errors;
  }

  /**
   * Clear errors
   */
  clearErrors() {
    this.errors = [];
  }

  /**
   * Check if job was already processed
   * @param {string} jobId 
   * @returns {boolean}
   */
  isProcessed(jobId) {
    return this.processedJobs.has(jobId);
  }

  /**
   * Mark job as processed
   * @param {string} jobId 
   */
  markProcessed(jobId) {
    this.processedJobs.add(jobId);
  }

  /**
   * Reset controller
   */
  reset() {
    this.state = 'IDLE';
    this.currentJob = null;
    this.queue = [];
    this.processedJobs.clear();
    this.errors = [];
  }

  /**
   * Get statistics
   * @returns {Object}
   */
  getStats() {
    return {
      state: this.state,
      queueLength: this.queue.length,
      processedCount: this.processedJobs.size,
      errorCount: this.errors.length,
      currentJob: this.currentJob
    };
  }
}
