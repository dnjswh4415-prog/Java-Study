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
        manualChunks: { react: ["react", "react-dom", "react/jsx-runtime"] },
      },
    },
  },
  server: { proxy: { "/api": "http://127.0.0.1:8080" } },
  test: { environment: "jsdom", setupFiles: ["./src/test-setup.ts"] },
});
