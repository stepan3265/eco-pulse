import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    // В режиме разработки запросы /api уходят в Spring Boot
    proxy: { '/api': 'http://localhost:8080' },
  },
  build: {
    // Сборка кладётся прямо в бэкенд: один jar отдаёт и API, и интерфейс
    // На Vercel (там задана переменная VERCEL) — обычная папка dist.
    outDir: process.env.VERCEL ? 'dist' : '../backend/src/main/resources/static',
    emptyOutDir: true,
  },
})
