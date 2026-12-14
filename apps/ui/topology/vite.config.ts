import react from "@vitejs/plugin-react";
import {defineConfig} from "vite";

export default defineConfig({
  plugins: [react()],
  // Kaoto's stylesheets use webpack-style "~package" imports.
  resolve: {alias: [{find: /^~(.*)$/, replacement: "$1"}]},
  css: {preprocessorOptions: {scss: {quietDeps: true}}},
  // The sample routes are the service templates, which live outside this module.
  server: {fs: {allow: ["../../.."]}},
});
