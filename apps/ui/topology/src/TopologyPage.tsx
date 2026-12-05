import { useState } from "react";
import { Select, SelectItem, Toggle } from "@carbon/react";
import { RouteVisualization } from "@kaoto/kaoto/components";

// PoC: the routes come from the service templates at build time. The real plugin
// would read them from the Barn service catalog (see wanaku-barn#163).
const samples = import.meta.glob<string>(
  "../../../../services/service-templates/src/main/services/*/*/*.camel.yaml",
  { query: "?raw", import: "default", eager: true },
);
const routes = Object.entries(samples)
  .map(([path, code]) => ({ name: path.split("/").slice(-3)[0], code }))
  .sort((a, b) => a.name.localeCompare(b.name));

// The Camel catalog ships in the plugin bundle, next to plugin.js (see scripts/copy-catalog.ts).
// It holds one catalog only, the Camel Main catalog of the project's Camel version.
const pluginUrl = import.meta.url;
const catalogUrl = import.meta.env.DEV
  ? "/camel-catalog/index.json"
  : new URL("camel-catalog/index.json", pluginUrl).href;

const ignoreEdits = () => {};

export function TopologyPage() {
  const [selected, setSelected] = useState(routes[0]?.name ?? "");
  const [showSource, setShowSource] = useState(true);
  const code = routes.find((route) => route.name === selected)?.code ?? "";
  return (
    <main className="wanaku-topology">
      <h1>Route topology</h1>
      <p>Camel routes of the Wanaku service templates, rendered with Kaoto.</p>
      <div className="topology-toolbar">
        <Select
          id="topology-route"
          labelText="Service template"
          value={selected}
          onChange={(event) => setSelected(event.target.value)}
        >
          {routes.map((route) => (
            <SelectItem key={route.name} value={route.name} text={route.name} />
          ))}
        </Select>
        <Toggle
          id="topology-source"
          labelText="Route source"
          labelA="Hidden"
          labelB="Shown"
          toggled={showSource}
          onToggle={setShowSource}
        />
      </div>
      <div className={showSource ? "topology-view with-source" : "topology-view"}>
        <div className="topology-canvas">
          {/* The key remounts Kaoto so that it fits each route to the canvas. */}
          <RouteVisualization
            key={selected}
            className="topology-kaoto"
            catalogUrl={catalogUrl}
            runtimeCatalogName=""
            testingCatalogName=""
            code={code}
            codeChange={ignoreEdits}
          />
        </div>
        {showSource && <pre aria-label="Route source">{code}</pre>}
      </div>
    </main>
  );
}
