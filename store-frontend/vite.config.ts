import { sveltekit } from '@sveltejs/kit/vite';
import adapter from '@sveltejs/adapter-node';
import { defineConfig } from 'vite';
import { existsSync, readdirSync } from 'node:fs';

export default defineConfig({
  define: {
    __PHOTOS__: JSON.stringify(existsSync('static/images')
      ? readdirSync('static/images').filter(name => /\.(webp|jpg|jpeg|png)$/.test(name)).map(name => '/images/' + name)
      : [])
  },
  plugins: [sveltekit({
    adapter: adapter({ out: 'dist' }),
    csp: {
      directives: {
        'base-uri': ['self'],
        'object-src': ['none'],
        'frame-ancestors': ['none'],
        'form-action': ['self'],
        'img-src': ['self', 'https:', 'data:'],
        'font-src': ['self'],
        'script-src': ['self']
      }
    }
  })]
});
