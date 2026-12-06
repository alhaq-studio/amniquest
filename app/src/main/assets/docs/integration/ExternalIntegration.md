# External Integrations

External Integrations let AmniQuest verify quests using built-in local mini-apps or custom HTML/JS views inside `ExtIntWebview`.

## Built-In Local Integrations

All built-in integrations run locally from bundled app assets with zero hidden server or token required:

- **Duolingo Lesson**: Verifies your daily Duolingo streak/XP directly against Duolingo's public profile endpoint.
- **GitHub Commits**: Counts your daily public `PushEvent` commits directly via the GitHub REST API.
- **Simple Pomodoro**: Runs a 100% offline Pomodoro timer with wall-clock background persistence.

## JavaScript Bridge (`WebAppInterface`)

- `WebAppInterface.onQuestCompleted()` — marks the current quest complete and awards coins/XP.
- `WebAppInterface.fetchDataWithoutCorsAsync(url, headersJson, callbackName)` — performs direct HTTP GET requests without CORS blocks.
- `WebAppInterface.isQuestCompleted()` — returns whether today's quest is already completed.
- `applyTheme(themeJson)` & `injectData(questJson)` — automatically called by AmniQuest when the page finishes loading.
