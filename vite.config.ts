// Vite + React + Tailwind config with @ alias to src
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import path from 'path'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, './src'),
    },
  },
  build: {
    // Split stable vendor code from app code so a UI change does not re-download
    // React/router/query. Route-level chunks are produced by React.lazy in App.tsx.
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules')) {
            if (id.includes('react-router') || id.includes('/react-dom/') || id.includes('/react/')) {
              return 'react';
            }
            if (id.includes('@tanstack')) return 'query';
          }
          return undefined;
        },
      },
    },
  },
})
