---
title: Route topology
description: Install the Route Topology plugin, which shows the Camel routes of the Wanaku service templates as a Kaoto diagram in the Wanaku Admin UI.
---

# Route topology

The Route Topology plugin is a Wanaku UI plugin that shows a Camel route as a diagram. It uses the [Kaoto](https://kaoto.io) route visualization. After this page, you can install the plugin and read a route in the Wanaku Admin UI.

> [!IMPORTANT]
> The plugin is experimental. It shows only the routes of the built-in service templates, which the build puts in the plugin. It does not read the routes of the service catalogs that you deploy to Barn. See [wanaku-barn#163](https://github.com/wanaku-ai/wanaku-barn/issues/163).

## Install

Download `wanaku-topology-plugin-<version>.zip` from the Wanaku Barn release assets. Extract it into a directory named `wanaku-topology` in the directory that the Wanaku `--plugins-path` option sets, then restart Wanaku. For example, with `--plugins-path plugins`, use `plugins/wanaku-topology/plugin.json`.

The archive contains `plugin.json`, `plugin.js`, `plugin.css`, and the `camel-catalog` directory. Keep all of them together. The plugin has a size of approximately 36 MB, and most of it is the Camel catalog. The directory name must be the same as the manifest ID. The plugin needs no service mapping and no Barn backend.

## Read a route

1. Open **Route topology** in the **Developer** navigation section.
2. Select a template in **Service template**. The diagram shows each route of the template, with its steps and branches.
3. Set **Route source** to show or hide the YAML of the route next to the diagram.
4. Use the buttons on the canvas to zoom, to fit the route to the canvas, and to change between the vertical and the horizontal layout. Drag the canvas to move the diagram.

## Camel catalog

Kaoto needs a Camel catalog to draw a route. The plugin does not download the catalog. The build copies it from the `@kaoto/camel-catalog` package into the plugin, so the browser needs no internet access.

The build copies one catalog only: the Camel Main catalog of the `camel.version` property in `parent/pom.xml`. If the `@kaoto/camel-catalog` package does not contain that Camel version, the build stops with an error. Update `@kaoto/camel-catalog` in `apps/ui/topology/package.json` to a version that contains it. The copy step is in `apps/ui/topology/scripts/copy-catalog.ts`.

## Known limitations

- The diagram shows the Kaoto edit controls, for example **Add step**. The plugin does not save changes. Kaoto does not have a read-only mode yet. See [kaoto#4319](https://github.com/KaotoIO/kaoto/issues/4319).
- When you select a step, Kaoto opens a configuration panel that shows the error "This node cannot be configured". Close the panel to continue.
- The plugin does not show the routes that a Camel Integration Capability loads from a local file or a Git repository.

## Build

From the repository root, build and package only the plugin:

```shell
mvn -pl apps/ui/topology -Pdist package
```

The archive is written to `apps/ui/topology/target/distributions/`. The module uses the Node.js and Yarn versions of the repository. The build runs a TypeScript script directly with Node.js, so a local build needs Node.js 22.18 or later.

For local development:

```shell
cd apps/ui/topology
yarn install --frozen-lockfile
yarn dev
```

The development server shows the page without the Wanaku Admin UI. Run `yarn build:plugin` for the production assets in `plugin-dist` and `yarn lint` for the source checks. To load a local build, create a symlink named `wanaku-topology` in the plugins directory that points to the absolute path of `apps/ui/topology/plugin-dist`.

The browser test loads the built plugin without Wanaku. After you build the plugin, use the UI test tooling:

```shell
cd tests/e2e/ui
npx playwright test --config ../topology/playwright.config.ts
```

## Next steps

- [Service templates](service-templates.md): the templates whose routes the plugin shows.
- [Service catalogs](service-catalogs.md): what a catalog contains and how Wanaku serves its tools.
- [Deployment debugger](deployment-debugger.md): the other Developer plugin for the Admin UI.
