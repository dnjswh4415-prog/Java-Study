import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";
export default defineConfig({
  plugins: [react()],
  base: "/learn/",
  build: {
    outDir: "../target/classes/static/learn",
    emptyOutDir: true,
    rollupOptions: {
      output: {
        manualChunks: {
          editor: [
            "@uiw/react-codemirror",
            "@codemirror/lang-java",
            "@codemirror/lang-sql",
          ],
        },
      },
    },
  },
  server: { proxy: { "/api": "http://127.0.0.1:8080" } },
  test: { environment: "jsdom", setupFiles: ["./src/test-setup.ts"] },
});
