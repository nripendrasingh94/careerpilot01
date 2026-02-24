/**
 * Background Service Worker for CareerAgent Extension
 * Manages automation workflow, safety controls, and backend communication
 */

import { AutomationController } from './automation-controller.js';
import { SafetyManager } from './safety-manager.js';
import { ExtensionAPI } from './api-client.js';

// Initialize services
const automationController = new AutomationController();
const safetyManager = new SafetyManager();
const apiClient = new ExtensionAPI();

// State management
let isAutomationRunning = false;
let shouldStopAutomation = false;
let automationQueue = [];
let dailyStats = {
  appliedToday: 0,
  lastResetDate: new Date().toDateString()
};

// Load state from storage
chrome.storage.local.get(['dailyStats', 'isAutomationRunning'], (result) => {
  if (result.dailyStats) {
    dailyStats = result.dailyStats;
    // Reset if it's a new day
    if (dailyStats.lastResetDate !== new Date().toDateString()) {
      dailyStats.appliedToday = 0;
      dailyStats.lastResetDate = new Date().toDateString();
      chrome.storage.local.set({ dailyStats });
    }
  }
  if (result.isAutomationRunning) {
    isAutomationRunning = result.isAutomationRunning;
  }
});

/**
 * Handle messages from content scripts and popup
 */
chrome.runtime.onMessage.addListener((request, sender, sendResponse) => {
  (async () => {
    try {
      switch (request.type) {
        case 'START_AUTOMATION':
          const startResult = await startAutomation(request.config);
          sendResponse({ success: startResult });
          break;

        case 'STOP_AUTOMATION':
          await stopAutomation();
          sendResponse({ success: true });
          break;

        case 'GET_STATUS':
          const status = await getAutomationStatus();
          sendResponse({ success: true, status });
          break;

        case 'JOBS_DISCOVERED':
          await handleDiscoveredJobs(request.data);
          sendResponse({ success: true });
          break;

        case 'APPLICATION_COMPLETED':
          await handleApplicationCompleted(request.data);
          sendResponse({ success: true });
          break;

        case 'APPLICATION_FAILED':
          await handleApplicationFailed(request.data);
          sendResponse({ success: true });
          break;

        case 'GET_DAILY_STATS':
          sendResponse({ success: true, stats: dailyStats });
          break;

        case 'EMERGENCY_STOP':
          await emergencyStop();
          sendResponse({ success: true });
          break;

        default:
          sendResponse({ success: false, error: 'Unknown command' });
      }
    } catch (error) {
      console.error('Background script error:', error);
      sendResponse({ success: false, error: error.message });
    }
  })();

  return true; // Keep channel open for async
});

/**
 * Start automation workflow
 * @param {Object} config - Automation configuration
 * @returns {Promise<boolean>}
 */
async function startAutomation(config) {
  if (isAutomationRunning) {
    console.log('Automation already running');
    return false;
  }

  // Check safety limits
  const safetyCheck = await safetyManager.checkSafetyLimits();
  if (!safetyCheck.allowed) {
    console.warn('Safety check failed:', safetyCheck.reason);
    await notifyUser('Automation Blocked', safetyCheck.reason);
    return false;
  }

  isAutomationRunning = true;
  shouldStopAutomation = false;
  await chrome.storage.local.set({ isAutomationRunning: true });

  // Get user profile and preferences
  const userProfile = await apiClient.getUserProfile();
  const preferences = config.preferences || {};

  console.log('Starting automation with config:', config);

  // Start job discovery on active tab
  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
  if (tab) {
    await chrome.tabs.sendMessage(tab.id, {
      type: 'START_JOB_DISCOVERY',
      preferences: preferences
    });
  }

  await notifyUser('Automation Started', 'CareerAgent is now searching for jobs...');
  return true;
}

/**
 * Stop automation gracefully
 */
async function stopAutomation() {
  console.log('Stopping automation...');
  isAutomationRunning = false;
  shouldStopAutomation = true;
  await chrome.storage.local.set({ isAutomationRunning: false });
  
  // Notify all tabs to stop
  const tabs = await chrome.tabs.query({});
  for (const tab of tabs) {
    try {
      await chrome.tabs.sendMessage(tab.id, { type: 'STOP_AUTOMATION' });
    } catch (e) {
      // Tab might not have content script
    }
  }
}

/**
 * Emergency stop - immediate halt
 */
async function emergencyStop() {
  console.log('EMERGENCY STOP triggered!');
  isAutomationRunning = false;
  shouldStopAutomation = true;
  automationQueue = [];
  await chrome.storage.local.set({ isAutomationRunning: false });
  
  await notifyUser('Emergency Stop', 'All automation has been halted immediately.');
}

/**
 * Handle discovered jobs
 * @param {Array} jobs 
 */
async function handleDiscoveredJobs(jobs) {
  if (!isAutomationRunning || shouldStopAutomation) return;

  console.log(`Discovered ${jobs.length} jobs`);

  // Filter and score jobs
  for (const job of jobs) {
    // Check if already applied
    const alreadyApplied = await apiClient.checkIfApplied(job.id);
    if (alreadyApplied) {
      console.log(`Skipping already applied job: ${job.id}`);
      continue;
    }

    // Get match score from backend
    const matchResult = await apiClient.getMatchScore(job);
    
    if (matchResult.score >= 70 && matchResult.recommendation) {
      // Add to queue with priority based on score
      job.priority = matchResult.score;
      job.matchDetails = matchResult;
      automationQueue.push(job);
    }
  }

  // Sort by priority (highest first)
  automationQueue.sort((a, b) => b.priority - a.priority);

  // Process queue
  await processAutomationQueue();
}

/**
 * Process automation queue
 */
async function processAutomationQueue() {
  while (automationQueue.length > 0 && isAutomationRunning && !shouldStopAutomation) {
    // Check daily limit
    if (dailyStats.appliedToday >= 20) {
      console.log('Daily application limit reached');
      await notifyUser('Daily Limit Reached', 'You have reached the maximum of 20 applications for today.');
      await stopAutomation();
      break;
    }

    // Check safety limits
    const safetyCheck = await safetyManager.checkSafetyLimits();
    if (!safetyCheck.allowed) {
      console.warn('Safety limit reached:', safetyCheck.reason);
      await stopAutomation();
      break;
    }

    const job = automationQueue.shift();
    
    try {
      await applyToJob(job);
      
      // Update stats
      dailyStats.appliedToday++;
      await chrome.storage.local.set({ dailyStats });

      // Random delay between applications (5-15 seconds)
      const delay = Math.floor(Math.random() * 10000) + 5000;
      await sleep(delay);

    } catch (error) {
      console.error(`Failed to apply to job ${job.id}:`, error);
      await apiClient.logEvent('APPLICATION_ERROR', {
        jobId: job.id,
        error: error.message
      });
    }
  }
}

/**
 * Apply to a single job
 * @param {Object} job 
 */
async function applyToJob(job) {
  console.log(`Applying to job: ${job.title} at ${job.company}`);

  // Open job in new tab
  const tab = await chrome.tabs.create({ 
    url: job.url, 
    active: false 
  });

  // Wait for page load
  await sleep(3000);

  try {
    // Check if Easy Apply/Apply is available
    const platform = job.source;
    const checkResult = await chrome.tabs.sendMessage(tab.id, {
      type: platform === 'linkedin' ? 'CHECK_EASY_APPLY' : 'CHECK_APPLY'
    });

    if (!checkResult.available) {
      console.log(`Apply not available for job: ${job.id}`);
      await chrome.tabs.remove(tab.id);
      return;
    }

    // Click apply button
    const clickResult = await chrome.tabs.sendMessage(tab.id, {
      type: platform === 'linkedin' ? 'CLICK_EASY_APPLY' : 'CLICK_APPLY'
    });

    if (!clickResult.success) {
      throw new Error('Failed to click apply button');
    }

    // Wait for form to load
    await sleep(2000);

    // Fill application form (if needed)
    const userProfile = await apiClient.getUserProfile();
    await chrome.tabs.sendMessage(tab.id, {
      type: 'FILL_APPLICATION',
      userData: userProfile
    });

    // Submit application
    const submitResult = await chrome.tabs.sendMessage(tab.id, {
      type: 'SUBMIT_APPLICATION'
    });

    if (submitResult.success) {
      // Log successful application
      await apiClient.logApplication({
        jobId: job.id,
        jobTitle: job.title,
        company: job.company,
        platform: platform,
        matchScore: job.priority,
        appliedAt: new Date().toISOString()
      });

      console.log(`Successfully applied to: ${job.title}`);
    } else {
      throw new Error('Failed to submit application');
    }

    // Close tab
    await chrome.tabs.remove(tab.id);

  } catch (error) {
    await chrome.tabs.remove(tab.id).catch(() => {});
    throw error;
  }
}

/**
 * Handle completed application
 * @param {Object} data 
 */
async function handleApplicationCompleted(data) {
  console.log('Application completed:', data);
  
  await apiClient.logApplication({
    ...data,
    status: 'completed',
    completedAt: new Date().toISOString()
  });
}

/**
 * Handle failed application
 * @param {Object} data 
 */
async function handleApplicationFailed(data) {
  console.error('Application failed:', data);
  
  await apiClient.logEvent('APPLICATION_FAILED', {
    ...data,
    failedAt: new Date().toISOString()
  });
}

/**
 * Get current automation status
 * @returns {Object}
 */
async function getAutomationStatus() {
  return {
    isRunning: isAutomationRunning,
    queueLength: automationQueue.length,
    appliedToday: dailyStats.appliedToday,
    dailyLimit: 20,
    remainingToday: Math.max(0, 20 - dailyStats.appliedToday)
  };
}

/**
 * Show notification to user
 * @param {string} title 
 * @param {string} message 
 */
async function notifyUser(title, message) {
  await chrome.notifications.create({
    type: 'basic',
    iconUrl: 'assets/icon128.png',
    title: title,
    message: message
  });
}

/**
 * Sleep utility
 * @param {number} ms 
 * @returns {Promise<void>}
 */
function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms));
}

// Alarm to reset daily stats at midnight
chrome.alarms.create('resetDailyStats', {
  when: getNextMidnight(),
  periodInMinutes: 1440 // Daily
});

chrome.alarms.onAlarm.addListener((alarm) => {
  if (alarm.name === 'resetDailyStats') {
    dailyStats.appliedToday = 0;
    dailyStats.lastResetDate = new Date().toDateString();
    chrome.storage.local.set({ dailyStats });
    console.log('Daily stats reset');
  }
});

function getNextMidnight() {
  const now = new Date();
  const midnight = new Date(now);
  midnight.setHours(24, 0, 0, 0);
  return midnight.getTime();
}

console.log('CareerAgent: Background service worker loaded');
