/**
 * Popup Script for CareerAgent Extension
 * Handles UI interactions and displays automation status
 */

document.addEventListener('DOMContentLoaded', () => {
  // Elements
  const startBtn = document.getElementById('startBtn');
  const stopBtn = document.getElementById('stopBtn');
  const emergencyStopBtn = document.getElementById('emergencyStopBtn');
  const statusIndicator = document.getElementById('statusIndicator');
  const appliedTodayEl = document.getElementById('appliedToday');
  const remainingTodayEl = document.getElementById('remainingToday');
  const queueLengthEl = document.getElementById('queueLength');
  const matchScoreSlider = document.getElementById('matchScoreSlider');
  const matchScoreValue = document.getElementById('matchScoreValue');
  const activityList = document.getElementById('activityList');

  // State
  let isRunning = false;

  // Initialize
  initialize();

  async function initialize() {
    await updateStatus();
    await loadSettings();
    setupEventListeners();
    
    // Refresh status every 2 seconds
    setInterval(updateStatus, 2000);
  }

  function setupEventListeners() {
    // Start button
    startBtn.addEventListener('click', async () => {
      try {
        const config = {
          preferences: {
            minMatchScore: parseInt(matchScoreSlider.value),
            linkedinEnabled: document.getElementById('linkedinEnabled').checked,
            naukriEnabled: document.getElementById('naukriEnabled').checked
          }
        };

        const response = await chrome.runtime.sendMessage({
          type: 'START_AUTOMATION',
          config: config
        });

        if (response.success) {
          isRunning = true;
          updateUI();
          addActivity('Automation started', 'success');
        } else {
          addActivity('Failed to start automation', 'error');
        }
      } catch (error) {
        console.error('Error starting automation:', error);
        addActivity('Error: ' + error.message, 'error');
      }
    });

    // Stop button
    stopBtn.addEventListener('click', async () => {
      try {
        await chrome.runtime.sendMessage({ type: 'STOP_AUTOMATION' });
        isRunning = false;
        updateUI();
        addActivity('Automation stopped', 'success');
      } catch (error) {
        console.error('Error stopping automation:', error);
      }
    });

    // Emergency stop button
    emergencyStopBtn.addEventListener('click', async () => {
      try {
        await chrome.runtime.sendMessage({ type: 'EMERGENCY_STOP' });
        isRunning = false;
        updateUI();
        addActivity('EMERGENCY STOP triggered!', 'error');
      } catch (error) {
        console.error('Error emergency stop:', error);
      }
    });

    // Match score slider
    matchScoreSlider.addEventListener('input', (e) => {
      matchScoreValue.textContent = e.target.value;
    });

    // Settings link
    document.getElementById('settingsLink').addEventListener('click', (e) => {
      e.preventDefault();
      chrome.tabs.create({ url: 'https://app.careeragent.ai/settings' });
    });

    // Help link
    document.getElementById('helpLink').addEventListener('click', (e) => {
      e.preventDefault();
      chrome.tabs.create({ url: 'https://careeragent.ai/help' });
    });
  }

  async function updateStatus() {
    try {
      const response = await chrome.runtime.sendMessage({ type: 'GET_STATUS' });
      
      if (response.success) {
        const status = response.status;
        isRunning = status.isRunning;
        
        // Update stats
        appliedTodayEl.textContent = status.appliedToday;
        remainingTodayEl.textContent = status.remainingToday;
        queueLengthEl.textContent = status.queueLength;

        // Update status indicator
        updateStatusIndicator(status);

        // Update UI
        updateUI();
      }
    } catch (error) {
      console.error('Error updating status:', error);
    }
  }

  function updateStatusIndicator(status) {
    const dot = statusIndicator.querySelector('.status-dot');
    const text = statusIndicator.querySelector('.status-text');

    dot.className = 'status-dot';
    
    if (status.isRunning) {
      dot.classList.add('running');
      text.textContent = `Running (${status.queueLength} in queue)`;
    } else if (status.appliedToday >= 20) {
      dot.classList.add('error');
      text.textContent = 'Daily limit reached';
    } else {
      dot.classList.add('idle');
      text.textContent = 'Ready';
    }
  }

  function updateUI() {
    if (isRunning) {
      startBtn.disabled = true;
      stopBtn.disabled = false;
      emergencyStopBtn.disabled = false;
    } else {
      startBtn.disabled = false;
      stopBtn.disabled = true;
      emergencyStopBtn.disabled = true;
    }
  }

  async function loadSettings() {
    try {
      const result = await chrome.storage.local.get(['settings']);
      if (result.settings) {
        const settings = result.settings;
        document.getElementById('linkedinEnabled').checked = settings.linkedinEnabled !== false;
        document.getElementById('naukriEnabled').checked = settings.naukriEnabled !== false;
        matchScoreSlider.value = settings.minMatchScore || 70;
        matchScoreValue.textContent = matchScoreSlider.value;
      }
    } catch (error) {
      console.error('Error loading settings:', error);
    }
  }

  function addActivity(message, type = '') {
    const item = document.createElement('div');
    item.className = `activity-item ${type}`;
    item.textContent = `${new Date().toLocaleTimeString()} - ${message}`;

    // Remove empty message if present
    const emptyMsg = activityList.querySelector('.empty');
    if (emptyMsg) {
      emptyMsg.remove();
    }

    // Add new item at top
    activityList.insertBefore(item, activityList.firstChild);

    // Keep only last 10 items
    while (activityList.children.length > 10) {
      activityList.removeChild(activityList.lastChild);
    }
  }

  // Listen for messages from background script
  chrome.runtime.onMessage.addListener((request, sender, sendResponse) => {
    if (request.type === 'ACTIVITY_UPDATE') {
      addActivity(request.message, request.messageType);
    }
    sendResponse({ received: true });
    return true;
  });
});
