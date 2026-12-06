import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// During development, calls to /api are forwarded to the Spring Boot backend on port 8080.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
  preview: {
    port: 4173,
    proxy: { '/api': 'http://localhost:8080' },
  },
});
