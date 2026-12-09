import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'


function getUrl(protocol, host, port) {
  return `${protocol}://${host}:${port}`;
}

export default defineConfig(({mode}) => {
  
  const env = loadEnv(mode, process.cwd(), '')

  const backendIp = process.env.BACKEND_IP || env.BACKEND_IP || 'localhost'

  const backendPort = process.env.BACKEND_PORT || env.BACKEND_PORT || 8080;

  const protocol = process.env.BACKEND_PROTOCOL || env.BACKEND_PROTOCOL || 'http';

  const url = getUrl(protocol, backendIp, backendPort);

  console.log(`Backend running at ${url}`)

  return {
    plugins: [vue()],
    server: {
      port: 5173,
      proxy: {
        '/api': url,
        '/auth': url,
        '/media': url
      }
    }
  }
})
