# Plugin System Blueprint (Cloudstream-Inspired)

This blueprint gives you a reusable architecture for implementing a plugin platform in another app.

It mirrors the behavior observed in Cloudstream:
- Repository manifest discovery from repo.json
- Plugin catalog discovery from pluginLists -> plugins.json
- Download/install of plugin archives (.cs3)
- Runtime loading and registration of plugin providers and extractors
- Search/load/loadLinks scraping flow through registered runtime modules

Use this as a design spec, not a framework lock-in.

## 1) High-Level Architecture

### Distribution Plane
- Repository input: user provides repository URL or short form code.
- Repository manifest fetch: app fetches repo.json.
- Plugin list discovery: app reads pluginLists[] from repo.json.
- Plugin index fetch: app fetches one or more plugins.json files.
- Install candidates: app merges catalog entries and displays install state.

### Runtime Plane
- Download/install: selected plugin archive (.cs3) is stored to a deterministic path.
- Dynamic load: runtime reads manifest.json from archive and instantiates plugin class.
- Registration: plugin registers providers and extractors into central registries.
- Consumption: search/result/player flows call provider APIs and extractor APIs.
- Unload/remove: runtime removes all components linked to that plugin source.

## 2) Canonical Data Contracts

### repo.json (repository manifest)
- name: repository display name
- iconUrl: optional repository icon
- description: optional description
- manifestVersion: schema version for repository manifest
- pluginLists: array of URLs pointing to plugins.json files

### plugins.json (plugin catalog)
Each item describes a plugin candidate:
- url: URL to plugin binary (.cs3)
- status: remote status flag (0 down, 1 ok, 2 slow, 3 beta only)
- version: remote plugin version used for update checks
- apiVersion: plugin contract version
- name: display name
- internalName: stable technical key for pathing and updates
- authors: list of authors
- description, repositoryUrl, tvTypes, language, iconUrl, fileSize: optional metadata

## 3) Core Components (Framework-Agnostic)

### Repository Layer
- RepositoryUrlResolver: normalize and validate user input URL.
- RepositoryGateway: HTTP + JSON fetch layer for repo.json and plugins.json.
- RepositoryStore: persisted user-added repositories.
- PluginIndexStore: cached merged plugin catalog per repository.

### Install Layer
- PluginBinaryStore: deterministic file path strategy + disk writes.
- PluginSecurityPolicy: signature/hash/trust checks before loading.
- InstalledPluginStore: persisted installed plugin records.

### Runtime Layer
- PluginManifestReader: reads manifest.json from archive.
- PluginClassFactory: class loading and plugin instantiation.
- PluginRuntimeStore: in-memory map of loaded plugin instances.
- ProviderRegistry: runtime registry for provider implementations.
- ExtractorRegistry: runtime registry for extractor implementations.

### App Integration Layer
- PluginOrchestrator: coordinates add repo, refresh catalog, install, load/unload.
- Search subsystem: resolves providers from ProviderRegistry.
- Result subsystem: calls provider.load.
- Player subsystem: calls provider.loadLinks and extractor routing.

## 4) Lifecycle Workflows

### A. Add Repository Workflow
1. User submits a repository string.
2. Resolve to canonical URL via RepositoryUrlResolver.
3. Fetch repo.json via RepositoryGateway.fetchRepositoryManifest.
4. Validate manifest shape.
5. Save repository in RepositoryStore.
6. Optionally warm cache by calling refreshRepositoryCatalog.

### B. Refresh Catalog Workflow
1. Load repository manifest.
2. Iterate manifest.pluginLists.
3. Fetch each plugins.json and parse PluginIndexEntry[] data.
4. Annotate entries with source repository URL.
5. Deduplicate by desired key (usually plugin URL or internalName+repo).
6. Persist into PluginIndexStore for UI and install use.

### C. Install Plugin Workflow
1. Resolve plugin index entry by repository + internalName.
2. Compute deterministic plugin path from repositoryUrl + internalName.
3. Download binary bytes.
4. Enforce PluginSecurityPolicy checks.
5. Save plugin file.
6. Persist InstalledPlugin record.
7. Optionally load immediately unless remotely disabled.

### D. Startup Load Workflow
1. Load installed records from InstalledPluginStore.
2. For each plugin file:
- verify file exists
- read manifest.json
- instantiate plugin class
- invoke plugin onLoad with PluginContext
3. Plugin registers providers/extractors into registries.
4. UI/search/result/player now automatically sees these providers.

### E. Scraping Execution Workflow
1. Search screen executes provider.search(query, page).
2. Result screen executes provider.load(url) for selected item.
3. Player executes provider.loadLinks(data, ...).
4. Provider can emit direct links/subtitles or delegate host URLs to extractor routing.
5. Extractor registry resolves the correct extractor and returns stream links.

## 5) Deterministic Path Strategy

To avoid collisions:
- Build plugin folder name from sanitized repository URL + hash.
- Build plugin file name from sanitized internalName + hash.
- Store as: <baseDir>/<repoKey>/<pluginKey>.cs3

This allows multiple repositories to ship plugins with identical internal names without conflicts.

## 6) Recommended Security Controls

Do not skip these in production:
- Signed manifests and signed plugin binaries.
- SHA-256 verification against trusted metadata.
- Repository trust model (allowlist, user consent, pinning).
- Compatibility checks (app API version, ABI, minimum app version).
- Runtime isolation as much as your platform allows.
- Safe mode startup to disable plugin loading after crashes.

## 7) Update Strategy

For online-installed plugins:
- Compare installed version with remote catalog version.
- If remote status indicates disabled/down, unload plugin.
- If version is newer, download, replace, and hot-reload.
- Preserve ability to install without loading when needed.

## 8) Suggested Package Layout

- pluginsystem/contracts: models + interfaces
- pluginsystem/orchestrator: lifecycle coordinator
- pluginsystem/runtime: loader, context, registries
- pluginsystem/storage: repository store, index store, installed store, file store
- pluginsystem/network: gateway/resolver

## 9) Included Artifacts in This Folder

- schemas/repo.schema.json
- schemas/plugins.schema.json
- kotlin/PluginSystemContracts.kt
- kotlin/InMemoryImplementations.kt
- kotlin/PluginRuntimeSkeleton.kt
- kotlin/JvmPluginLoadingStubs.kt

These files are intentionally minimal and portable so you can adapt to Android, JVM desktop, or server-side tooling.
