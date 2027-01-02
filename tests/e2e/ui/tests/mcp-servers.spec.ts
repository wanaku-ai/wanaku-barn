import { test, expect, type Page } from '@playwright/test';
import type { McpServer } from '../../../../apps/ui/admin/src/models';

const weather: McpServer = { name: 'weather', url: 'http://weather:8080/mcp', description: 'Weather forecasts', namespace: 'default' };

/** Serves the MCP server API from memory. Each entry of `failures` rejects one matching request. */
async function mcpServerApi(page: Page, ...initial: McpServer[]) {
  const servers = new Map(initial.map(server => [server.name, server]));
  const api = {
    servers,
    requests: [] as string[],
    failures: new Map<string, { status: number; message: string }>(),
    applyResult: { available: true, toolsDiscovered: 3, resourcesDiscovered: 0, promptsDiscovered: 1 } as object,
  };
  await page.route('**/api/v1/mcp-servers**', async route => {
    const method = route.request().method();
    const [name, action] = new URL(route.request().url()).pathname.split('/').slice(4);
    const request = [method, name, action].filter(Boolean).join(' ');
    api.requests.push(request);
    const failure = api.failures.get(request);
    if (failure) {
      api.failures.delete(request);
      return route.fulfill({ status: failure.status, json: { error: { message: failure.message } } });
    }
    if (action === 'apply') return route.fulfill({ json: { data: { name, ...api.applyResult } } });
    if (method === 'DELETE') servers.delete(name);
    if (method === 'POST' || method === 'PUT') {
      const server: McpServer = { namespace: 'default', ...route.request().postDataJSON() };
      servers.set(server.name, server);
    }
    return route.fulfill({ json: { data: method === 'GET' ? [...servers.values()] : null } });
  });
  return api;
}

async function open(page: Page) {
  await page.goto('./#/mcp-servers');
  await expect(page.getByRole('heading', { name: 'MCP Servers', exact: true })).toBeVisible();
}

test('add a server, and keep the input when Barn rejects it', async ({ page }) => {
  const api = await mcpServerApi(page);
  api.failures.set('POST', { status: 409, message: 'The name exists' });
  await open(page);
  await expect(page.getByText('No MCP servers.')).toBeVisible();
  await page.getByRole('button', { name: 'Add MCP server', exact: true }).click();
  const dialog = page.getByRole('dialog', { name: 'Add MCP server', exact: true });
  const save = dialog.getByRole('button', { name: 'Save', exact: true });
  await dialog.getByLabel('Name', { exact: true }).fill(' weather ');
  await expect(save).toBeDisabled();
  await dialog.getByLabel('URL', { exact: true }).fill(weather.url);
  await save.click();
  await expect(dialog.getByText('The name exists')).toBeVisible();
  await expect(dialog.getByLabel('URL', { exact: true })).toHaveValue(weather.url);
  await save.click();
  await expect(dialog).toBeHidden();
  await expect(page.getByRole('cell', { name: weather.url, exact: true })).toBeVisible();
  expect(api.servers.get('weather')).toEqual({ name: 'weather', url: weather.url, namespace: 'default' });
});

test('edit a server without changing its name', async ({ page }) => {
  const api = await mcpServerApi(page, weather);
  await open(page);
  await page.getByRole('button', { name: 'Edit weather', exact: true }).click();
  const dialog = page.getByRole('dialog', { name: 'Edit weather', exact: true });
  await expect(dialog.getByLabel('Name', { exact: true })).not.toBeEditable();
  await expect(dialog.getByLabel('Description (optional)', { exact: true })).toHaveValue('Weather forecasts');
  await dialog.getByLabel('URL', { exact: true }).fill('https://weather.example.com/mcp');
  await dialog.getByRole('button', { name: 'Save', exact: true }).click();
  await expect(dialog).toBeHidden();
  await expect(page.getByRole('cell', { name: 'https://weather.example.com/mcp', exact: true })).toBeVisible();
  expect(api.servers.get('weather')).toEqual({ ...weather, url: 'https://weather.example.com/mcp' });
});

test('remove a server only after confirmation', async ({ page }) => {
  const api = await mcpServerApi(page, weather, { ...weather, name: 'billing' });
  await open(page);
  const remove = page.getByRole('button', { name: 'Remove weather', exact: true });
  const dialog = page.getByRole('dialog', { name: 'Remove weather?', exact: true });
  await remove.click();
  await expect(dialog.getByText(/the router keeps that forward/)).toBeVisible();
  await dialog.getByRole('button', { name: 'Cancel', exact: true }).click();
  await expect(dialog).toBeHidden();
  expect(api.requests).not.toContain('DELETE weather');
  await remove.click();
  await dialog.getByRole('button', { name: 'Remove', exact: true }).click();
  await expect(dialog).toBeHidden();
  await expect(remove).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Remove billing', exact: true })).toBeVisible();
  expect([...api.servers.keys()]).toEqual(['billing']);
});

test('add a server to the router and show what the router discovered', async ({ page }) => {
  const api = await mcpServerApi(page, weather);
  await open(page);
  await page.getByRole('button', { name: 'Add weather to the router', exact: true }).click();
  await expect(page.getByText('The router added weather', { exact: true })).toBeVisible();
  await expect(page.getByText('Tools: 3, resources: 0, prompts: 1.')).toBeVisible();
  expect(api.requests).toContain('POST weather apply');
});

test('warn when the router cannot reach the server', async ({ page }) => {
  const api = await mcpServerApi(page, weather);
  api.applyResult = { available: false, statusMessage: 'Connection refused' };
  await open(page);
  await page.getByRole('button', { name: 'Add weather to the router', exact: true }).click();
  await expect(page.getByText('The router added weather, but cannot reach it', { exact: true })).toBeVisible();
  await expect(page.getByText('Connection refused')).toBeVisible();
});

test('show a name conflict in the router and allow another try', async ({ page }) => {
  const api = await mcpServerApi(page, weather);
  api.failures.set('POST weather apply', { status: 409, message: 'The router already has this forward' });
  await open(page);
  const add = page.getByRole('button', { name: 'Add weather to the router', exact: true });
  await add.click();
  await expect(page.getByText('Could not add weather to the router', { exact: true })).toBeVisible();
  await expect(page.getByText('The router already has this forward')).toBeVisible();
  await add.click();
  await expect(page.getByText('The router added weather', { exact: true })).toBeVisible();
});

test('show a loading error and load the servers again', async ({ page }) => {
  const api = await mcpServerApi(page, weather);
  await page.route('**/api/v1/mcp-servers', route =>
    route.fulfill({ status: 503, json: { error: { message: 'The data store is unavailable' } } }));
  await open(page);
  await expect(page.getByText('Could not load the MCP servers', { exact: true })).toBeVisible();
  await expect(page.getByText('The data store is unavailable')).toBeVisible();
  await expect(page.getByText('The MCP servers could not be loaded.')).toBeVisible();
  await expect(page.getByText('No MCP servers.')).toHaveCount(0);
  await page.unroute('**/api/v1/mcp-servers');
  await page.getByRole('button', { name: 'Refresh', exact: true }).click();
  await expect(page.getByRole('cell', { name: weather.url, exact: true })).toBeVisible();
  await expect(page.getByText('Could not load the MCP servers', { exact: true })).toHaveCount(0);
});
