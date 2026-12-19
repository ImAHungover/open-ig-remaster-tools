# Code Graph, Dependency Analysis & Long-Run Tooling Guide

This document includes the **live compiler-verified package dependency graph** extracted from `open-ig-0.95.jar` via JDK `jdeps`, followed by concrete recommendations for **Graphify**, **Java code graph tools**, and **refactoring safety nets** tailored to this 575-file / 171K-LOC Java codebase.

---

## 1. Compiler-Verified Package Dependency Graph (`jdeps`)

Generated directly from compiled bytecode (`jdeps -verbose:package -filter:none -include 'hu\.openig\..*' open-ig/build/libs/open-ig-0.95.jar`):

```mermaid
flowchart TD
    ROOT["hu.openig<br/>(Startup, GameWindow)"]
    ITEMS["hu.openig.screen.items<br/>(33 Screens, 44.8K LOC)"]
    PANELS["hu.openig.screen.panels<br/>(24 Panels)"]
    SCREEN["hu.openig.screen<br/>(CommonResources, VideoRenderer)"]
    UI["hu.openig.ui<br/>(23 Custom Widgets)"]
    GFX["hu.openig.gfx<br/>(12 GFX Loaders)"]
    RENDER["hu.openig.render<br/>(RenderTools, TextRenderer)"]
    MECH["hu.openig.mechanics<br/>(Simulator, AI, Planners)"]
    SCRIPT["hu.openig.scripting<br/>(+ missions/)"]
    SOUND["hu.openig.sound + music<br/>(WAV + OGG JOrbis)"]
    MODEL["hu.openig.model<br/>(171 Domain & Resource Classes)"]
    CORE["hu.openig.core + utils<br/>(Primitives, XElement, ImageUtils)"]

    ROOT --> ITEMS & PANELS & SCREEN & UI & RENDER & MECH & SCRIPT & SOUND & MODEL
    ITEMS --> PANELS & SCREEN & UI & GFX & RENDER & MECH & SOUND & MODEL
    PANELS --> SCREEN & UI & GFX & RENDER & MECH & MODEL
    SCREEN --> GFX & RENDER & SOUND & MODEL
    UI --> RENDER & CORE
    GFX --> RENDER & MODEL
    MECH --> MODEL & CORE
    SCRIPT --> MECH & MODEL & CORE
    SOUND --> MODEL & CORE
    RENDER --> MODEL & CORE
    MODEL --> CORE
```

### Key Architectural Observations from `jdeps`
1. **Clean Simulation Separation:** `hu.openig.mechanics` (Simulator + AI Planners) and `hu.openig.scripting` depend **only** on `model`, `core`, and `utils` — they have **zero dependencies** on `screen.*`, `ui`, `gfx`, or `render`. This makes AI, economy, and mission scripting very safe to modify or test headlessly.
2. **Clean Audio Separation:** `hu.openig.sound` and `hu.openig.music` depend **only** on `model`, `core`, and `utils` (plus bundled `jogg`/`jorbis`) — ideal for the upcoming **Audio remaster** or swapping the audio backend.
3. **UI / Rendering Coupling:** `hu.openig.screen.items` (44.8K LOC — 26% of the entire repo) is the highest fan-out layer, pulling in `panels`, `screen`, `ui`, `gfx`, `render`, `mechanics`, `sound`, and `model`. Any large UI/renderer refactor should isolate changes behind `RenderTools` and `hu.openig.ui.*` first.
4. **Standalone Tools & Editors:** `hu.openig.editors`, `hu.openig.editors.ce`, `hu.openig.launcher`, and `hu.openig.tools` are separate entry points that share `model`/`utils` and can be ignored during core gameplay changes.

---

## 2. Recommended Code Graph & Architecture Tools

Now that your long-term goal is **modifying, refactoring, and replacing subsystems** across 171K LOC + 856 XML/map data files + Markdown docs, a local code graph pays off significantly:

| Tool | Best Use Case Here | Pros | Cons | Recommendation |
| :--- | :--- | :--- | :--- | :---: |
| **Graphify** (`safishamsi/graphify`) | **Unified knowledge graph** across Java source + `docs/` + `open-ig/data/*.xml` schemas + trackers | Local Tree-sitter AST parsing (no cloud upload), links code ↔ docs ↔ configs, generates `GRAPH_REPORT.md` + interactive `graph.html`, exposes MCP tools (`query_graph`, `get_impact_radius`) for AI agents. | Tree-sitter is syntactic (less deep on Java generics/overload resolution than a full Java compiler). | **Top pick for AI-assisted long-run work** across code + XML + docs. |
| **JDK `jdeps`** *(built-in)* | **Exact bytecode dependency graphs** & boundary checks | Already installed with OpenJDK 25 on this Mac; 100% compiler-exact; exports Graphviz `.dot` (`jdeps -dotoutput`). | Package/class level only (no method-level call graph or doc linking). | **Use right now** for zero-setup architecture checks. |
| **`java2graph` / DepGraph MCP** | **Deep Java symbol & call-hierarchy tracing** | Understands Java inheritance, interfaces (`AIManager`, `GameScripting`, `ScreenBase`), and method call blast radius. | Focused on code only (doesn't index XML/docs like Graphify). | **Great companion** if doing heavy Java refactoring (e.g., renderer swap). |
| **IntelliJ IDEA (Community)** | **Safe automated Java refactoring** (Rename, Extract Interface, Move Package, Find Usages) | Compiler-grade AST refactoring across all 575 files with zero broken imports; built-in UML class & dependency matrix viewer. | Desktop IDE (not an agent CLI tool). | **Best for large mechanical Java refactors.** |
| **ArchUnit** (JUnit test library) | **Automated architectural guardrails** | Lets you enforce rules in `./gradlew test` (e.g., *"mechanics must never depend on screen.items"*, *"no raw `g2.drawImage` in `hu.openig.ui`"*). | Requires adding a Gradle test dependency. | **Recommended** once you start replacing subsystems. |

---

## 3. Ready-to-Run Commands

### A. Generate a Visual Package Graph Today with Built-In `jdeps`
```zsh
# Export Graphviz .dot files for hu.openig.* packages
jdeps -dotoutput /Users/kovacslorant/Projects/imperiums-galactica/docs/jdeps-dot \
  -verbose:package -filter:none -include 'hu\.openig\..*' \
  /Users/kovacslorant/Projects/imperiums-galactica/open-ig/build/libs/open-ig-0.95.jar
```
*(If Graphviz `dot` is installed via `brew install graphviz`, render to SVG with `dot -Tsvg docs/jdeps-dot/open-ig-0.95.jar.dot -o docs/package-graph.svg`.)*

### B. Install & Run **Graphify** Locally for AI-Queryable Code + Docs Graph
```zsh
# Install Graphify CLI
uv tool install graphifyy
# (or: pipx install graphifyy)

# Index the workspace (Java source + docs/ + XML definitions)
cd /Users/kovacslorant/Projects/imperiums-galactica
graphify build open-ig/src docs open-ig/data/generic/schemas
```
This produces a local queryable graph, `GRAPH_REPORT.md`, and an interactive `graph.html` you can open in your browser to explore clusters, coupling hotspots (`PlanetScreen`, `SpacewarScreen`, `World`, `CommonResources`), and blast radius before replacing any subsystem.
