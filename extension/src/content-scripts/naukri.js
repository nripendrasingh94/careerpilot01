/**
 * Naukri Content Script for CareerAgent Extension
 * Handles job scraping, form filling, and automation on Naukri.com
 */

(async () => {
  // Load selector configuration
  const config = await loadSelectors('naukri');
  const domUtils = new DOMUtils();
  const telemetry = new TelemetryService();

  // Track page load
  telemetry.track('PAGE_LOAD', { 
    url: window.location.href,
    pageType: detectPageType()
  });

  /**
   * Detect current Naukri page type
   * @returns {string}
   */
  function detectPageType() {
    const url = window.location.href;
    if (url.includes('/jobs')) return 'job_search';
    if (url.includes('/job-listings')) return 'job_details';
    return 'other';
  }

  /**
   * Load selector configuration from JSON
   * @param {string} platform 
   * @returns {Promise<Object>}
   */
  async function loadSelectors(platform) {
    try {
      const response = await fetch(chrome.runtime.getURL(`src/selectors/${platform}.json`));
      return await response.json();
    } catch (error) {
      console.error('Failed to load selectors:', error);
      telemetry.trackError(error, 'load_selectors');
      return {};
    }
  }

  /**
   * Extract job data from job cards
   * @returns {Array<Object>}
   */
  function extractJobsFromPage() {
    const jobs = [];
    const selectors = config.selectors?.jobSearch;
    
    if (!selectors) return jobs;

    const jobCards = document.querySelectorAll(selectors.jobCard);
    
    jobCards.forEach((card, index) => {
      try {
        const jobId = card.getAttribute(selectors.jobIdAttribute) || 
                     card.getAttribute('data-job-id') ||
                     `job-${index}`;
        
        const titleEl = card.querySelector(selectors.jobTitle);
        const companyEl = card.querySelector(selectors.companyName);
        const locationEl = card.querySelector(selectors.location);
        const experienceEl = card.querySelector(selectors.experience);
        const salaryEl = card.querySelector(selectors.salary);
        const linkEl = card.querySelector(selectors.jobTitleLink);

        const job = {
          id: jobId,
          title: titleEl?.textContent?.trim() || '',
          company: companyEl?.textContent?.trim() || '',
          location: locationEl?.textContent?.trim() || '',
          experience: experienceEl?.textContent?.trim() || '',
          salary: salaryEl?.textContent?.trim() || '',
          url: linkEl?.href || window.location.href,
          source: 'naukri',
          platformId: jobId,
          extractedAt: new Date().toISOString()
        };

        if (job.title && job.company) {
          jobs.push(job);
        }
      } catch (error) {
        console.error('Error extracting job:', error);
        telemetry.trackError(error, 'extract_job', { jobIndex: index });
      }
    });

    telemetry.track('JOBS_EXTRACTED', { count: jobs.length });
    return jobs;
  }

  /**
   * Extract detailed job information from job view page
   * @returns {Object|null}
   */
  function extractJobDetails() {
    const selectors = config.selectors?.jobDetails;
    if (!selectors) return null;

    try {
      const job = {
        id: extractJobIdFromUrl(),
        title: domUtils.getText(selectors.title),
        company: domUtils.getText(selectors.company),
        location: domUtils.getText(selectors.location),
        experience: domUtils.getText(selectors.experience),
        salary: domUtils.getText(selectors.salary),
        description: domUtils.getText(selectors.description),
        url: window.location.href,
        source: 'naukri',
        extractedAt: new Date().toISOString()
      };

      telemetry.track('JOB_DETAILS_EXTRACTED', { jobId: job.id });
      return job;
    } catch (error) {
      console.error('Error extracting job details:', error);
      telemetry.trackError(error, 'extract_job_details');
      return null;
    }
  }

  /**
   * Extract job ID from URL
   * @returns {string}
   */
  function extractJobIdFromUrl() {
    const patterns = config.patterns;
    if (patterns?.jobId) {
      const match = window.location.href.match(new RegExp(patterns.jobId));
      return match ? match[1] : '';
    }
    return '';
  }

  /**
   * Check if Apply button is present
   * @returns {boolean}
   */
  function isApplyAvailable() {
    const selectors = config.selectors?.jobDetails;
    if (!selectors) return false;

    const applyButton = document.querySelector(selectors.applyButton);
    const alreadyApplied = document.querySelector(selectors.alreadyApplied);

    return !!applyButton && !alreadyApplied;
  }

  /**
   * Click Apply button
   * @returns {Promise<boolean>}
   */
  async function clickApply() {
    const selectors = config.selectors?.jobDetails;
    if (!selectors) return false;

    try {
      const clicked = await domUtils.clickElement(selectors.applyButton);
      if (clicked) {
        telemetry.trackAutomation('CLICK_APPLY', { 
          jobId: extractJobIdFromUrl() 
        });
      }
      return clicked;
    } catch (error) {
      console.error('Failed to click Apply:', error);
      telemetry.trackError(error, 'click_apply');
      return false;
    }
  }

  /**
   * Check for CAPTCHA
   * @returns {boolean}
   */
  function isCaptchaPresent() {
    const captchaSelectors = [
      '.captcha',
      '[class*="captcha"]',
      'iframe[src*="captcha"]',
      'iframe[src*="recaptcha"]'
    ];

    return captchaSelectors.some(selector => 
      document.querySelector(selector) !== null
    );
  }

  /**
   * Monitor for new job listings
   */
  function monitorJobListings() {
    const pageType = detectPageType();
    
    if (pageType === 'job_search') {
      domUtils.observeDOM('jobListings', (mutations) => {
        const hasNewJobs = mutations.some(mutation => 
          Array.from(mutation.addedNodes).some(node => 
            node.nodeType === 1 && 
            node.matches?.(config.selectors?.jobSearch?.jobCard)
          )
        );

        if (hasNewJobs) {
          const jobs = extractJobsFromPage();
          chrome.runtime.sendMessage({
            type: 'JOBS_DISCOVERED',
            data: jobs
          });
        }
      });
    }
  }

  // Listen for messages from popup/background
  chrome.runtime.onMessage.addListener((request, sender, sendResponse) => {
    (async () => {
      try {
        switch (request.type) {
          case 'EXTRACT_JOBS':
            const jobs = extractJobsFromPage();
            sendResponse({ success: true, jobs });
            break;

          case 'EXTRACT_JOB_DETAILS':
            const details = extractJobDetails();
            sendResponse({ success: true, job: details });
            break;

          case 'CHECK_APPLY':
            const available = isApplyAvailable();
            sendResponse({ success: true, available });
            break;

          case 'CLICK_APPLY':
            const clicked = await clickApply();
            sendResponse({ success: clicked });
            break;

          case 'CHECK_CAPTCHA':
            const captchaPresent = isCaptchaPresent();
            sendResponse({ success: true, captchaPresent });
            break;

          default:
            sendResponse({ success: false, error: 'Unknown command' });
        }
      } catch (error) {
        console.error('Error handling message:', error);
        telemetry.trackError(error, 'message_handler', { requestType: request.type });
        sendResponse({ success: false, error: error.message });
      }
    })();

    return true;
  });

  // Initialize
  monitorJobListings();

  console.log('CareerAgent: Naukri content script loaded');
})();
