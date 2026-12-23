import react from "@vitejs/plugin-react";
import {defineConfig} from "vite";

export default defineConfig({
  plugins: [react()],
  define: {"process.env.NODE_ENV": JSON.stringify("production")},
  // Kaoto's stylesheets use webpack-style "~package" imports.
  resolve: {alias: [{find: /^~(.*)$/, replacement: "$1"}]},
  css: {preprocessorOptions: {scss: {quietDeps: true}}},
  build: {
    lib: {entry: "src/plugin.tsx", formats: ["es"], fileName: () => "plugin.js"},
    outDir: "plugin-dist",
    emptyOutDir: true,
    cssCodeSplit: false,
    rollupOptions: {
      output: {
        inlineDynamicImports: true,
        assetFileNames: (asset) => asset.name?.endsWith(".css") ? "plugin.css" : "[name][extname]",
      },
    },
  },
});
