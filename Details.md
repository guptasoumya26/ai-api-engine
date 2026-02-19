# AI API Engine — Module & Class Reference

> This document explains **every class in the project** in plain language.
> Written for Java beginners — no prior knowledge of REST Assured, Swing, or OpenAI APIs assumed.

---

## How to Read This Document

Each section covers one Java file. For every file you will find:

- **What it is** — one-sentence summary
- **Why it exists** — the problem it solves
- **Key fields** — the important variables and what they hold
- **Key methods** — what each method does
- **How it connects** — which other classes use it or are used by it

---

## Package Map

```
com.aiapi.engine
│
├── Main.java                        ← the program starts here
│
├── model/      (data containers — just hold information, no logic)
│   ├── ApiRequest.java
│   ├── ApiResponse.java
│   ├── ApiDependency.java
│   ├── ExecutionReport.java
│   └── AppSettings.java
│
├── service/    (business logic — where the real work happens)
│   ├── StorageService.java
│   ├── ApiExecutorService.java
│   ├── LLMService.java
│   ├── PostmanImportService.java
│   ├── ReportService.java
│   └── TokenBudgetService.java
│
└── ui/         (everything the user sees and clicks)
    ├── MainFrame.java
    ├── SplashScreen.java
    ├── panels/
    │   ├── ApiListPanel.java
    │   ├── ApiEditorPanel.java
    │   ├── ResponsePanel.java
    │   ├── ChatPanel.java
    │   └── ReportPanel.java
    └── dialogs/
        ├── DependencyDialog.java
        ├── ImportDialog.java
        └── SettingsDialog.java
```

---

---

# Entry Point

---

## `Main.java`

**What it is:** The class with the `main()` method — the very first code Java runs when you launch the app.

**Why it exists:** Swing apps need careful startup sequencing. The main method ensures:
1. The splash screen appears first (before any slow work).
2. Settings are loaded from disk / properties file.
3. The visual theme (FlatLaf) is installed before any window is drawn.
4. The main window is created **on the Event Dispatch Thread (EDT)** — Swing's rule for UI changes.

**What is the EDT?**
Swing is not thread-safe. All changes to the screen must happen on a special thread called the EDT. `SwingUtilities.invokeLater()` and `SwingUtilities.invokeAndWait()` are the tools used to schedule work on it.

**Key methods:**

| Method | What it does |
|---|---|
| `main(String[] args)` | Orchestrates the startup sequence: splash → load settings → theme → await button click → launch |
| `seedSettingsFromProperties()` | Reads `application.properties` from the JAR classpath. Only writes the API key to disk if none is already stored (respects user edits). |
| `applyTheme()` | Calls `FlatDarculaLaf.setup()` or `FlatLightLaf.setup()` based on the saved theme setting, then fine-tunes button/scrollbar rounding via `UIManager`. |

**Startup sequence in plain English:**
```
1. Show splash screen on screen (EDT)
2. Load API key and settings from file (main thread)
3. Apply FlatLaf dark/light theme (EDT)
4. Show "Start Application" button on splash
5. WAIT here until user clicks the button
6. Close splash → open main window (EDT)
```

**Connects to:** `SplashScreen`, `MainFrame`, `StorageService`, `AppSettings`, `FlatDarculaLaf/FlatLightLaf`

---

---

# Model Classes (`model/`)

> Think of model classes like **forms**. A form for a customer has fields: name, address, phone. Model classes are the same — they just hold data, no logic. In Java these are called **POJOs** (Plain Old Java Objects).

---

## `ApiRequest.java`

**What it is:** A data container that represents **one saved API** in the application.

**Why it exists:** Every API the user creates needs to store all its settings somewhere. This class is that "somewhere". When saved to disk it becomes one entry in `apis.json`.

**Key fields:**

| Field | Type | What it holds |
|---|---|---|
| `id` | `String` | A unique UUID auto-generated on creation. Used as a stable identifier. |
| `name` | `String` | Display name the user gives the API (e.g. "Get Customer") |
| `url` | `String` | The full endpoint URL |
| `method` | `String` | "GET", "POST", "PUT", "DELETE", etc. |
| `headers` | `Map<String,String>` | Key→value pairs for request headers |
| `queryParams` | `Map<String,String>` | Key→value pairs for URL query parameters |
| `body` | `String` | Raw JSON (or other) body text |
| `collectionName` | `String` | Which collection/folder this API belongs to (for grouping in the sidebar) |
| `dependencies` | `List<ApiDependency>` | Parent APIs whose response feeds into this API |
| `createdAt`, `updatedAt` | `String` | Timestamp strings for record-keeping |

**Key method:**

| Method | What it does |
|---|---|
| `deepCopy()` | Creates a completely independent copy of this API. Used by the LLM service to apply temporary overrides without touching the original. Like photocopying a form and writing on the copy. |

**Connects to:** `ApiDependency` (stored inside it), `StorageService` (persists it), `ApiExecutorService` (executes it), `ApiEditorPanel` (displays/edits it)

---

## `ApiResponse.java`

**What it is:** A data container that holds the **result of one HTTP call**.

**Why it exists:** After an API runs, the app needs to remember what came back — status code, body, timing, etc. — both to show the user and to store in reports.

**Key fields:**

| Field | Type | What it holds |
|---|---|---|
| `apiId`, `apiName` | `String` | Which API this result belongs to |
| `statusCode` | `int` | HTTP status (200, 404, 500, etc.) |
| `body` | `String` | The response body (pretty-printed JSON if possible) |
| `headers` | `Map<String,String>` | Response headers returned by the server |
| `responseTimeMs` | `long` | How many milliseconds the request took |
| `success` | `boolean` | `true` if status code is 200–299 |
| `errorMessage` | `String` | Set if an exception occurred (e.g. no internet) |
| `requestUrl`, `requestMethod` | `String` | Echoed back for display in reports |
| `timestamp` | `String` | When the call was made |

**Connects to:** `ApiExecutorService` (creates it), `ResponsePanel` (displays it), `ExecutionReport` (collects many of these), `ReportPanel` (shows them)

---

## `ApiDependency.java`

**What it is:** Describes **one parent→child relationship** between two APIs.

**Why it exists:** When API B needs a value from API A's response (e.g. a JWT token), this class stores the "recipe" for that connection: which field to extract from A and where to put it in B.

**Key fields:**

| Field | Type | What it holds |
|---|---|---|
| `parentApiId` | `String` | UUID of the parent API |
| `parentApiName` | `String` | Human-readable name of the parent (for display) |
| `parentResponsePath` | `String` | JSONPath expression like `$.token` or `$.data.id` |
| `targetType` | `TargetType` enum | Where to inject: `HEADER`, `QUERY_PARAM`, or `BODY` |
| `targetKey` | `String` | Name of the header/param/body field to set |

**What is JSONPath?**
JSONPath is a way to point to a value inside JSON. If the response is `{ "user": { "token": "abc" } }`, then `$.user.token` extracts `"abc"`. It works like a file path but for JSON.

**Inner enum:**
```java
public enum TargetType {
    HEADER,       // inject into a request header
    QUERY_PARAM,  // inject into a URL query parameter
    BODY          // inject into the JSON request body
}
```

**Connects to:** `ApiRequest` (stored as a list inside it), `ApiExecutorService` (reads it to resolve dependencies), `DependencyDialog` (UI for creating it)

---

## `ExecutionReport.java`

**What it is:** A summary of **one run session** (single API, batch run, or LLM-triggered run).

**Why it exists:** Every time APIs are executed, the app persists a report so the user can review history. This class is what gets saved to disk as a JSON report file.

**Key fields:**

| Field | Type | What it holds |
|---|---|---|
| `id` | `String` | Unique UUID for this report |
| `timestamp` | `String` | When the run happened |
| `type` | `ReportType` enum | `SINGLE`, `BATCH`, or `CHAT` |
| `executions` | `List<ApiResponse>` | All individual API results in this run |
| `chatContext` | `String` | For CHAT type: what the user asked the LLM |
| `totalApis` | `int` | How many APIs ran |
| `successCount`, `failureCount` | `int` | Success/failure totals |
| `totalDurationMs` | `long` | Combined time for all APIs |

**Key method:**

| Method | What it does |
|---|---|
| `addExecution(ApiResponse)` | Appends one result and automatically updates totals (count, success/fail, duration). |

**Connects to:** `ApiExecutorService` (creates it), `ReportService` (saves/loads it), `ReportPanel` (displays it)

---

## `AppSettings.java`

**What it is:** Holds all **user preferences** for the application.

**Why it exists:** The user's OpenAI key, theme choice, timeout value etc. need to be stored between sessions. This class is serialised to `~/.aiapi-engine/settings.json`.

**Key fields:**

| Field | Default | What it holds |
|---|---|---|
| `openAiApiKey` | `""` | The `sk-...` key for OpenAI |
| `openAiModel` | `"gpt-4o"` | Which model to use for LLM chat |
| `theme` | `"dark"` | `"dark"` or `"light"` |
| `requestTimeout` | `30000` | HTTP timeout in milliseconds |
| `relaxedSslValidation` | `true` | Skip SSL certificate checks |

**Connects to:** `StorageService` (persists it), `SettingsDialog` (edits it), `LLMService` (reads the API key and model), `ApiExecutorService` (reads the timeout)

---

---

# Service Classes (`service/`)

> Services contain the **business logic** — the actual work of the app. They are created once in `MainFrame` and shared across the UI panels.

---

## `StorageService.java`

**What it is:** The app's **file system manager** — reads and writes all data to disk.

**Why it exists:** The app needs to remember APIs, settings, and reports between runs. This class handles all the file I/O so no other class has to think about files.

**Where files live:**
```
~/.aiapi-engine/          (created automatically on first run)
├── apis.json             ← all ApiRequest objects as a JSON array
├── settings.json         ← one AppSettings object as JSON
└── reports/
    └── report_*.json     ← one ExecutionReport per file
```

**How JSON works here:** Gson converts Java objects to JSON strings and back. `new GsonBuilder().setPrettyPrinting().create()` makes the JSON human-readable with indentation.

**Key methods:**

| Method | What it does |
|---|---|
| `saveOrUpdateApi(ApiRequest)` | Adds or replaces one API in the in-memory map, then writes the whole map to `apis.json`. |
| `deleteApi(String apiId)` | Removes an API from the map and rewrites the file. |
| `getAllApis()` | Returns all APIs as a list (from the in-memory map). |
| `getApi(String apiId)` | Returns one API by its UUID. |
| `getSettings()` | Returns the current settings object. |
| `saveSettings()` | Writes settings to `settings.json`. |
| `saveReport(ExecutionReport)` | Writes one report to a timestamped JSON file in `reports/`. |
| `loadReports()` | Reads all report files from `reports/`, returns them sorted newest-first. |

**Why an in-memory map?** APIs are stored in a `LinkedHashMap<String, ApiRequest>` (keyed by UUID) so lookups by ID are instant. The map is populated once at startup from `apis.json`.

**Connects to:** Almost everything — it is injected into all services and many UI components.

---

## `ApiExecutorService.java`

**What it is:** The **HTTP engine** — takes an `ApiRequest`, fires the HTTP call via REST Assured, and returns an `ApiResponse`. Also handles dependency resolution and batch execution.

**Why it exists:** All the complexity of actually running an API — resolving parent dependencies, injecting values, handling timeouts, supporting all HTTP methods, parsing responses — lives here.

**Key fields:**

| Field | What it holds |
|---|---|
| `responseCache` | A `Map<apiId → ApiResponse>` — stores results in memory so parent APIs don't get re-executed unnecessarily within one session. |

**Key methods:**

| Method | What it does |
|---|---|
| `execute(ApiRequest)` | Runs one API, caches the result, and returns the response. |
| `executeWithOverrides(...)` | Makes a `deepCopy()` of the API, applies temporary overrides (headers/params/body), and runs it. The cache is NOT updated — the original API's cached response stays intact. |
| `executeAll(List<ApiRequest>)` | Topological-sorts the list (so parents run before children), clears the cache, runs all, saves a BATCH report. |
| `resolveDependencies(ApiRequest, ...)` | Loops through an API's `dependencies`. For each one: checks if the parent is cached; if not, triggers the parent first. Extracts the required field using JSONPath and injects it (header/param/body). |
| `injectIntoBody(body, key, value)` | Parses the JSON body, navigates to the dot-notation key path (e.g. `user.token`), sets the value, and returns the updated JSON string. |
| `callApi(ApiRequest)` | The actual REST Assured call. Reads the timeout from settings, builds the request spec (headers, params, body, content-type), calls `.get()/.post()/.put()/.delete()/.patch()`, captures the response. |
| `topologicalSort(List)` | Orders APIs so that if A depends on B, B comes first. Uses Depth-First Search (DFS). |

**What is topological sort?**
Imagine APIs as a to-do list where some tasks depend on others. Topological sort finds a valid order to do them all. If Login must happen before Get Orders, it puts Login first — automatically.

**What is REST Assured?**
REST Assured is a Java library that makes HTTP calls easy. Instead of raw sockets, you write `RestAssured.given().headers(...).get(url)` and it handles the networking.

**Connects to:** `StorageService` (gets parent APIs), `ReportService` (saves batch reports), `ApiEditorPanel` (called on Send), `LLMService` (called on tool use)

---

## `LLMService.java`

**What it is:** The **AI brain** — manages the conversation with OpenAI and handles tool-use (function calling) to let the LLM trigger your APIs.

**Why it exists:** Connecting to OpenAI's Chat Completions API, maintaining conversation history, and implementing the tool-use loop is complex. This class encapsulates all of it.

**How LLM tool-use works (plain English):**
1. You send a message: `"Run Get All Objects"`.
2. The app sends your message + a list of available tools to OpenAI.
3. OpenAI responds with a "tool call" instead of text: `{name: "trigger_api", args: {api_name: "Get All Objects"}}`.
4. The app executes that tool (runs the API) and sends the result back to OpenAI.
5. OpenAI reads the API result and responds with a human-friendly summary.
6. This loop can repeat multiple times in one conversation turn.

**Tools registered with OpenAI:**

| Tool name | What the LLM calls it for |
|---|---|
| `list_apis` | "Show me all available APIs" |
| `get_api_details` | "What headers does the Login API use?" |
| `trigger_api` | "Run the Get Orders API with customerId=999" |

**Key methods:**

| Method | What it does |
|---|---|
| `chat(messages, onToolUse)` | Entry point. Reads the API key, calls `callWithHistory()`, returns the final text reply. |
| `callWithHistory(...)` | Builds the OpenAI API request (system prompt + conversation history + tools), sends it via HTTP, processes the response. |
| `processResponse(...)` | If OpenAI returned a tool call → execute the tool, append result to history, call `callWithHistory()` again (recursive). If text → return it. |
| `executeTool(toolName, args)` | Switch: routes to `list_apis`, `get_api_details`, or `trigger_api` logic. For `trigger_api`, also saves a CHAT-type `ExecutionReport`. |
| `buildSystemPrompt()` | Creates the "you are an assistant..." system message, including a live list of all saved APIs so the LLM knows what's available. |
| `findByName(name)` | Matches an API by exact name (case-insensitive), then falls back to partial match. |

**Conversation history format:**
```java
// Each message is a Map with "role" and "content"
{ "role": "user",      "content": "Run Get All Objects" }
{ "role": "assistant", "content": null, "tool_calls": [...] }
{ "role": "tool",      "tool_call_id": "...", "content": "{...result...}" }
{ "role": "assistant", "content": "I ran the API. Status: 200, ..." }
```

**Connects to:** `StorageService` (lists/fetches APIs), `ApiExecutorService` (runs APIs), `ReportService` (saves CHAT reports), `ChatPanel` (calls `chat()` on a background thread)

---

## `PostmanImportService.java`

**What it is:** Parses a **Postman Collection JSON file** and converts it into `ApiRequest` objects.

**Why it exists:** Postman's export format is complex JSON (nested folders, disabled items, raw/URL objects). This class handles all that parsing so users can import their existing Postman collections.

**Supported format:** Postman Collection v2.0 and v2.1.

**Key methods:**

| Method | What it does |
|---|---|
| `importCollection(Path filePath)` | Reads the JSON file, extracts collection name, walks all items, saves each to storage, returns the list. |
| `processItems(JsonArray, ...)` | Recursively handles nested folders. If an item has an `"item"` array → it's a folder, recurse. If it has a `"request"` object → it's a real API, parse it. |
| `parseRequest(JsonObject, ...)` | Converts one Postman request object into an `ApiRequest`. Handles both string and object URL formats, extracts query params, headers (skipping disabled ones), raw body, description. |

**What is recursion here?**
Postman collections can have folders inside folders. `processItems()` calls itself whenever it finds a folder, going deeper until it finds actual requests. Each folder level is added to the API name as a prefix (e.g. `"Auth / Users / Get User"`).

**Connects to:** `StorageService` (saves imported APIs), `ImportDialog` (triggers the import), `ApiListPanel` (refreshes after import)

---

## `ReportService.java`

**What it is:** A **thin wrapper** over `StorageService` specifically for reports.

**Why it exists:** Separation of concerns — UI panels ask `ReportService` for reports rather than calling `StorageService` directly. This makes the code easier to understand and test.

**Key methods:**

| Method | What it does |
|---|---|
| `saveReport(ExecutionReport)` | Delegates to `storageService.saveReport()`. |
| `getReports()` | Delegates to `storageService.loadReports()`. |

**Connects to:** `StorageService` (delegates to it), `ApiExecutorService` (calls `saveReport`), `LLMService` (calls `saveReport`), `ReportPanel` (calls `getReports`)

---

## `TokenBudgetService.java`

**What it is:** A **rate-limit tracker** that enforces OpenAI token quotas before each LLM call.

**Why it exists:** OpenAI accounts have hard limits — 20,000 tokens per minute and 400,000 tokens per day. Without this guard, requests that exceed the minute window return a `429 Too Many Requests` error. This service tracks usage in two rolling windows and automatically pauses the chat request for the remaining seconds in the current minute, then resumes — so the user never has to manually wait or retry.

**Key fields:**

| Field | Type | What it holds |
|---|---|---|
| `minuteTokens` | `int` | Tokens consumed in the current 60-second window |
| `dayTokens` | `int` | Tokens consumed since midnight today |
| `minuteWindowStart` | `Instant` | When the current 60-second window began |
| `dayDate` | `LocalDate` | The calendar date of the current day window |
| `MINUTE_LIMIT` | `int` (constant) | 20,000 |
| `DAY_LIMIT` | `int` (constant) | 400,000 |

**Key methods:**

| Method | What it does |
|---|---|
| `checkAndWait(Consumer<String>)` | Resets stale windows; if the minute limit is reached, sleeps 1 second at a time until the window expires, calling the callback with a live countdown message each second (e.g. "Rate limit reached — waiting 42s…") |
| `recordUsage(int tokens)` | Adds the given token count to both the minute and day counters (called after each successful HTTP response) |
| `getMinuteTokens()` | Returns tokens used so far this minute (also triggers a stale-window reset) |
| `getDayTokens()` | Returns tokens used so far today |
| `getMinuteLimit()` / `getDayLimit()` | Return the hard-coded limits for display in the UI |

**How it connects:**
- Created **once** in `MainFrame` and injected into both `LLMService` and `ChatPanel`.
- `LLMService` calls `checkAndWait()` immediately before each `httpPost()` call, and calls `recordUsage()` with `usage.total_tokens` from the OpenAI JSON response afterwards.
- `ChatPanel` reads `getMinuteTokens()` and `getDayTokens()` every 2 seconds via a Swing Timer to update the token usage bar shown above the chat area.

---

---

# UI Classes (`ui/`)

> UI classes build what the user sees. In Java Swing:
> - `JFrame` is a window.
> - `JPanel` is a container/region inside a window.
> - `JButton`, `JLabel`, `JTextField`, `JTable`, `JTree` are individual controls.
> - `BorderLayout`, `BoxLayout`, `FlowLayout` control how components are arranged.

---

## `MainFrame.java`

**What it is:** The **main window** of the application — a `JFrame` that holds all panels and wires all services together.

**Why it exists:** One central class creates all services (once each), builds the window layout, and provides callback methods that child panels can call to communicate with each other.

**Layout:**
```
┌─────────────────────────────────────────────────────────┐
│  Menu bar (File | Settings | Help)                      │
├──────────────┬──────────────────────────────────────────┤
│              │  [Tab: API Studio]  [Tab: AI Chat]  [Tab: Reports] │
│ ApiListPanel │                                          │
│ (sidebar)    │  ApiEditorPanel  /  ChatPanel  /         │
│              │  ReportPanel                            │
│              ├──────────────────────────────────────────┤
│              │  ResponsePanel (below editor)            │
└──────────────┴──────────────────────────────────────────┘
│  Status bar                                             │
└─────────────────────────────────────────────────────────┘
```

**Key methods (callback protocol):**

| Method | Who calls it | What it does |
|---|---|---|
| `onApiSelected(ApiRequest)` | `ApiListPanel` | Loads the API into the editor, switches to API Studio tab. |
| `onResponseReceived(ApiResponse)` | `ApiEditorPanel` | Passes the result to `ResponsePanel` to display. |
| `refreshApiList()` | `ApiEditorPanel` (after save) | Tells the sidebar to reload from storage. |
| `runAllApis(List)` | `ApiListPanel` (▶▶ button) | Delegates to `ApiEditorPanel.runAll()`. |
| `switchToReports()` | `ApiEditorPanel` (after batch) | Shows the Reports tab and refreshes it. |

**Connects to:** Every panel and service — it is the central hub.

---

## `SplashScreen.java`

**What it is:** The **startup splash window** shown before the main window.

**Why it exists:** Provides visual feedback during the ~1 second startup sequence and serves as a branding surface.

**Technical type:** `JWindow` — an undecorated (no title bar, no borders) window. Rounded corners are achieved via `setShape(new RoundRectangle2D(...))`.

**Key design decisions:**

| Decision | Reason |
|---|---|
| `JLayeredPane` as content pane | Allows the close button (×) to float above the main content using layers, without affecting the layout. |
| All drawing via `Graphics2D` | No image files needed. The neural-network logo, progress bar, play triangle, and × are all drawn programmatically — works on any screen resolution. |
| `CountDownLatch` for synchronisation | The main thread blocks on `latch.await()` until the user clicks Start. The EDT stays free to paint/respond. When clicked, `latch.countDown()` releases the main thread. |
| Text from `splash.properties` | Branding text can be changed without recompiling. |

**Key methods:**

| Method | Called by | What it does |
|---|---|---|
| `setProgress(int, String)` | `Main.java` | Updates the progress bar and status label. Thread-safe via `invokeLater`. |
| `showStartButton()` | `Main.java` | Makes the Start button visible, updates status text. |
| `awaitStart()` | `Main.java` | Blocks until button is clicked (uses `CountDownLatch`). |

**The neural-network logo** draws:
- 6 outer nodes at equal angles around a center point
- A golden center node with glow rings and "AI" text
- Lines connecting all outer nodes to center (spokes)
- Lines connecting adjacent outer nodes (hexagon ring)
- Cross-connections (skip-1 nodes) for a denser network look

**Connects to:** `Main.java` only.

---

## `ApiListPanel.java`

**What it is:** The **left sidebar** — a `JTree` showing all saved APIs grouped by collection.

**Why it exists:** Users need to browse, select, create, and delete APIs. A tree view naturally handles the collection→API hierarchy.

**Key UI components:**

| Component | Purpose |
|---|---|
| `JTextField searchField` | Filters the tree in real-time as you type |
| `JTree apiTree` | The tree showing Collection → API entries |
| `+` button | Creates a new blank API |
| `−` button | Deletes the selected API (with confirmation) |
| `▶▶` button | Runs selected APIs (or all if none selected) |

**Multi-select for Run:**
The tree uses `DISCONTIGUOUS_TREE_SELECTION` — hold `Ctrl` and click multiple API nodes to select them. `getSelectedApis()` extracts only `ApiRequest` nodes (ignores collection folder nodes) from the selection.

**Custom tree rendering:** `ApiTreeCellRenderer` draws each API node as `[METHOD] name` where the method text is colour-coded:

| Method | Colour |
|---|---|
| GET | Green |
| POST | Blue |
| PUT | Orange |
| DELETE | Red |
| PATCH | Purple |

**Connects to:** `StorageService` (loads APIs), `MainFrame` (calls `onApiSelected`, `runAllApis`)

---

## `ApiEditorPanel.java`

**What it is:** The **API Studio editing area** — lets the user view and edit all properties of the selected API, then send it.

**Why it exists:** This is the core editing interface. It translates UI inputs (text fields, tables) back into `ApiRequest` objects and vice versa.

**Sub-tabs:**

| Tab | Component | What the user edits |
|---|---|---|
| Headers | `JTable` (key-value) | Request headers |
| Params | `JTable` (key-value) | Query parameters |
| Body | `RSyntaxTextArea` | JSON body with syntax highlighting and code folding |
| Dependencies | `JList` | Parent API dependencies (add via `DependencyDialog`) |
| Description | `JTextArea` | Free-text notes |

**Key methods:**

| Method | What it does |
|---|---|
| `loadApi(ApiRequest)` | Populates all fields from an `ApiRequest` object. Called when user clicks an API in the sidebar. |
| `saveCurrentApi()` | Reads all fields back into `currentApi`, saves to `StorageService`, refreshes sidebar. Always called before sending. |
| `sendRequest()` | Saves the API, then calls `executorService.execute()` on a `SwingWorker` (background thread) so the UI doesn't freeze. On completion, passes the response to `MainFrame.onResponseReceived()`. |
| `runAll(List)` | Shows confirmation, calls `executorService.executeAll()` on a `SwingWorker`. On completion shows a summary dialog and switches to Reports tab. |

**What is SwingWorker?**
Swing blocks if you do slow work (HTTP call) on the EDT. `SwingWorker` runs the work on a background thread and delivers results back to the EDT. `doInBackground()` runs off-EDT; `done()` runs on-EDT.

**Connects to:** `StorageService`, `ApiExecutorService`, `ReportService`, `MainFrame`, `DependencyDialog`, `ResponsePanel`

---

## `ResponsePanel.java`

**What it is:** The **response viewer** — displays the result of the last HTTP call.

**Why it exists:** After running an API the user needs to see what the server returned: status, timing, headers, and body.

**Key UI:**
- Status code shown with colour (green for 2xx, red for 4xx/5xx)
- Response time in milliseconds
- Collapsible headers section
- Pretty-printed JSON body in a `RSyntaxTextArea`

**Key method:**

| Method | What it does |
|---|---|
| `showResponse(ApiResponse)` | Populates all display fields from the `ApiResponse` object. |

**Connects to:** `MainFrame` (called via `onResponseReceived`)

---

## `ChatPanel.java`

**What it is:** The **AI Chat tab** — a conversation interface to the OpenAI LLM.

**Why it exists:** Provides the natural-language interface. The user types English; the panel sends it to `LLMService` and shows the reply.

**Key UI:**
- `JTextPane` with styled text (blue for user messages, white for assistant, yellow for tool status)
- `JTextField` input field (Enter key sends)
- **Send** button (blue gradient)
- **Clear** button (resets conversation history)
- Status label (shows "Thinking…" / "Calling: trigger_api…" during processing)

**Conversation history:**
Stored as `List<Map<String, Object>>` — each map has `"role"` and `"content"` keys, matching the OpenAI API message format. History accumulates across turns in a session (cleared by the Clear button).

**Threading:**
`LLMService.chat()` makes HTTP calls (slow). It runs inside a `SwingWorker.doInBackground()`. The `publish()` method streams status updates (tool call names) to the EDT during processing.

**Connects to:** `LLMService` (calls `chat()`), `StorageService` (passed through for reference)

---

## `ReportPanel.java`

**What it is:** The **Reports tab** — displays execution history and allows CSV export.

**Why it exists:** Users need to review past API runs, check success/failure rates, and export data.

**Two-table layout:**
- **Top table (summary):** One row per report run — timestamp, type, totals, duration. Click a row to see its details.
- **Bottom table (detail):** One row per API within the selected report — name, method, URL, status code, time, success.

**Export CSV logic:**
- If a report row is selected → exports the **detail table** rows for that report.
- If nothing is selected → exports the **summary table** rows for all reports.
- Uses `JFileChooser` with a `.csv` filter. CSV values containing quotes are properly escaped (`""` → `""`).

**Connects to:** `ReportService` (loads reports), `ApiResponse`/`ExecutionReport` (data source)

---

## `DependencyDialog.java`

**What it is:** A **modal dialog** for configuring one parent→child API dependency.

**Why it exists:** The dependency setup (which parent, which JSON field, where to inject) needs a dedicated form so the user doesn't have to type raw JSON.

**Fields in the form:**

| Field | UI Component | What the user specifies |
|---|---|---|
| Parent API | `JComboBox` | Which API to pull a value from (current API is excluded) |
| Response JSONPath | `JTextField` | e.g. `$.token`, `$.data.user.id` |
| Inject into | `JComboBox` | `HEADER`, `QUERY_PARAM`, or `BODY` |
| Field name / key | `JTextField` | e.g. `Authorization`, `userId`, `auth.token` |

On **Add**, validates all fields are non-blank, creates an `ApiDependency`, and stores it as `result`. The caller (`ApiEditorPanel`) reads `getResult()` after the dialog closes.

**Connects to:** `StorageService` (to populate the parent API dropdown), `ApiDependency` (creates one)

---

## `ImportDialog.java`

**What it is:** A simple **file chooser dialog** for importing a Postman collection.

**Why it exists:** Wraps the `JFileChooser` in a dialog that tracks whether the import succeeded.

**Flow:**
1. Shows a `JFileChooser` filtered to `.json` files.
2. On file selection, calls `PostmanImportService.importCollection(path)`.
3. Reports how many APIs were imported.
4. `isImported()` returns `true` if import succeeded — `MainFrame` uses this to decide whether to refresh the sidebar.

**Connects to:** `PostmanImportService` (does the actual parsing)

---

## `SettingsDialog.java`

**What it is:** The **Preferences dialog** — a tabbed form for editing `AppSettings`.

**Why it exists:** Users need a GUI to change their OpenAI key, model, theme, and timeout without editing JSON files.

**Tabs:**

| Tab | Settings |
|---|---|
| OpenAI / LLM | API key (masked), model name |
| HTTP | Request timeout (spinner), Relaxed SSL (checkbox) |
| Appearance | Theme (dark/light dropdown) |

**Live theme switching:**
After saving, the dialog calls `FlatLightLaf.setup()` or `FlatDarculaLaf.setup()` then iterates `Window.getWindows()` and calls `SwingUtilities.updateComponentTreeUI(window)` on each — the entire application repaints instantly.

**Connects to:** `StorageService` (loads and saves `AppSettings`), `FlatLightLaf`/`FlatDarculaLaf`

---

---

# Configuration Files

---

## `application.properties` (`src/main/resources/`)

Loaded **once at startup** by `Main.seedSettingsFromProperties()`. Values are only written to disk if the stored setting is blank (i.e. first run).

```properties
OPENAI_API_KEY=sk-...
openai.model=gpt-4o
app.theme=dark
```

> This file is in `.gitignore` — never committed to version control.

---

## `splash.properties` (`src/main/resources/`)

Loaded by `SplashScreen` at construction time. Controls all text on the splash screen.

```properties
app.name     = AI API Engine
app.version  = V 1.0
app.tagline  = Intelligent REST API Testing Suite
pill.1.text  = LLM Chat
...
btn.start    = Start Application
status.ready = Ready — click the button to launch
```

Edit and rebuild to change branding without touching any Java code.

---

## `pom.xml`

Maven build file. Key sections:

| Section | Purpose |
|---|---|
| `<dependencies>` | Declares all libraries (FlatLaf, REST Assured, Gson, etc.) — Maven downloads them automatically. |
| `maven-compiler-plugin` | Compiles with Java 17 source/target. |
| `maven-assembly-plugin` | Packages a fat JAR (`jar-with-dependencies`) containing all dependencies in one file. |

---

---

# Data Flow Diagrams

## Single API Execution

```
User clicks Send
      │
      ▼
ApiEditorPanel.sendRequest()
      │  saves API first
      ▼
ApiExecutorService.execute(ApiRequest)
      │  checks dependencies
      ▼
resolveDependencies()
      │  for each dependency: get parent from cache or execute it
      ▼
callApi(resolved ApiRequest)
      │  REST Assured HTTP call
      ▼
ApiResponse
      │
      ├──► ResponsePanel.showResponse()   (displays to user)
      └──► ReportService.saveReport()     (persists to disk)
```

## LLM Chat → API Trigger

```
User types message in ChatPanel
      │
      ▼
SwingWorker.doInBackground()
      │
      ▼
LLMService.chat(history, onToolUse)
      │  HTTP POST to OpenAI
      ▼
OpenAI responds with tool_call: trigger_api
      │
      ▼
LLMService.executeTool("trigger_api", args)
      │
      ▼
ApiExecutorService.executeWithOverrides()    ← temporary copy, original untouched
      │
      ├──► ReportService.saveReport()         ← CHAT type report saved
      └──► result JSON back to OpenAI
      │
      ▼
OpenAI generates human-readable reply
      │
      ▼
ChatPanel displays reply
```

## Dependency Resolution (Auto-trigger parent)

```
Child API requested (e.g. "Get Orders")
      │
      ▼
ApiExecutorService.resolveDependencies()
      │  dependency: Login → $.token → HEADER:Authorization
      │
      ├─ Is Login in responseCache?
      │       YES ──► use cached response
      │       NO  ──► execute Login API first (recursive call)
      │
      ▼
Extract $.token from Login response using JsonPath
      │
      ▼
Set Authorization header on Get Orders copy
      │
      ▼
callApi(Get Orders with Authorization header injected)
```
