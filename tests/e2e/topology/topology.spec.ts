import {test, expect, type Page} from '../ui/node_modules/@playwright/test';

const origin = 'http://127.0.0.1:4178';
const nodes = (page: Page) => page.locator('[data-kind="node"]');

/** Blocks each request that leaves the test server and returns the list of blocked URLs. */
async function blockExternalRequests(page: Page): Promise<string[]> {
  const blocked: string[] = [];
  await page.route('**/*', (route) => {
    const url = route.request().url();
    if (url.startsWith(origin)) return route.continue();
    blocked.push(url);
    return route.abort();
  });
  return blocked;
}

test('bundled plugin registers and draws the first route', async ({page}) => {
  await page.goto('/');
  await expect(page.getByRole('link', {name: 'Route topology'})).toBeVisible();
  await expect(page.getByRole('heading', {name: 'Route topology'})).toBeVisible();
  await expect(nodes(page).first()).toBeVisible();
});

test('the Camel catalog comes from the plugin bundle, not from the network', async ({page}) => {
  const blocked = await blockExternalRequests(page);
  const catalog: string[] = [];
  page.on('response', (response) => {
    if (response.url().includes('/camel-catalog/')) catalog.push(`${response.status()} ${new URL(response.url()).pathname}`);
  });
  await page.goto('/');
  await expect(nodes(page).first()).toBeVisible();
  expect(blocked).toEqual([]);
  expect(catalog).toContain('200 /plugins/wanaku-topology/camel-catalog/index.json');
  expect(catalog.filter((entry) => !entry.startsWith('200 '))).toEqual([]);
});

test('selecting a template draws its routes', async ({page}) => {
  await page.goto('/');
  await expect(nodes(page).first()).toBeVisible();
  await page.getByLabel('Service template').selectOption('kafka-tool');
  const canvas = page.locator('.topology-canvas');
  await expect(canvas.getByText('kafka-request-reply')).toBeVisible();
  await expect(canvas.getByText('pollEnrich')).toBeVisible();
  await expect(page.locator('pre[aria-label="Route source"]')).toContainText('id: kafka-request-reply');
});

test('the route source can be hidden', async ({page}) => {
  await page.goto('/');
  const source = page.locator('pre[aria-label="Route source"]');
  await expect(source).toBeVisible();
  await page.locator('label[for="topology-source"]').click();
  await expect(source).toBeHidden();
  await expect(nodes(page).first()).toBeVisible();
});
