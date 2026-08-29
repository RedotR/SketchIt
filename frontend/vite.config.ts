import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  define: {
    // sockjs-client is an older CommonJS package that references Node's
    // `global` object; the browser has no such global, so without this it
    // throws (and crashes the whole app) the moment it's imported.
    global: 'globalThis',
  },
})
