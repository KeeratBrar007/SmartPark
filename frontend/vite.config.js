import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Dev server on 5173 = the origin the backend allows by default (CORS_ALLOWED_ORIGINS).
export default defineConfig({
  plugins: [react()],
  server: { port: 5173, strictPort: true },
});
