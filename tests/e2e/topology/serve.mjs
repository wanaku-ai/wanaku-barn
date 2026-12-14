import {createServer} from 'node:http';
import {readFile} from 'node:fs/promises';
import {extname, resolve, sep} from 'node:path';

// Serves the built plugin the way Wanaku does: each file of the plugin directory under /plugins/{id}/.
const bundle = resolve(import.meta.dirname, '../../../apps/ui/topology/plugin-dist');
const prefix = '/plugins/wanaku-topology/';
const types = {'.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json'};
const html = `<!doctype html><html><head><link rel="stylesheet" href="${prefix}plugin.css"></head>
<body><nav id="navigation"></nav><main id="page"></main><script type="module">
import {activate} from '${prefix}plugin.js';
await activate({version:'1.0', navigation:{add(entry) {
  const link = document.createElement('a'); link.textContent = entry.label;
  link.href = entry.route; document.querySelector('#navigation').append(link);
  return {dispose(){link.remove()}};
}}, pages:{register(page) {return page.mount(document.querySelector('#page'))}}});
</script></body></html>`;

createServer(async (request, response) => {
  if (!request.url.startsWith(prefix)) {
    response.setHeader('Content-Type', 'text/html'); response.end(html);
    return;
  }
  const file = resolve(bundle, request.url.slice(prefix.length));
  try {
    if (!file.startsWith(bundle + sep)) throw new Error('outside the plugin directory');
    const data = await readFile(file);
    response.setHeader('Content-Type', types[extname(file)] ?? 'application/octet-stream');
    response.end(data);
  } catch { response.writeHead(404).end('Build the topology plugin first'); }
}).listen(4178, '127.0.0.1');
