# ⚡ AI API Engine

> **Intelligent REST API Testing Suite with LLM-Powered Natural Language Chat**

A Java Swing desktop application that lets you build, save, execute, and chain REST APIs — and talk to an AI assistant to run them using plain English.

---

## Table of Contents

- [Features](#features)
- [Tech Stack](#tech-stack)
- [Prerequisites](#prerequisites)
- [Getting Started](#getting-started)
- [Configuration](#configuration)
- [How to Use](#how-to-use)
  - [Creating & Saving an API](#creating--saving-an-api)
  - [Importing a Postman Collection](#importing-a-postman-collection)
  - [Running APIs](#running-apis)
  - [API Chaining (Parent–Child Dependencies)](#api-chaining-parentchild-dependencies)
  - [LLM Chat](#llm-chat)
  - [Run All / Batch Execute](#run-all--batch-execute)
  - [Reports](#reports)
- [Where Data is Stored](#where-data-is-stored)
- [Customising the Splash Screen](#customising-the-splash-screen)
- [Project Structure](#project-structure)
- [Building a Fat JAR](#building-a-fat-jar)
- [Known Limitations](#known-limitations)

---

## Features

| Feature | Description |
|---|---|
| **Full REST support** | GET, POST, PUT, DELETE, PATCH, HEAD, OPTIONS via REST Assured |
| **API Editor** | Edit name, URL, method, headers, query params, body (JSON syntax highlighting), description |
| **Postman Import** | Import Postman Collection v2.0/v2.1 JSON files including nested folders |
| **API Chaining** | Define parent→child dependencies so one API's response feeds into another's header / param / body automatically |
| **LLM Chat** | Talk to OpenAI GPT-4o in plain English to list, inspect, and trigger your saved APIs |
| **Temporary Overrides** | Ask the LLM to run an API with different params — original saved API is never modified |
| **Run All** | Select multiple APIs (Ctrl+Click) and run them in one go; topological sort ensures parents run first |
| **Execution Reports** | Every run (single, batch, chat-triggered) produces a persisted JSON report viewable in-app |
| **CSV Export** | Export report details or summary to CSV from the Reports tab |
| **Beautiful UI** | FlatLaf dark/light theme, color-coded HTTP method badges, JSON syntax editor, splash screen |
| **Live Theme Switch** | Switch dark↔light in Settings → Preferences — takes effect immediately, no restart |
| **Splash Screen** | Animated loading splash with neural-network AI logo; all text driven by `splash.properties` |

---

## Tech Stack

| Library | Version | Purpose |
|---|---|---|
| **Java Swing** | JDK 17 | Desktop UI framework |
| **Maven** | 3.x | Build & dependency management |
| **FlatLaf** | 3.4.1 | Modern dark/light Look & Feel |
| **REST Assured** | 5.4.0 | HTTP client for API execution |
| **Gson** | 2.10.1 | JSON serialisation / deserialisation |
| **JsonPath (Jayway)** | 2.9.0 | JSONPath extraction for dependency chaining |
| **RSyntaxTextArea** | 3.4.0 | JSON syntax-highlighted body editor |
| **OpenAI API** | — | LLM chat & tool-use (GPT-4o by default) |
| **SLF4J Simple** | 2.0.12 | Logging |

---

## Prerequisites

- **JDK 17** or later — [Download](https://www.oracle.com/java/technologies/downloads/)
- **Apache Maven 3.6+** — [Download](https://maven.apache.org/download.cgi)
- An **OpenAI API key** — [Get one](https://platform.openai.com/api-keys)

---

## Getting Started

### 1. Clone or download the project

```bash
git clone https://github.com/your-org/ai-api-engine.git
cd ai-api-engine
```

### 2. Add your OpenAI API key

Open `src/main/resources/application.properties` and set your key:

```properties
OPENAI_API_KEY=sk-...your-key-here...
openai.model=gpt-4o
app.theme=dark
```

> **Note:** This file is in `.gitignore` — it will never be committed.

### 3. Build

```bash
mvn clean package
```

This produces two JARs in `target/`:
- `ai-api-engine-1.0-SNAPSHOT.jar` — thin JAR (needs classpath)
- `ai-api-engine-jar-with-dependencies.jar` — **fat JAR, use this one**

### 4. Run

```bash
java -jar target/ai-api-engine-jar-with-dependencies.jar
```

The splash screen appears, loads settings, applies the theme, then shows the **Start Application** button. Click it to open the main window.

---

## Configuration

All settings are accessible via **Settings → Preferences** in the menu bar.

| Setting | Description |
|---|---|
| **OpenAI API Key** | Your `sk-...` key from platform.openai.com |
| **Model** | e.g. `gpt-4o`, `gpt-4-turbo`, `gpt-3.5-turbo` |
| **Request Timeout (ms)** | HTTP connection + socket timeout per request (default 30000) |
| **Relaxed SSL Validation** | Skip SSL certificate verification (useful for local/self-signed servers) |
| **Theme** | `dark` (FlatDarcula) or `light` (FlatLight) — applied immediately |

Settings are persisted to `~/.aiapi-engine/settings.json`.

Alternatively, set initial values in `src/main/resources/application.properties` before building — these are only applied on first run (or when the stored key is blank).

---

## How to Use

### Creating & Saving an API

1. Click the **`+`** button in the left sidebar.
2. A blank API opens in the **API Studio** tab on the right.
3. Fill in:
   - **Name** (top field)
   - **Method** (dropdown: GET / POST / PUT / DELETE / PATCH …)
   - **URL**
   - **Headers** tab — add key/value rows with `+ Add`
   - **Params** tab — query parameters
   - **Body** tab — JSON body with syntax highlighting
   - **Description** tab — optional notes
4. Click **Save**. The API appears in the left sidebar tree grouped by collection.

### Importing a Postman Collection

1. **File → Import Postman Collection…**
2. Select your exported `.json` Postman collection file.
3. All requests (including nested folders) are imported and saved automatically.

> **Tip:** Postman v2.0 and v2.1 collection formats are both supported. Disabled headers/params are skipped automatically.

### Running APIs

- **Single run:** Select an API from the sidebar → click **Send** in API Studio.
- The response appears in the **Response panel** below (status code, time, headers, pretty-printed body).
- Every run is saved as a report (viewable in the **Reports** tab).

### API Chaining (Parent–Child Dependencies)

This is the most powerful feature. It lets one API's response automatically feed into another.

**Example scenario:**
- `Login API` returns `{ "token": "abc123" }`
- `Get Orders API` needs `Authorization: Bearer abc123` in its header

**Setup:**
1. Open `Get Orders API` in the editor.
2. Go to the **Dependencies** tab → click **`+ Add`**.
3. In the dialog:
   - **Parent API:** select `Login API`
   - **Response JSONPath:** `$.token` (extracts `abc123` from the response)
   - **Inject into:** `HEADER`
   - **Field name / key:** `Authorization` (with value automatically prefixed as needed)
4. Click **Add**, then **Save** the API.

Now whenever you run `Get Orders API`:
- The app checks if `Login API` has already run (cached response).
- If not, it **auto-triggers Login API first**, extracts `$.token`, injects it as a header, then runs `Get Orders API`.

**Target types:**

| Type | Where the value goes |
|---|---|
| `HEADER` | Request header (e.g. `Authorization`) |
| `QUERY_PARAM` | URL query parameter |
| `BODY` | JSON body field (supports dot-notation: `user.token`) |

Circular dependencies are detected and reported as an error.

### LLM Chat

1. Click the **AI Chat** tab.
2. Type in plain English, e.g.:
   - `"List all my saved APIs"`
   - `"Run Get All Objects"`
   - `"Run Get Customer Details with customer ID 9999"` ← temporary override, original not changed
   - `"What does the Login API return?"`
3. The assistant will call tools behind the scenes (you see status like `Calling: trigger_api…`) and respond with results.

**Available LLM tools:**

| Tool | What it does |
|---|---|
| `list_apis` | Returns all saved APIs with name, method, URL |
| `get_api_details` | Returns full config of a named API |
| `trigger_api` | Executes an API with optional temporary overrides |

> **Important:** The LLM never modifies your saved APIs. All overrides are temporary — run in isolation on a deep copy.

### Run All / Batch Execute

- **Run All (no selection):** Click **`▶▶`** in the sidebar toolbar — runs every saved API.
- **Run selected only:** `Ctrl+Click` multiple APIs in the sidebar tree to select them, then click **`▶▶`** — only selected APIs run.

APIs are sorted topologically before execution so parent APIs always run before their dependents.

A summary dialog shows `✓ success / ✗ failures / total ms` on completion, then the Reports tab opens automatically.

### Reports

The **Reports** tab shows all past executions:

- **Top table:** Summary per run (timestamp, type, totals, duration)
- **Bottom table:** Per-API detail when you click a report row
- **Refresh** button to reload from disk
- **Export CSV** button:
  - If a report row is selected → exports that report's per-API details
  - If nothing selected → exports the summary of all reports

Report types:

| Type | Triggered by |
|---|---|
| `SINGLE` | Clicking **Send** on one API |
| `BATCH` | Clicking **▶▶** (Run All / Run selected) |
| `CHAT` | LLM triggers an API via the chat tool |

---

## Where Data is Stored

All data is stored locally — no cloud, no telemetry.

```
C:\Users\<YourName>\.aiapi-engine\      (Windows)
~/.aiapi-engine/                         (macOS / Linux)
│
├── apis.json          ← all your saved APIs
├── settings.json      ← OpenAI key, theme, timeout, etc.
└── reports\
    ├── report_2026-02-19_10-30-00.json
    └── ...
```

Files are plain, human-readable JSON. You can:
- **Back up** by copying the folder.
- **Migrate** to another machine by copying the folder there.
- **Edit manually** in any text editor if needed.

---

## Customising the Splash Screen

All text on the splash screen is read from:

```
src/main/resources/splash.properties
```

Edit and rebuild to change branding:

```properties
app.name     = AI API Engine
app.version  = V 1.0
app.tagline  = Intelligent REST API Testing Suite

pill.1.text  = LLM Chat
pill.2.text  = Postman Import
pill.3.text  = API Chaining
pill.4.text  = Reports

btn.start    = Start Application
status.ready = Ready — click the button to launch
```

Set any `pill.N.text` to empty to hide that pill.

---

## Project Structure

```
ai-api-engine/
│
├── src/main/java/com/aiapi/engine/
│   ├── Main.java                          ← Entry point, splash + theme boot
│   │
│   ├── model/                             ← Plain data classes (POJOs)
│   │   ├── ApiRequest.java                ← One saved API definition
│   │   ├── ApiResponse.java               ← Result of one HTTP execution
│   │   ├── ApiDependency.java             ← Parent→child field mapping
│   │   ├── ExecutionReport.java           ← Report for a run (single/batch/chat)
│   │   └── AppSettings.java              ← User preferences
│   │
│   ├── service/                           ← Business logic
│   │   ├── StorageService.java            ← Read/write JSON to disk
│   │   ├── ApiExecutorService.java        ← HTTP execution, dependency resolution, topological sort
│   │   ├── LLMService.java                ← OpenAI chat completions + tool-use loop
│   │   ├── PostmanImportService.java      ← Parse Postman Collection JSON
│   │   └── ReportService.java            ← Thin wrapper over StorageService for reports
│   │
│   └── ui/                                ← Swing user interface
│       ├── MainFrame.java                 ← Root JFrame, wires all panels together
│       ├── SplashScreen.java              ← Startup splash with neural-net AI logo
│       ├── panels/
│       │   ├── ApiListPanel.java          ← Left sidebar tree (collections + APIs)
│       │   ├── ApiEditorPanel.java        ← API Studio: editor + Send button
│       │   ├── ResponsePanel.java         ← HTTP response viewer
│       │   ├── ChatPanel.java             ← LLM chat interface (SwingWorker async)
│       │   └── ReportPanel.java          ← Reports viewer + CSV export
│       └── dialogs/
│           ├── DependencyDialog.java      ← Add/configure a parent dependency
│           ├── ImportDialog.java          ← Postman collection file chooser
│           └── SettingsDialog.java       ← Preferences (API key, theme, timeout …)
│
├── src/main/resources/
│   ├── application.properties             ← API key bootstrap (gitignored)
│   └── splash.properties                 ← Splash screen text (editable)
│
└── pom.xml                                ← Maven build (fat JAR via assembly plugin)
```

---

## Building a Fat JAR

```bash
mvn clean package
```

The fat JAR (`ai-api-engine-jar-with-dependencies.jar`) bundles all dependencies and can be distributed as a single file. Run it on any machine with JDK 17+:

```bash
java -jar ai-api-engine-jar-with-dependencies.jar
```

---

## Known Limitations

- **OpenAI only** — The LLM chat is hardcoded to `api.openai.com`. No Anthropic/local model support yet.
- **Postman variables** — `{{variable}}` placeholders in imported collections are imported as-is; no environment variable substitution.
- **No streaming** — LLM responses are received in full before being displayed (no token-by-token streaming).
- **Single file storage** — All APIs are stored in one `apis.json` file; very large collections (1000+ APIs) may slow down save operations.

---

*Built with Java 17 · Maven · FlatLaf · REST Assured · OpenAI API*
