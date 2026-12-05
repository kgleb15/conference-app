import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/persons': 'http://localhost:8080',
      '/applications': 'http://localhost:8080',
      '/organizer': 'http://localhost:8080',
      '/expert': 'http://localhost:8080',
      '/directions': 'http://localhost:8080',
      '/auth': 'http://localhost:8080',
    },
  },
  test: {
    environment: 'jsdom',
    include: ['tests/unit/**/*.test.{ts,tsx}'],
    setupFiles: './tests/unit/setup.ts',
  },
})
