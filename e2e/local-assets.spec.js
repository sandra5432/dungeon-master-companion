const { test, expect } = require('@playwright/test');

test('startup fonts and Markdown are available without external requests', async ({ page }) => {
  const external = [];
  const base = new URL(test.info().project.use.baseURL);
  await page.route('**/*', route => {
    const url = new URL(route.request().url());
    if (/^https?:$/.test(url.protocol) && url.origin !== base.origin) {
      external.push(url.hostname);
      return route.abort();
    }
    return route.continue();
  });

  await page.goto('/');
  await expect(page.locator('#btn-login')).toBeVisible();
  const result = await page.evaluate(async () => {
    const fonts = await Promise.all([
      document.fonts.load('600 16px Cinzel', 'Pardur'),
      document.fonts.load('600 16px "Crimson Pro"', 'Pardur'),
      document.fonts.load('italic 400 16px "Crimson Pro"', 'Pardur'),
      document.fonts.load('500 16px Inter', 'Pardur'),
    ]);
    return {
      fontsLoaded: fonts.every(faces => faces.length > 0 && faces.every(face => face.status === 'loaded')),
      markdown: window.marked.parse('**Pardur**'),
    };
  });
  expect(result.fontsLoaded).toBe(true);
  expect(result.markdown).toContain('<strong>Pardur</strong>');
  expect(external).toEqual([]);
});
