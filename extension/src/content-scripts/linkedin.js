/**
 * LinkedIn Content Script for CareerAgent Extension
 * Handles job scraping, form filling, and automation on LinkedIn
 */

(async () => {
  // Load selector configuration
  const config = await loadSelectors('linkedin');
  const domUtils = new DOMUtils();
  const telemetry = new TelemetryService();

  // Track page load
  telemetry.track('PAGE_LOAD', { 
    url: window.location.href,
    pageType: detectPageType()
  });

  /**
   * Detect current LinkedIn page type
   * @returns {string}
   */
  function detectPageType() {
    const url = window.location.href;
    if (url.includes('/jobs/search')) return 'job_search';
    if (url.includes('/jobs/view')) return 'job_details';
    if (url.includes('/jobs/collections')) return 'job_collections';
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
        const linkEl = card.querySelector(selectors.jobTitleLink);

        const job = {
          id: jobId,
          title: titleEl?.textContent?.trim() || '',
          company: companyEl?.textContent?.trim() || '',
          location: locationEl?.textContent?.trim() || '',
          url: linkEl?.href || window.location.href,
          source: 'linkedin',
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
      const descriptionEl = document.querySelector(selectors.description);
      const descriptionText = document.querySelector(selectors.descriptionText);
      
      const job = {
        id: extractJobIdFromUrl(),
        title: domUtils.getText(selectors.title),
        company: domUtils.getText(selectors.company),
        location: domUtils.getText(selectors.location),
        description: descriptionText?.textContent?.trim() || 
                    descriptionEl?.textContent?.trim() || '',
        url: window.location.href,
        source: 'linkedin',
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
   * Check if Easy Apply button is present
   * @returns {boolean}
   */
  function isEasyApplyAvailable() {
    const selectors = config.selectors?.jobDetails;
    if (!selectors) return false;

    const applyButton = document.querySelector(selectors.applyButton);
    const alreadyApplied = document.querySelector(selectors.alreadyApplied);

    return !!applyButton && !alreadyApplied;
  }

  /**
   * Click Easy Apply button
   * @returns {Promise<boolean>}
   */
  async function clickEasyApply() {
    const selectors = config.selectors?.jobDetails;
    if (!selectors) return false;

    try {
      const clicked = await domUtils.clickElement(selectors.applyButton);
      if (clicked) {
        telemetry.trackAutomation('CLICK_EASY_APPLY', { 
          jobId: extractJobIdFromUrl() 
        });
      }
      return clicked;
    } catch (error) {
      console.error('Failed to click Easy Apply:', error);
      telemetry.trackError(error, 'click_easy_apply');
      return false;
    }
  }

  /**
   * Fill application form
   * @param {Object} userData - User profile data
   * @returns {Promise<boolean>}
   */
  async function fillApplicationForm(userData) {
    const selectors = config.selectors?.applicationForm;
    const formSelectors = config.selectors?.formFields;
    
    if (!selectors || !formSelectors) return false;

    try {
      // Wait for modal to appear
      await domUtils.waitForElement(selectors.modal, 5000);
      
      telemetry.trackFormInteraction('application', 'start', {
        jobId: extractJobIdFromUrl()
      });

      // Fill contact info fields
      if (userData.firstName) {
        await fillTextField('First Name', userData.firstName);
      }
      if (userData.lastName) {
        await fillTextField('Last Name', userData.lastName);
      }
      if (userData.email) {
        await fillTextField('Email', userData.email);
      }
      if (userData.phone) {
        await fillTextField('Phone', userData.phone);
      }

      telemetry.trackFormInteraction('application', 'filled', {
        jobId: extractJobIdFromUrl()
      });

      return true;
    } catch (error) {
      console.error('Error filling application form:', error);
      telemetry.trackError(error, 'fill_application_form');
      return false;
    }
  }

  /**
   * Fill a text field by label
   * @param {string} labelText 
   * @param {string} value 
   */
  async function fillTextField(labelText, value) {
    try {
      // Find label containing the text
      const labels = document.querySelectorAll('label');
      let targetInput = null;

      for (const label of labels) {
        if (label.textContent.toLowerCase().includes(labelText.toLowerCase())) {
          // Try to find associated input
          const inputId = label.getAttribute('for');
          if (inputId) {
            targetInput = document.getElementById(inputId);
          } else {
            // Look for input within label
            targetInput = label.querySelector('input, textarea');
          }
          break;
        }
      }

      if (targetInput) {
        await domUtils.typeText(`#${targetInput.id}`, value);
      }
    } catch (error) {
      console.warn(`Failed to fill field ${labelText}:`, error);
    }
  }

  /**
   * Submit application
   * @returns {Promise<boolean>}
   */
  async function submitApplication() {
    const selectors = config.selectors?.applicationForm;
    if (!selectors) return false;

    try {
      // Check if we're on the review step
      const reviewButton = document.querySelector(selectors.reviewButton);
      if (reviewButton) {
        await domUtils.clickElement(selectors.reviewButton);
        await domUtils.delay(1000);
      }

      // Submit application
      const submitted = await domUtils.clickElement(selectors.submitButton);
      
      if (submitted) {
        telemetry.trackAutomation('SUBMIT_APPLICATION', {
          jobId: extractJobIdFromUrl(),
          platform: 'linkedin'
        });
      }

      return submitted;
    } catch (error) {
      console.error('Failed to submit application:', error);
      telemetry.trackError(error, 'submit_application');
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
        // Check if new jobs were added
        const hasNewJobs = mutations.some(mutation => 
          Array.from(mutation.addedNodes).some(node => 
            node.nodeType === 1 && 
            node.matches?.(config.selectors?.jobSearch?.jobCard)
          )
        );

        if (hasNewJobs) {
          const jobs = extractJobsFromPage();
          // Send jobs to background script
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

          case 'CHECK_EASY_APPLY':
            const available = isEasyApplyAvailable();
            sendResponse({ success: true, available });
            break;

          case 'CLICK_EASY_APPLY':
            const clicked = await clickEasyApply();
            sendResponse({ success: clicked });
            break;

          case 'FILL_APPLICATION':
            const filled = await fillApplicationForm(request.userData);
            sendResponse({ success: filled });
            break;

          case 'SUBMIT_APPLICATION':
            const submitted = await submitApplication();
            sendResponse({ success: submitted });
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

    return true; // Keep channel open for async
  });

  // Initialize
  monitorJobListings();

  console.log('CareerAgent: LinkedIn content script loaded');
})();
