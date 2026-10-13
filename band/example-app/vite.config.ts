import { defineConfig } from 'vite';

export default defineConfig({
  root: './src',
  envDir: '..', // .env.local 은 example-app 폴더에 둔다
  build: {
    outDir: '../dist',
    minify: false,
    emptyOutDir: true,
  },
});
